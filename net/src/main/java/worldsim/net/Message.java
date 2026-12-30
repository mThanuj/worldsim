package worldsim.net;

import java.util.Arrays;
import java.util.List;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/** Everything a client and a server say to each other. See {@link Codec} for the bytes. */
public sealed interface Message {

    /**
     * One nation as listed in the welcome.
     *
     * @param nation the founding nation number
     * @param name   its display name
     * @param holder the name of the player who leads it, or an empty string if it is free
     */
    record NationInfo(int nation, String name, String holder) {}

    /**
     * One person connected to or known by the server.
     *
     * @param name      the player's name
     * @param nation    the nation they lead, or {@link Protocol#SPECTATOR}
     * @param connected whether they are connected now
     */
    record PlayerInfo(String name, int nation, boolean connected) {}

    /** The client's first message. */
    record Hello(int protocolVersion, String playerName, String password) implements Message {}

    /**
     * The server accepts the client so far.
     *
     * @param config           the world to generate (generation is deterministic)
     * @param worldFingerprint the fingerprint the generated world must have
     * @param mode             how the clock runs
     * @param fixedSpeed       the speed of a multiplayer world (solo: the current speed)
     * @param day              the current day
     * @param nations          the founding nations and who leads them
     */
    record Welcome(
            WorldGenConfig config,
            long worldFingerprint,
            Mode mode,
            Speed fixedSpeed,
            long day,
            List<NationInfo> nations)
            implements Message {

        public Welcome {
            nations = List.copyOf(nations);
        }
    }

    /** The server refuses; the reason is for a person to read. */
    record Rejected(String reason) implements Message {}

    /** The client picks a nation, or {@link Protocol#SPECTATOR}. */
    record ChooseNation(int nation) implements Message {}

    /** The server confirms the nation the client leads, or {@link Protocol#SPECTATOR}. */
    record Joined(int nation) implements Message {}

    /** The state of the world, with the clock state that goes with it. */
    record SnapshotMessage(Snapshot snapshot, boolean paused, Speed speed) implements Message {}

    /** Who is in the world; sent on every change. */
    record Players(List<PlayerInfo> players) implements Message {

        public Players {
            players = List.copyOf(players);
        }
    }

    /** A command from the client. The server decides what the type and payload mean. */
    record CommandMessage(long sequence, int type, byte[] payload) implements Message {

        public CommandMessage {
            payload = payload.clone();
        }

        @Override
        public byte[] payload() {
            return payload.clone();
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof CommandMessage that
                    && sequence == that.sequence
                    && type == that.type
                    && Arrays.equals(payload, that.payload);
        }

        @Override
        public int hashCode() {
            return 31 * (31 * Long.hashCode(sequence) + type) + Arrays.hashCode(payload);
        }

        @Override
        public String toString() {
            return "CommandMessage[sequence=" + sequence + ", type=" + type + ", payload=" + payload.length + " bytes]";
        }
    }

    /** The server's answer to a command or a clock request. */
    record CommandResult(long sequence, boolean accepted, String reason) implements Message {}

    /** A request to the clock; the server accepts it only in solo mode. */
    record ClockMessage(long sequence, ClockAction action, Speed speed) implements Message {}

    /** A chat line. From a client the sender is ignored; the server fills it in. */
    record Chat(String sender, String text) implements Message {}

    record Ping(long token) implements Message {}

    record Pong(long token) implements Message {}
}
