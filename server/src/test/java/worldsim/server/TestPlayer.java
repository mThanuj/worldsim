package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import worldsim.net.InMemoryTransport;
import worldsim.net.Message;
import worldsim.net.Protocol;
import worldsim.net.Transport;

/** A scripted client end for server tests: talks raw messages over an in-memory transport. */
final class TestPlayer implements AutoCloseable {

    static final long WAIT_MILLIS = 8_000;

    final Transport transport;
    Message.Welcome welcome;
    int nation = Protocol.SPECTATOR;

    private TestPlayer(Transport transport) {
        this.transport = transport;
    }

    /** Connects without saying anything. */
    static TestPlayer connect(GameServer server) {
        InMemoryTransport.Pair pair = InMemoryTransport.pair("test-player", "server-side");
        server.accept(pair.second());
        return new TestPlayer(pair.first());
    }

    /** Connects, says hello, and takes the nation (or spectates); fails the test if the server refuses. */
    static TestPlayer join(GameServer server, String name, int nationChoice) throws IOException {
        return join(server, name, "", nationChoice);
    }

    static TestPlayer join(GameServer server, String name, String password, int nationChoice) throws IOException {
        TestPlayer player = connect(server);
        player.send(new Message.Hello(Protocol.VERSION, name, password));
        player.welcome = player.next(Message.Welcome.class);
        player.send(new Message.ChooseNation(nationChoice));
        player.nation = player.next(Message.Joined.class).nation();
        return player;
    }

    void send(Message message) throws IOException {
        transport.send(message);
    }

    /** The next message of the given type; other messages are skipped (pings are answered). Fails if the server refuses. */
    <T extends Message> T next(Class<T> type) throws IOException {
        while (true) {
            Message message = transport.receive(WAIT_MILLIS);
            if (type.isInstance(message)) {
                return type.cast(message);
            }
            if (message instanceof Message.Ping ping) {
                transport.send(new Message.Pong(ping.token()));
            } else if (message instanceof Message.Rejected rejected) {
                throw new AssertionError("the server refused: " + rejected.reason());
            }
        }
    }

    /** The reason of the refusal that comes next (skipping nothing else). */
    String refusal() throws IOException {
        Message message = transport.receive(WAIT_MILLIS);
        assertThat(message).isInstanceOf(Message.Rejected.class);
        return ((Message.Rejected) message).reason();
    }

    /** True once the server has closed this connection (all queued messages read). */
    boolean endsWithin(long millis) {
        long deadline = System.nanoTime() + millis * 1_000_000;
        while (System.nanoTime() < deadline) {
            try {
                transport.receive(50);
            } catch (java.io.EOFException e) {
                return true;
            } catch (java.net.SocketTimeoutException e) {
                // nothing yet
            } catch (IOException e) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void close() {
        transport.close();
    }
}
