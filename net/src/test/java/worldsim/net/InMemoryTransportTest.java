package worldsim.net;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.EOFException;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class InMemoryTransportTest {

    @Test
    void whatOneEndSendsTheOtherReceivesInBothDirections() throws IOException {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("client", "server");
        pair.first().send(new Message.Ping(1));
        pair.first().send(new Message.Ping(2));
        pair.second().send(new Message.Pong(3));
        assertThat(pair.second().receive()).isEqualTo(new Message.Ping(1));
        assertThat(pair.second().receive()).isEqualTo(new Message.Ping(2));
        assertThat(pair.first().receive()).isEqualTo(new Message.Pong(3));
        assertThat(pair.first().describe()).isEqualTo("client");
    }

    @Test
    void messagesSentBeforeTheCloseAreStillDeliveredAndThenTheReaderSeesTheEnd() throws IOException {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("a", "b");
        pair.first().send(new Message.Rejected("no room"));
        pair.first().close();
        assertThat(pair.second().receive()).isEqualTo(new Message.Rejected("no room"));
        assertThatThrownBy(() -> pair.second().receive()).isInstanceOf(EOFException.class);
        assertThatThrownBy(() -> pair.second().receive()).as("the end is permanent").isInstanceOf(EOFException.class);
    }

    @Test
    void sendingOnAClosedOrAbandonedConnectionFails() {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("a", "b");
        pair.second().close();
        assertThat(pair.first().isOpen()).isFalse();
        assertThatThrownBy(() -> pair.first().send(new Message.Ping(1))).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> pair.second().send(new Message.Ping(1))).isInstanceOf(IOException.class);
    }

    @Test
    void receiveWithATimeoutGivesUpWhenNothingArrives() throws IOException {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("a", "b");
        assertThatThrownBy(() -> pair.first().receive(30)).isInstanceOf(SocketTimeoutException.class);
        pair.second().send(new Message.Ping(5));
        assertThat(pair.first().receive(1000)).isEqualTo(new Message.Ping(5));
    }

    @Test
    void closingReleasesAReaderThatIsWaiting() throws InterruptedException {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("a", "b");
        AtomicReference<Throwable> seen = new AtomicReference<>();
        Thread reader = new Thread(() -> {
            try {
                pair.first().receive();
            } catch (IOException e) {
                seen.set(e);
            }
        });
        reader.start();
        Thread.sleep(50);
        pair.first().close();
        reader.join(5000);
        assertThat(reader.isAlive()).isFalse();
        assertThat(seen.get()).isInstanceOf(EOFException.class);
    }

    @Test
    void messagesTravelAsEncodedBytesSoAnOverlongFieldIsRefusedAtTheSender() {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("a", "b");
        assertThatThrownBy(() -> pair.first().send(new Message.Chat("a", "x".repeat(Protocol.MAX_TEXT_CHARS + 1))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void closingTwiceIsHarmless() {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("a", "b");
        pair.first().close();
        pair.first().close();
        assertThat(pair.first().isOpen()).isFalse();
    }
}
