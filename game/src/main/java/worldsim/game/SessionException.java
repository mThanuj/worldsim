package worldsim.game;

/** The world could not be started or joined; the message is for the person at the keyboard. */
public final class SessionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public SessionException(String message, Throwable cause) {
        super(message, cause);
    }
}
