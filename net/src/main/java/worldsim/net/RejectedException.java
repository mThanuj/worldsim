package worldsim.net;

import java.io.IOException;

/** The server refused the client; {@link #getMessage()} is a reason a person can read. */
public final class RejectedException extends IOException {

    private static final long serialVersionUID = 1L;

    public RejectedException(String reason) {
        super(reason);
    }
}
