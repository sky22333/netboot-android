package mobilecore

import (
	"context"
	"errors"
	"fmt"
	"io"
	"net"
	"os"
	"strconv"
	"strings"
	"time"

	tftp "github.com/pin/tftp/v3"
)

const tftpMaxBlockSize = 1428

var (
	errTFTPFileUnavailable = errors.New("file not found")
	errTFTPServerBusy      = errors.New("server busy")
)

type tftpService struct {
	conn      net.PacketConn
	cfg       config
	sink      *eventSink
	server    *tftp.Server
	semaphore chan struct{}
}

func newTFTPService(ctx context.Context, conn net.PacketConn, cfg config, sink *eventSink) *tftpService {
	service := &tftpService{
		conn: conn, cfg: cfg, sink: sink,
		semaphore: make(chan struct{}, cfg.MaxTransfers),
	}
	service.server = tftp.NewServer(service.readHandler, nil)
	service.server.SetTimeout(time.Second)
	// Four total attempts stay within the caller's five-second stop deadline.
	service.server.SetRetries(3)
	service.server.SetBackoff(func(attempt int) time.Duration {
		return time.Duration(1<<attempt) * 100 * time.Millisecond
	})
	service.server.SetBlockSize(tftpMaxBlockSize)
	service.server.SetHook(tftpEventHook{ctx: ctx, sink: sink})
	return service
}

func (s *tftpService) Serve() error {
	return s.server.Serve(s.conn)
}

func (s *tftpService) Shutdown() {
	s.server.Shutdown()
	// Also cover Stop racing the start of Serve before the library stores conn.
	_ = s.conn.Close()
}

func (s *tftpService) readHandler(filename string, output io.ReaderFrom) error {
	select {
	case s.semaphore <- struct{}{}:
		defer func() { <-s.semaphore }()
	default:
		return errTFTPServerBusy
	}

	reader, size, err := s.open(filename)
	if err != nil {
		return errTFTPFileUnavailable
	}
	transfer := output.(tftp.OutgoingTransfer)
	transfer.SetSize(size)
	client := transfer.RemoteAddr()
	s.sink.emit("info", "tftp", "transfer_started", map[string]string{
		"client": client.String(),
		"path":   filename,
		"bytes":  strconv.FormatInt(size, 10),
	})

	defer reader.Close()
	_, err = output.ReadFrom(reader)
	return err
}

func (s *tftpService) open(filename string) (io.ReadCloser, int64, error) {
	if isScriptName(filename) {
		return io.NopCloser(strings.NewReader(s.cfg.IPXEScript)), int64(len(s.cfg.IPXEScript)), nil
	}
	path, err := safeReadPath(s.cfg.Root, filename)
	if err != nil {
		return nil, 0, err
	}
	file, err := os.Open(path)
	if err != nil {
		return nil, 0, err
	}
	info, err := file.Stat()
	if err != nil {
		_ = file.Close()
		return nil, 0, err
	}
	return file, info.Size(), nil
}

type tftpEventHook struct {
	ctx  context.Context
	sink *eventSink
}

func (h tftpEventHook) OnSuccess(stats tftp.TransferStats) {
	h.sink.emit("info", "tftp", "file_served", tftpEventArguments(stats))
}

func (h tftpEventHook) OnFailure(stats tftp.TransferStats, transferErr error) {
	level, code, reason := "warning", "transfer_failed", "transfer_error"
	switch {
	case stats.Filename == "":
		code, reason = "request_rejected", "invalid_request"
	case errors.Is(transferErr, errTFTPServerBusy):
		code, reason = "request_rejected", "server_busy"
	case errors.Is(transferErr, errTFTPFileUnavailable):
		code, reason = "file_unavailable", "file_unavailable"
	case h.ctx.Err() != nil:
		level, code, reason = "info", "transfer_cancelled", "cancelled"
	case isUEFISizeQuery(stats, transferErr):
		level, code, reason = "info", "transfer_peer_stopped", "size_query"
	case strings.Contains(transferErr.Error(), "code="):
		code, reason = "transfer_peer_stopped", "peer_error"
	default:
		var networkError net.Error
		if errors.As(transferErr, &networkError) && networkError.Timeout() {
			code, reason = "transfer_timeout", "ack_timeout"
		}
	}
	arguments := tftpEventArguments(stats)
	arguments["reason"] = reason
	if strings.Contains(transferErr.Error(), "code=") ||
		errors.Is(transferErr, errTFTPServerBusy) || errors.Is(transferErr, errTFTPFileUnavailable) {
		arguments["error"] = transferErr.Error()
	}
	h.sink.emit(level, "tftp", code, arguments)
}

func isUEFISizeQuery(stats tftp.TransferStats, err error) bool {
	_, requested := stats.Opts["tsize"]
	return requested && strings.Contains(err.Error(), "sending block 0: code=8")
}

func tftpEventArguments(stats tftp.TransferStats) map[string]string {
	client := stats.RemoteAddr.String()
	if stats.Tid != 0 {
		client = net.JoinHostPort(client, strconv.Itoa(stats.Tid))
	}
	return map[string]string{
		"client":         client,
		"path":           stats.Filename,
		"duration":       strconv.FormatInt(stats.Duration.Milliseconds(), 10),
		"datagramsSent":  strconv.Itoa(stats.DatagramsSent),
		"datagramsAcked": strconv.Itoa(stats.DatagramsAcked),
		"options":        fmt.Sprint(stats.Opts),
	}
}
