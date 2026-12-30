package worldsim.net;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.ConnectException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Needs real sockets (on the loopback interface), so it runs under Gradle, not in the sandboxed scratch runner. */
class TcpTransportTcpTest {

    private TcpAcceptor acceptor;
    private final BlockingQueue<Transport> accepted = new LinkedBlockingQueue<>();

    @BeforeEach
    void listen() throws IOException {
        acceptor = new TcpAcceptor(0, accepted::add);
        acceptor.start();
    }

    @AfterEach
    void stop() {
        acceptor.close();
        accepted.forEach(Transport::close);
    }

    private Transport serverEnd() throws InterruptedException {
        Transport transport = accepted.poll(5, TimeUnit.SECONDS);
        assertThat(transport).as("a connection arrives").isNotNull();
        return transport;
    }

    @Test
    void aFreePortIsPickedAndMessagesTravelBothWays() throws Exception {
        assertThat(acceptor.port()).isGreaterThan(0);
        try (TcpTransport client = TcpTransport.connect("127.0.0.1", acceptor.port(), 2000)) {
            Transport server = serverEnd();
            client.send(new Message.Hello(Protocol.VERSION, "Ada", ""));
            assertThat(server.receive(5000)).isEqualTo(new Message.Hello(Protocol.VERSION, "Ada", ""));
            server.send(new Message.Welcome(
                    worldsim.world.gen.WorldGenConfig.defaults(1), 5, Mode.SOLO, worldsim.sim.Speed.X1, 0, List.of()));
            assertThat(client.receive(5000)).isInstanceOf(Message.Welcome.class);
            assertThat(server.describe()).contains("127.0.0.1");
        }
    }

    @Test
    void manyMessagesArriveInOrder() throws Exception {
        try (TcpTransport client = TcpTransport.connect("127.0.0.1", acceptor.port(), 2000)) {
            Transport server = serverEnd();
            for (long i = 0; i < 500; i++) {
                client.send(new Message.Ping(i));
            }
            for (long i = 0; i < 500; i++) {
                assertThat(server.receive(5000)).isEqualTo(new Message.Ping(i));
            }
        }
    }

    @Test
    void closingOneEndGivesTheOtherAnEndOfStream() throws Exception {
        TcpTransport client = TcpTransport.connect("127.0.0.1", acceptor.port(), 2000);
        Transport server = serverEnd();
        client.send(new Message.Ping(1));
        client.close();
        assertThat(server.receive(5000)).isEqualTo(new Message.Ping(1));
        assertThatThrownBy(() -> server.receive(5000)).isInstanceOf(EOFException.class);
        assertThat(client.isOpen()).isFalse();
    }

    @Test
    void receiveWithATimeoutGivesUpWhenNothingArrives() throws Exception {
        TcpTransport client = TcpTransport.connect("127.0.0.1", acceptor.port(), 2000);
        Transport server = serverEnd();
        assertThatThrownBy(() -> server.receive(100)).isInstanceOf(SocketTimeoutException.class);
        assertThat(client.isOpen()).isTrue();
        client.close();
    }

    @Test
    void anOversizedOrEmptyFrameLengthIsRejectedWithoutReadingIt() throws Exception {
        try (Socket raw = new Socket("127.0.0.1", acceptor.port())) {
            Transport server = serverEnd();
            DataOutputStream out = new DataOutputStream(raw.getOutputStream());
            out.writeInt(Protocol.MAX_FRAME_BYTES + 1);
            out.flush();
            assertThatThrownBy(() -> server.receive(5000)).isInstanceOf(ProtocolException.class).hasMessageContaining("out of range");
        }
        try (Socket raw = new Socket("127.0.0.1", acceptor.port())) {
            Transport server = serverEnd();
            DataOutputStream out = new DataOutputStream(raw.getOutputStream());
            out.writeInt(0);
            out.flush();
            assertThatThrownBy(() -> server.receive(5000)).isInstanceOf(ProtocolException.class);
        }
    }

    @Test
    void aFrameThatIsNotAMessageIsRejected() throws Exception {
        try (Socket raw = new Socket("127.0.0.1", acceptor.port())) {
            Transport server = serverEnd();
            DataOutputStream out = new DataOutputStream(raw.getOutputStream());
            out.writeInt(3);
            out.write(new byte[] {99, 1, 2});
            out.flush();
            assertThatThrownBy(() -> server.receive(5000)).isInstanceOf(ProtocolException.class).hasMessageContaining("unknown message type");
        }
    }

    @Test
    void everyConnectionIsHandedToTheCallbackAndClosingStopsAccepting() throws Exception {
        List<TcpTransport> clients = List.of(
                TcpTransport.connect("127.0.0.1", acceptor.port(), 2000),
                TcpTransport.connect("127.0.0.1", acceptor.port(), 2000),
                TcpTransport.connect("127.0.0.1", acceptor.port(), 2000));
        for (int i = 0; i < 3; i++) {
            serverEnd();
        }
        clients.forEach(TcpTransport::close);
        int port = acceptor.port();
        acceptor.close();
        assertThatThrownBy(() -> TcpTransport.connect("127.0.0.1", port, 500)).isInstanceOf(ConnectException.class);
    }
}
