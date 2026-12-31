package datapath

import (
	"testing"

	"gvisor.dev/gvisor/pkg/tcpip"
	"gvisor.dev/gvisor/pkg/tcpip/header"
	"gvisor.dev/gvisor/pkg/tcpip/link/channel"
	"gvisor.dev/gvisor/pkg/tcpip/network/ipv4"
	"gvisor.dev/gvisor/pkg/tcpip/network/ipv6"
	"gvisor.dev/gvisor/pkg/tcpip/stack"
)

func TestDatapathRegistersIPv4AndIPv6(t *testing.T) {
	netStack := newProtocolStack()
	defer netStack.Close()

	if err := netStack.CreateNIC(nicID, channel.New(8, 1500, "")); err != nil {
		t.Fatalf("CreateNIC: %v", err)
	}

	addresses := []tcpip.ProtocolAddress{
		{
			Protocol: ipv4.ProtocolNumber,
			AddressWithPrefix: tcpip.AddrFrom4([4]byte{192, 0, 2, 2}).WithPrefix(),
		},
		{
			Protocol: ipv6.ProtocolNumber,
			AddressWithPrefix: tcpip.AddrFrom16([16]byte{
				0x20, 0x01, 0x0d, 0xb8, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2,
			}).WithPrefix(),
		},
	}
	for _, address := range addresses {
		if err := netStack.AddProtocolAddress(nicID, address, stack.AddressProperties{}); err != nil {
			t.Fatalf("Add %d address: %v", address.Protocol, err)
		}
	}

	netStack.SetRouteTable([]tcpip.Route{
		{Destination: header.IPv4EmptySubnet, NIC: nicID},
		{Destination: header.IPv6EmptySubnet, NIC: nicID},
	})

	tests := []struct {
		name     string
		protocol tcpip.NetworkProtocolNumber
		address  tcpip.Address
	}{
		{
			name:     "IPv4",
			protocol: ipv4.ProtocolNumber,
			address:  tcpip.AddrFrom4([4]byte{1, 1, 1, 1}),
		},
		{
			name:     "IPv6",
			protocol: ipv6.ProtocolNumber,
			address: tcpip.AddrFrom16([16]byte{
				0x20, 0x01, 0x0d, 0xb8, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1,
			}),
		},
	}

	for _, test := range tests {
		t.Run(test.name, func(t *testing.T) {
			route, err := netStack.FindRoute(nicID, tcpip.Address{}, test.address, test.protocol, false)
			if err != nil {
				t.Fatalf("%s route unavailable: %v", test.name, err)
			}
			route.Release()
		})
	}
}
