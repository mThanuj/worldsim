package worldsim.net;

import java.io.IOException;

/** A message that cannot be understood: truncated, oversized, unknown or invalid. The connection is not usable after it. */
public final class ProtocolException extends IOException {

    private static final long serialVersionUID = 1L;

    public ProtocolException(String message) {
        super(message);
    }
}
