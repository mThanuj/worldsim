package worldsim.net;

/** Constants of the wire protocol. */
public final class Protocol {

    /** Bumped whenever any message changes. A client and a server with different versions refuse each other. */
    public static final int VERSION = 1;

    public static final int DEFAULT_PORT = 47200;

    /** The largest frame a transport accepts, in bytes. */
    public static final int MAX_FRAME_BYTES = 1 << 20;

    public static final int MAX_NAME_CHARS = 24;
    public static final int MAX_PASSWORD_CHARS = 64;
    /** The longest chat line or rejection reason, in characters. */
    public static final int MAX_TEXT_CHARS = 200;
    public static final int MAX_PAYLOAD_BYTES = 65_536;
    /** The most entries any list in a message may hold. */
    public static final int MAX_LIST_ENTRIES = 256;

    /** The nation number that means "no nation": watching only. */
    public static final int SPECTATOR = -1;

    private Protocol() {}
}
