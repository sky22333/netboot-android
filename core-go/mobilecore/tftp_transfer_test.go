package mobilecore

import (
	"bytes"
	"context"
	"encoding/binary"
	"encoding/json"
	"net"
	"os"
	"path/filepath"
	"strconv"
	"sync"
	"testing"
	"time"

	tftp "github.com/pin/tftp/v3"
)

type tftpEventRecorder struct {
	events chan event
}

func newTFTPEventRecorder() *tftpEventRecorder {
	return &tftpEventRecorder{events: make(chan event, 64)}
}

func (r *tftpEventRecorder) OnEvent(raw string) {
	var value event
	if err := json.Unmarshal([]byte(raw), &value); err == nil {
		r.events <- value
	}
}

func (r *tftpEventRecorder) wait(t *testing.T, code string) event {
	t.Helper()
	deadline := time.NewTimer(2 * time.Second)
	defer deadline.Stop()
	for {
		select {
		case value := <-r.events:
			if value.Code == code {
				return value
			}
		case <-deadline.C:
			t.Fatalf("event %s did not arrive", code)
		}
	}
}

type tftpTestServer struct {
	service *tftpService
	addr    net.Addr
	events  *tftpEventRecorder
	cancel  context.CancelFunc
	done    chan error
	once    sync.Once
	t       *testing.T
}

func startTFTPTestServer(t *testing.T, cfg config) *tftpTestServer {
	t.Helper()
	listener, err := net.ListenPacket("udp4", "127.0.0.1:0")
	if err != nil {
		t.Fatal(err)
	}
	if cfg.Root == "" {
		cfg.Root = t.TempDir()
	}
	if cfg.MaxTransfers == 0 {
		cfg.MaxTransfers = 16
	}
	ctx, cancel := context.WithCancel(context.Background())
	recorder := newTFTPEventRecorder()
	service := newTFTPService(ctx, listener, cfg, &eventSink{listener: recorder})
	service.server.SetTimeout(30 * time.Millisecond)
	service.server.SetBackoff(func(int) time.Duration { return 0 })
	service.server.SetBlockSizeNegotiation(false)
	server := &tftpTestServer{
		service: service, addr: listener.LocalAddr(), events: recorder,
		cancel: cancel, done: make(chan error, 1), t: t,
	}
	go func() { server.done <- service.Serve() }()
	t.Cleanup(server.stop)
	return server
}

func (s *tftpTestServer) stop() {
	s.once.Do(func() {
		s.cancel()
		s.service.Shutdown()
		if err := <-s.done; err != nil {
			s.t.Errorf("TFTP test server: %v", err)
		}
	})
}

func newTFTPRawClient(t *testing.T) net.PacketConn {
	t.Helper()
	client, err := net.ListenPacket("udp4", "127.0.0.1:0")
	if err != nil {
		t.Fatal(err)
	}
	t.Cleanup(func() { _ = client.Close() })
	return client
}

func writeTFTPRequest(t *testing.T, client net.PacketConn, destination net.Addr, opcode byte, name string, options map[string]string) {
	t.Helper()
	packet := append([]byte{0, opcode}, []byte(name+"\x00octet\x00")...)
	for key, value := range options {
		packet = append(packet, []byte(key+"\x00"+value+"\x00")...)
	}
	if _, err := client.WriteTo(packet, destination); err != nil {
		t.Fatal(err)
	}
}

func readTFTPPacket(t *testing.T, client net.PacketConn) ([]byte, net.Addr) {
	t.Helper()
	return readTFTPPacketWithin(t, client, 2*time.Second)
}

func readTFTPPacketWithin(t *testing.T, client net.PacketConn, timeout time.Duration) ([]byte, net.Addr) {
	t.Helper()
	if err := client.SetReadDeadline(time.Now().Add(timeout)); err != nil {
		t.Fatal(err)
	}
	buffer := make([]byte, 2048)
	n, source, err := client.ReadFrom(buffer)
	if err != nil {
		t.Fatal(err)
	}
	return append([]byte(nil), buffer[:n]...), source
}

func writeTFTPAck(t *testing.T, client net.PacketConn, destination net.Addr, block uint16) {
	t.Helper()
	packet := []byte{0, 4, 0, 0}
	binary.BigEndian.PutUint16(packet[2:], block)
	if _, err := client.WriteTo(packet, destination); err != nil {
		t.Fatal(err)
	}
}

func TestTFTPUEFISizeProbeRetransmissionAndDownload(t *testing.T) {
	const blockSize = 1428
	payload := bytes.Repeat([]byte{0x5a}, 2*blockSize)
	root := t.TempDir()
	if err := os.WriteFile(filepath.Join(root, "ipxe-x86_64.efi"), payload, 0o600); err != nil {
		t.Fatal(err)
	}
	server := startTFTPTestServer(t, config{Root: root, MaxTransfers: 2})
	options := map[string]string{"blksize": "1468", "tsize": "0", "windowsize": "4"}

	queryClient := newTFTPRawClient(t)
	writeTFTPRequest(t, queryClient, server.addr, 1, "ipxe-x86_64.efi", options)
	oack, queryEndpoint := readTFTPPacket(t, queryClient)
	// Drop ACK0: the library must retransmit the identical OACK on the same TID.
	retry, retryEndpoint := readTFTPPacket(t, queryClient)
	if !bytes.Equal(oack, retry) || retryEndpoint.String() != queryEndpoint.String() {
		t.Fatal("OACK retransmission changed packet or transfer endpoint")
	}
	for _, expected := range [][]byte{
		[]byte("blksize\x001428\x00"),
		[]byte("tsize\x00" + strconv.Itoa(len(payload)) + "\x00"),
	} {
		if !bytes.Contains(oack, expected) {
			t.Fatalf("OACK %q does not contain %q", oack, expected)
		}
	}
	if bytes.Contains(oack, []byte("windowsize")) {
		t.Fatalf("unsupported windowsize was acknowledged: %q", oack)
	}
	// UEFI GET_FILE_SIZE aborts the size-query transfer after receiving OACK.
	peerError := append([]byte{0, 5, 0, 8}, []byte("User aborted the transfer\x00")...)
	if _, err := queryClient.WriteTo(peerError, queryEndpoint); err != nil {
		t.Fatal(err)
	}
	queryEvent := server.events.wait(t, "transfer_peer_stopped")
	if queryEvent.Level != "info" || queryEvent.Arguments["reason"] != "size_query" {
		t.Fatalf("UEFI size query treated as failure: %+v", queryEvent)
	}

	downloadClient := newTFTPRawClient(t)
	delete(options, "tsize")
	writeTFTPRequest(t, downloadClient, server.addr, 1, "ipxe-x86_64.efi", options)
	oack, downloadEndpoint := readTFTPPacket(t, downloadClient)
	if !bytes.Contains(oack, []byte("blksize\x001428\x00")) {
		t.Fatalf("download OACK did not negotiate a safe block size: %q", oack)
	}
	writeTFTPAck(t, downloadClient, downloadEndpoint, 0)

	first, dataEndpoint := readTFTPPacket(t, downloadClient)
	// Drop ACK1 as in the affected-host log: DATA1 must use the same transfer TID.
	firstRetry, retryEndpoint := readTFTPPacket(t, downloadClient)
	if !bytes.Equal(first, firstRetry) || retryEndpoint.String() != dataEndpoint.String() {
		t.Fatal("DATA retransmission changed packet or transfer endpoint")
	}
	if len(first) != blockSize+4 || binary.BigEndian.Uint16(first[2:4]) != 1 {
		t.Fatalf("unexpected DATA1: length=%d packet=%v", len(first), first[:4])
	}
	writeTFTPAck(t, downloadClient, dataEndpoint, 1)
	second, _ := readTFTPPacket(t, downloadClient)
	if len(second) != blockSize+4 || binary.BigEndian.Uint16(second[2:4]) != 2 {
		t.Fatalf("unexpected DATA2: length=%d packet=%v", len(second), second[:4])
	}
	// A duplicate ACK must not advance the transfer; only ACK2 releases EOF.
	writeTFTPAck(t, downloadClient, dataEndpoint, 1)
	writeTFTPAck(t, downloadClient, dataEndpoint, 2)
	last, _ := readTFTPPacket(t, downloadClient)
	if !bytes.Equal(last, []byte{0, 3, 0, 3}) {
		t.Fatalf("missing zero-length final block: %v", last)
	}
	writeTFTPAck(t, downloadClient, dataEndpoint, 3)
	completed := server.events.wait(t, "file_served")
	if completed.Arguments["datagramsSent"] == "0" || completed.Arguments["datagramsAcked"] == "0" {
		t.Fatalf("missing transfer diagnostics: %+v", completed)
	}
}

func TestTFTPUEFIDelayedOptionResponses(t *testing.T) {
	server := startTFTPTestServer(t, config{IPXEScript: "#!ipxe\necho delayed\n"})
	// Reset the fast test timing to the production defaults. The affected UEFI
	// firmware responded after the previous 4.7-second total retry budget.
	server.service.server.SetTimeout(0)
	server.service.server.SetRetries(0)
	server.service.server.SetBackoff(nil)

	for _, sizeQuery := range []bool{true, false} {
		name := "download"
		if sizeQuery {
			name = "size_query"
		}
		t.Run(name, func(t *testing.T) {
			client := newTFTPRawClient(t)
			options := map[string]string{"blksize": "1468", "windowsize": "4"}
			if sizeQuery {
				options["tsize"] = "0"
			}
			writeTFTPRequest(t, client, server.addr, 1, "boot.ipxe", options)
			oack, endpoint := readTFTPPacket(t, client)
			if len(oack) < 2 || oack[1] != 6 {
				t.Fatalf("expected initial OACK: %v", oack)
			}

			// Do not answer until the default five-second timeout expires. The
			// previous configuration instead sent a fatal ERROR after 4.7 seconds.
			retry, retryEndpoint := readTFTPPacketWithin(t, client, 8*time.Second)
			if len(retry) < 2 || retry[1] != 6 || !bytes.Equal(oack, retry) || retryEndpoint.String() != endpoint.String() {
				t.Fatalf("OACK was not preserved for the delayed response: %v", retry)
			}

			if sizeQuery {
				peerError := append([]byte{0, 5, 0, 8}, []byte("User aborted the transfer\x00")...)
				if _, err := client.WriteTo(peerError, endpoint); err != nil {
					t.Fatal(err)
				}
				queryEvent := server.events.wait(t, "transfer_peer_stopped")
				if queryEvent.Level != "info" || queryEvent.Arguments["reason"] != "size_query" {
					t.Fatalf("delayed UEFI size query failed: %+v", queryEvent)
				}
				return
			}

			writeTFTPAck(t, client, endpoint, 0)
			data, _ := readTFTPPacket(t, client)
			if len(data) < 4 || data[1] != 3 || binary.BigEndian.Uint16(data[2:4]) != 1 {
				t.Fatalf("delayed ACK0 did not start the download: %v", data)
			}
			writeTFTPAck(t, client, endpoint, 1)
			server.events.wait(t, "file_served")
		})
	}
}

func TestTFTPServesConfiguredScripts(t *testing.T) {
	const script = "#!ipxe\necho configured\n"
	server := startTFTPTestServer(t, config{IPXEScript: script})
	for _, name := range []string{"autoexec.ipxe", "boot.ipxe"} {
		client, err := tftp.NewClient(server.addr.String())
		if err != nil {
			t.Fatal(err)
		}
		client.SetTimeout(time.Second)
		client.RequestTSize(true)
		transfer, err := client.Receive(name, "octet")
		if err != nil {
			t.Fatal(err)
		}
		size, ok := transfer.(tftp.IncomingTransfer).Size()
		if !ok || size != int64(len(script)) {
			t.Fatalf("wrong script tsize: %d %v", size, ok)
		}
		var content bytes.Buffer
		if _, err = transfer.WriteTo(&content); err != nil {
			t.Fatal(err)
		}
		if content.String() != script {
			t.Fatalf("wrong script: %q", content.String())
		}
	}
}

func TestTFTPConcurrentLimitAndStopReleaseActiveTransfer(t *testing.T) {
	server := startTFTPTestServer(t, config{IPXEScript: "#!ipxe", MaxTransfers: 1})
	first := newTFTPRawClient(t)
	writeTFTPRequest(t, first, server.addr, 1, "boot.ipxe", nil)
	if packet, _ := readTFTPPacket(t, first); len(packet) < 4 || packet[1] != 3 {
		t.Fatalf("first transfer did not start: %v", packet)
	}
	second := newTFTPRawClient(t)
	writeTFTPRequest(t, second, server.addr, 1, "boot.ipxe", nil)
	if packet, _ := readTFTPPacket(t, second); len(packet) < 4 || packet[1] != 5 || !bytes.Contains(packet, []byte("server busy")) {
		t.Fatalf("transfer limit was not enforced: %v", packet)
	}
	if rejected := server.events.wait(t, "request_rejected"); rejected.Arguments["reason"] != "server_busy" {
		t.Fatalf("unexpected rejection: %+v", rejected)
	}
	started := time.Now()
	server.stop()
	if elapsed := time.Since(started); elapsed > time.Second {
		t.Fatalf("stop left an active transfer behind: %s", elapsed)
	}
	if cancelled := server.events.wait(t, "transfer_cancelled"); cancelled.Level != "info" {
		t.Fatalf("stop was reported as a failure: %+v", cancelled)
	}
}

func TestTFTPRejectsWritesAndPathEscapes(t *testing.T) {
	server := startTFTPTestServer(t, config{})
	for _, test := range []struct {
		name, filename, message, eventCode string
		opcode                             byte
	}{
		{name: "write", filename: "upload", opcode: 2, message: "write requests", eventCode: "transfer_failed"},
		{name: "escape", filename: "../private", opcode: 1, message: "file not found", eventCode: "file_unavailable"},
	} {
		t.Run(test.name, func(t *testing.T) {
			client := newTFTPRawClient(t)
			writeTFTPRequest(t, client, server.addr, test.opcode, test.filename, nil)
			packet, _ := readTFTPPacket(t, client)
			if len(packet) < 4 || packet[1] != 5 || !bytes.Contains(packet, []byte(test.message)) {
				t.Fatalf("request was not rejected: %v", packet)
			}
			server.events.wait(t, test.eventCode)
		})
	}
}

func TestTFTPStreamMatchesSource(t *testing.T) {
	payload := bytes.Repeat([]byte("netboot"), 4096)
	root := t.TempDir()
	if err := os.WriteFile(filepath.Join(root, "boot.bin"), payload, 0o600); err != nil {
		t.Fatal(err)
	}
	server := startTFTPTestServer(t, config{Root: root})
	client, err := tftp.NewClient(server.addr.String())
	if err != nil {
		t.Fatal(err)
	}
	client.SetTimeout(time.Second)
	client.SetBlockSize(1024)
	transfer, err := client.Receive("boot.bin", "octet")
	if err != nil {
		t.Fatal(err)
	}
	var downloaded bytes.Buffer
	n, err := transfer.WriteTo(&downloaded)
	if err != nil || n != int64(len(payload)) || !bytes.Equal(downloaded.Bytes(), payload) {
		t.Fatalf("download differs: bytes=%d error=%v", n, err)
	}
}
