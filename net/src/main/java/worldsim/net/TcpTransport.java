package worldsim.net;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/** A connection over one TCP socket. Each message is a 4-byte length and then that many bytes of {@link Codec} output. */
public final class TcpTransport implements Transport {

    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final Object sendLock = new Object();
    private final String description;

    public TcpTransport(Socket socket) throws IOException {
        this.socket = socket;
        socket.setTcpNoDelay(true);
        this.in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        this.out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        this.description = String.valueOf(socket.getRemoteSocketAddress());
    }

    /** Connects to a server; throws {@link IOException} if it cannot be reached within the time. */
    public static TcpTransport connect(String host, int port, int timeoutMillis) throws IOException {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, port), timeoutMillis);
            return new TcpTransport(socket);
        } catch (IOException e) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // the connect failure is the interesting one
            }
            throw e;
        }
    }

    @Override
    public void send(Message message) throws IOException {
        byte[] bytes = Codec.encode(message);
        if (bytes.length > Protocol.MAX_FRAME_BYTES) {
            throw new IOException("message of " + bytes.length + " bytes is over the frame limit");
        }
        synchronized (sendLock) {
            out.writeInt(bytes.length);
            out.write(bytes);
            out.flush();
        }
    }

    @Override
    public Message receive() throws IOException {
        return receive(0);
    }

    @Override
    public Message receive(long timeoutMillis) throws IOException {
        socket.setSoTimeout((int) Math.max(0, Math.min(timeoutMillis, Integer.MAX_VALUE)));
        int length;
        try {
            length = in.readInt();
        } catch (EOFException e) {
            throw new EOFException("the connection is closed");
        }
        if (length < 1 || length > Protocol.MAX_FRAME_BYTES) {
            throw new ProtocolException("frame length " + length + " is out of range");
        }
        byte[] frame = new byte[length];
        in.readFully(frame);
        return Codec.decode(frame);
    }

    @Override
    public boolean isOpen() {
        return !socket.isClosed();
    }

    @Override
    public String describe() {
        return description;
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // closing is best effort
        }
    }
}
