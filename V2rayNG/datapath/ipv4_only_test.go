package datapath

import (
	"testing"

	"gvisor.dev/gvisor/pkg/tcpip"
	"gvisor.dev/gvisor/pkg/tcpip/header"
	"gvisor.dev/gvisor/pkg/tcpip/link/channel"
	"gvisor.dev/gvisor/pkg/tcpip/network/ipv4"
	"gvisor.dev/gvisor/pkg/tcpip/network/ipv6"
)

func TestDatapathRegistersIPv4Only(t *testing.T) {
	netStack := newProtocolStack()
	defer netStack.Close()

	if err := netStack.CreateNIC(nicID, channel.New(8, 1500, "")); err != nil {
		t.Fatalf("CreateNIC: %v", err)
	}
	netStack.SetRouteTable([]tcpip.Route{
		{Destination: header.IPv4EmptySubnet, NIC: nicID},
	})

	v4, err := netStack.FindRoute(nicID, tcpip.Address{}, tcpip.AddrFrom4([4]byte{1, 1, 1, 1}), ipv4.ProtocolNumber, false)
	if err != nil {
		t.Fatalf("IPv4 route unavailable: %v", err)
	}
	v4.Release()

	if v6, err := netStack.FindRoute(nicID, tcpip.Address{}, tcpip.AddrFrom16([16]byte{0x20, 1, 0x48, 0x60}), ipv6.ProtocolNumber, false); err == nil {
		v6.Release()
		t.Fatal("IPv6 route unexpectedly available in the IPv4-only datapath")
	}
}
