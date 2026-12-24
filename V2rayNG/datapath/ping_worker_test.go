package datapath

import (
	"errors"
	"testing"
	"time"
)

func TestPingWorkerWaitWaitsForActiveEcho(t *testing.T) {
	started := make(chan struct{})
	release := make(chan struct{})
	forwarder := newPingForwarder(
		func(echoRequest, time.Duration) ([]byte, error) {
			close(started)
			<-release
			return nil, errors.New("simulated echo completion")
		},
		func([]byte) error { return nil },
	)

	forwarder.dispatch(echoRequest{})
	select {
	case <-started:
	case <-time.After(time.Second):
		t.Fatal("ping echo worker did not start")
	}
	forwarder.close()

	waitReturned := make(chan struct{})
	go func() {
		forwarder.wait()
		close(waitReturned)
	}()

	select {
	case <-waitReturned:
		close(release)
		t.Fatal("ping worker wait returned before the active echo completed")
	case <-time.After(25 * time.Millisecond):
	}

	close(release)
	select {
	case <-waitReturned:
	case <-time.After(time.Second):
		t.Fatal("ping worker wait did not finish after the echo completed")
	}
}

func TestPingCloseRejectsNewEchoWorkers(t *testing.T) {
	calls := 0
	forwarder := newPingForwarder(
		func(echoRequest, time.Duration) ([]byte, error) {
			calls++
			return nil, nil
		},
		func([]byte) error { return nil },
	)
	forwarder.close()
	forwarder.dispatch(echoRequest{})
	forwarder.wait()

	if calls != 0 {
		t.Fatalf("echo function called %d times after close, want 0", calls)
	}
	if len(forwarder.inFlight) != 0 {
		t.Fatalf("%d ping workers remain after wait, want 0", len(forwarder.inFlight))
	}
}
