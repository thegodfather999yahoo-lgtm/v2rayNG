package datapath

import (
	"testing"
	"time"
)

func TestUDPBindingCapacityIsBounded(t *testing.T) {
	if !canCreateUDPBinding(maxUDPBindings - 1) {
		t.Fatal("last available UDP binding slot was rejected")
	}
	if canCreateUDPBinding(maxUDPBindings) {
		t.Fatal("UDP binding beyond the configured limit was accepted")
	}
}

func TestUDPFlowCapacityIsBounded(t *testing.T) {
	if !canCreateUDPFlow(maxUDPFlows - 1) {
		t.Fatal("last available UDP flow slot was rejected")
	}
	if canCreateUDPFlow(maxUDPFlows) {
		t.Fatal("UDP flow beyond the configured limit was accepted")
	}
}

func TestUDPBufferBudgetStaysWithin32MiB(t *testing.T) {
	// Each live flow owns one max-sized send buffer and each live binding
	// receive worker owns one receive buffer. Include retired workers until exit.
	const budgetBytes = int64(32 << 20)
	allocatedBytes := int64(maxUDPFlows+maxUDPBindings) * int64(maxDatagramSize)
	if allocatedBytes > budgetBytes {
		t.Fatalf("UDP buffers may use %d bytes, over the %d-byte budget", allocatedBytes, budgetBytes)
	}
}

func TestRetiredUDPBindingWorkerReleasesReservationOnce(t *testing.T) {
	mapper := &udpMapper{bindingCount: 1}
	binding := &udpBinding{mapper: mapper, counted: true}

	mapper.bindingWorkerExited(binding)
	if mapper.bindingCount != 0 {
		t.Fatalf("bindingCount after worker exit = %d, want 0", mapper.bindingCount)
	}

	mapper.bindingWorkerExited(binding)
	if mapper.bindingCount != 0 {
		t.Fatalf("bindingCount after repeated worker exit = %d, want 0", mapper.bindingCount)
	}
}


func TestTCPFlowLimiterBoundsEstablishedConnections(t *testing.T) {
	limiter := newTCPFlowLimiter(2)
	if !limiter.tryAcquire() {
		t.Fatal("first TCP slot was rejected")
	}
	if !limiter.tryAcquire() {
		t.Fatal("second TCP slot was rejected")
	}
	if limiter.tryAcquire() {
		t.Fatal("TCP connection beyond the configured cap was accepted")
	}

	limiter.release()
	if !limiter.tryAcquire() {
		t.Fatal("released TCP slot was not available")
	}

	limiter.release()
	limiter.release()
	if !limiter.tryAcquire() {
		t.Fatal("all TCP slots should be available after release")
	}
	limiter.release()
}


func TestTCPFlowLimiterCloseCancelsAndWaitsForActiveFlow(t *testing.T) {
	limiter := newTCPFlowLimiter(1)
	if !limiter.tryAcquire() {
		t.Fatal("TCP slot was rejected")
	}

	limiter.close()
	select {
	case <-limiter.ctx.Done():
	default:
		t.Fatal("closing the TCP limiter did not cancel pending dials")
	}
	if limiter.tryAcquire() {
		t.Fatal("TCP flow was accepted after close")
	}

	waited := make(chan struct{})
	go func() {
		limiter.wait()
		close(waited)
	}()
	limiter.release()
	select {
	case <-waited:
	case <-time.After(time.Second):
		t.Fatal("TCP limiter wait did not finish after flow release")
	}
}
