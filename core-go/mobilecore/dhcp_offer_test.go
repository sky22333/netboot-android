package mobilecore

import (
	"bytes"
	"net"
	"testing"
)

func TestDHCPReportsBootOfferTakenByAnotherServer(t *testing.T) {
	for _, mode := range []string{ModeProxy, ModeDHCP} {
		for _, port := range []string{"67", "4011"} {
			t.Run(mode+"/"+port, func(t *testing.T) {
				cfg := testDHCPConfig(mode)
				listener := &discoveryEvents{}
				pool := newLeasePool(cfg.DHCP)
				other := net.ParseIP("192.168.50.99").To4()
				uuid := append([]byte{0}, bytes.Repeat([]byte{0x42}, 16)...)
				request := requestOptions(3, map[byte][]byte{
					43: {71, 4, 0, 0, 0, 0, 255}, 54: other, 94: {1, 3, 16}, 97: uuid,
				}, "192.168.50.40")
				reply, _ := buildDHCPResponse(request, cfg, pool, port, &eventSink{listener: listener})
				if reply != nil {
					t.Fatal("a boot request for another server was answered")
				}
				if !hasOfferEvent(listener.events, "192.168.50.99") {
					t.Fatalf("missing diagnostic: %+v", listener.events)
				}
			})
		}
	}
}

func TestDHCPReportsLeaseTakenByAnotherServer(t *testing.T) {
	cfg := testDHCPConfig(ModeDHCP)
	listener := &discoveryEvents{}
	pool := newLeasePool(cfg.DHCP)
	other := net.ParseIP("192.168.50.99").To4()
	request := requestOptions(3, map[byte][]byte{54: other}, "")
	reply, _ := buildDHCPResponse(request, cfg, pool, "67", &eventSink{listener: listener})
	if reply != nil {
		t.Fatal("a lease request for another server was answered")
	}
	if !hasOfferEvent(listener.events, "192.168.50.99") {
		t.Fatalf("missing diagnostic: %+v", listener.events)
	}
}

func hasOfferEvent(events []event, selected string) bool {
	for _, item := range events {
		if item.Code == "offer_taken_by_other_server" && item.Arguments["selected"] == selected {
			return true
		}
	}
	return false
}
