package worldsim.desktop;

/**
 * Turns a stream of "something changed" observations into one "restart now" decision: the
 * fingerprint must stay the same for a quiet period after its last change, so a build that writes
 * many files in a burst causes one restart, after it has finished.
 */
public final class ChangeDebouncer {

    private final long quietMillis;
    private long lastSignature;
    private boolean pending;
    private long lastChangeAt;

    /** Starts from the fingerprint of the files as they are now (no change pending). */
    public ChangeDebouncer(long quietMillis, long initialSignature) {
        this.quietMillis = quietMillis;
        this.lastSignature = initialSignature;
    }

    /** Feeds the current fingerprint and time; returns true exactly once per settled change. */
    public boolean shouldRestart(long signature, long nowMillis) {
        if (signature != lastSignature) {
            lastSignature = signature;
            lastChangeAt = nowMillis;
            pending = true;
            return false;
        }
        if (pending && nowMillis - lastChangeAt >= quietMillis) {
            pending = false;
            return true;
        }
        return false;
    }
}
