package worldsim.net;

/** What a {@link Message.ClockMessage} asks the server's clock to do. */
public enum ClockAction {
    PAUSE,
    RESUME,
    SET_SPEED
}
