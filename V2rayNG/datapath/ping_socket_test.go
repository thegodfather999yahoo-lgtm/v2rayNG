//go:build linux

package datapath

import (
	"errors"
	"testing"

	"gvisor.dev/gvisor/pkg/tcpip"
)

func TestPingSocketRejectsUnboundVPNNetwork(t *testing.T) {
	binding := &networkBinding{}
	request := echoRequest{destination: tcpip.AddrFrom4([4]byte{1, 1, 1, 1})}

	_, err := binding.openPingSocket(request)
	if !errors.Is(err, errVPNNetworkUnavailable) {
		t.Fatalf("openPingSocket() error = %v, want %v", err, errVPNNetworkUnavailable)
	}
}
