package worldsim.net;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

/**
 * Turns {@link Message}s into bytes and back. A message is one type byte followed by its fields,
 * written with {@link DataOutputStream} (big-endian numbers, modified UTF-8 strings). Decoding never
 * throws anything but {@link ProtocolException}, whatever the input: lengths, counts and enum
 * values are checked before they are used.
 */
public final class Codec {

    private static final int HELLO = 1;
    private static final int WELCOME = 2;
    private static final int REJECTED = 3;
    private static final int CHOOSE_NATION = 4;
    private static final int JOINED = 5;
    private static final int SNAPSHOT = 6;
    private static final int PLAYERS = 7;
    private static final int COMMAND = 8;
    private static final int COMMAND_RESULT = 9;
    private static final int CLOCK = 10;
    private static final int CHAT = 11;
    private static final int PING = 12;
    private static final int PONG = 13;

    private Codec() {}

    /** The bytes of a message. Throws {@link IllegalArgumentException} if a field is over its limit. */
    public static byte[] encode(Message message) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            write(out, message);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    /** The message in the bytes. Throws {@link ProtocolException} if they are not exactly one valid message. */
    public static Message decode(byte[] bytes) throws ProtocolException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            Message message = read(in);
            if (in.available() > 0) {
                throw new ProtocolException("unexpected extra bytes after the message");
            }
            return message;
        } catch (EOFException e) {
            throw new ProtocolException("truncated message");
        } catch (IOException e) {
            if (e instanceof ProtocolException protocol) {
                throw protocol;
            }
            throw new ProtocolException("unreadable message: " + e.getMessage());
        } catch (RuntimeException e) {
            throw new ProtocolException("invalid message: " + e.getMessage());
        }
    }

    // ---- writing

    private static void write(DataOutputStream out, Message message) throws IOException {
        switch (message) {
            case Message.Hello m -> {
                out.writeByte(HELLO);
                out.writeInt(m.protocolVersion());
                writeText(out, m.playerName(), Protocol.MAX_NAME_CHARS);
                writeText(out, m.password(), Protocol.MAX_PASSWORD_CHARS);
            }
            case Message.Welcome m -> {
                out.writeByte(WELCOME);
                writeConfig(out, m.config());
                out.writeLong(m.worldFingerprint());
                out.writeByte(m.mode().ordinal());
                out.writeByte(m.fixedSpeed().ordinal());
                out.writeLong(m.day());
                writeCount(out, m.nations().size());
                for (NationInfo nation : m.nations()) {
                    out.writeInt(nation.nation());
                    writeText(out, nation.name(), Protocol.MAX_NAME_CHARS);
                    writeText(out, nation.holder(), Protocol.MAX_NAME_CHARS);
                }
            }
            case Message.Rejected m -> {
                out.writeByte(REJECTED);
                writeText(out, m.reason(), Protocol.MAX_TEXT_CHARS);
            }
            case Message.ChooseNation m -> {
                out.writeByte(CHOOSE_NATION);
                out.writeInt(m.nation());
            }
            case Message.Joined m -> {
                out.writeByte(JOINED);
                out.writeInt(m.nation());
            }
            case Message.SnapshotMessage m -> {
                out.writeByte(SNAPSHOT);
                writeSnapshot(out, m.snapshot());
                out.writeBoolean(m.paused());
                out.writeByte(m.speed().ordinal());
            }
            case Message.Players m -> {
                out.writeByte(PLAYERS);
                writeCount(out, m.players().size());
                for (PlayerInfo player : m.players()) {
                    writeText(out, player.name(), Protocol.MAX_NAME_CHARS);
                    out.writeInt(player.nation());
                    out.writeBoolean(player.connected());
                }
            }
            case Message.CommandMessage m -> {
                out.writeByte(COMMAND);
                out.writeLong(m.sequence());
                out.writeInt(m.type());
                byte[] payload = m.payload();
                if (payload.length > Protocol.MAX_PAYLOAD_BYTES) {
                    throw new IllegalArgumentException("command payload of " + payload.length + " bytes is over the limit");
                }
                out.writeInt(payload.length);
                out.write(payload);
            }
            case Message.CommandResult m -> {
                out.writeByte(COMMAND_RESULT);
                out.writeLong(m.sequence());
                out.writeBoolean(m.accepted());
                writeText(out, m.reason(), Protocol.MAX_TEXT_CHARS);
            }
            case Message.ClockMessage m -> {
                out.writeByte(CLOCK);
                out.writeLong(m.sequence());
                out.writeByte(m.action().ordinal());
                out.writeByte(m.speed().ordinal());
            }
            case Message.Chat m -> {
                out.writeByte(CHAT);
                writeText(out, m.sender(), Protocol.MAX_NAME_CHARS);
                writeText(out, m.text(), Protocol.MAX_TEXT_CHARS);
            }
            case Message.Ping m -> {
                out.writeByte(PING);
                out.writeLong(m.token());
            }
            case Message.Pong m -> {
                out.writeByte(PONG);
                out.writeLong(m.token());
            }
        }
    }

    private static void writeText(DataOutputStream out, String text, int maxChars) throws IOException {
        if (text.length() > maxChars) {
            throw new IllegalArgumentException("text of " + text.length() + " characters is over the limit of " + maxChars);
        }
        out.writeUTF(text);
    }

    private static void writeCount(DataOutputStream out, int count) throws IOException {
        if (count > Protocol.MAX_LIST_ENTRIES) {
            throw new IllegalArgumentException("list of " + count + " entries is over the limit of " + Protocol.MAX_LIST_ENTRIES);
        }
        out.writeInt(count);
    }

    private static void writeConfig(DataOutputStream out, WorldGenConfig config) throws IOException {
        out.writeLong(config.seed());
        out.writeInt(config.width());
        out.writeInt(config.height());
        out.writeDouble(config.landRatio());
        out.writeInt(config.provinceCount());
        out.writeInt(config.foundingNations());
        out.writeInt(config.villageCount());
    }

    private static void writeSnapshot(DataOutputStream out, Snapshot snapshot) throws IOException {
        out.writeLong(snapshot.day());
        writeCount(out, snapshot.camps().size());
        for (CampSnapshot camp : snapshot.camps()) {
            out.writeInt(camp.settlementId());
            writeText(out, camp.name(), Protocol.MAX_NAME_CHARS);
            out.writeInt(camp.provinceId());
            out.writeInt(camp.population());
            out.writeInt(camp.households());
            out.writeDouble(camp.happiness());
            out.writeDouble(camp.approval());
            out.writeDouble(camp.foodStored());
            out.writeDouble(camp.foodSatisfaction());
            out.writeLong(camp.births());
            out.writeLong(camp.deaths());
        }
    }

    // ---- reading

    private static Message read(DataInputStream in) throws IOException {
        int type = in.readUnsignedByte();
        return switch (type) {
            case HELLO -> new Message.Hello(in.readInt(), readText(in, Protocol.MAX_NAME_CHARS), readText(in, Protocol.MAX_PASSWORD_CHARS));
            case WELCOME -> {
                WorldGenConfig config = readConfig(in);
                long fingerprint = in.readLong();
                Mode mode = readEnum(in, Mode.values(), "mode");
                Speed speed = readEnum(in, Speed.values(), "speed");
                long day = in.readLong();
                int count = readCount(in);
                List<NationInfo> nations = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    nations.add(new NationInfo(in.readInt(), readText(in, Protocol.MAX_NAME_CHARS), readText(in, Protocol.MAX_NAME_CHARS)));
                }
                yield new Message.Welcome(config, fingerprint, mode, speed, day, nations);
            }
            case REJECTED -> new Message.Rejected(readText(in, Protocol.MAX_TEXT_CHARS));
            case CHOOSE_NATION -> new Message.ChooseNation(in.readInt());
            case JOINED -> new Message.Joined(in.readInt());
            case SNAPSHOT -> new Message.SnapshotMessage(readSnapshot(in), in.readBoolean(), readEnum(in, Speed.values(), "speed"));
            case PLAYERS -> {
                int count = readCount(in);
                List<PlayerInfo> players = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    players.add(new PlayerInfo(readText(in, Protocol.MAX_NAME_CHARS), in.readInt(), in.readBoolean()));
                }
                yield new Message.Players(players);
            }
            case COMMAND -> {
                long sequence = in.readLong();
                int commandType = in.readInt();
                int length = in.readInt();
                if (length < 0 || length > Protocol.MAX_PAYLOAD_BYTES) {
                    throw new ProtocolException("command payload length " + length + " is out of range");
                }
                byte[] payload = new byte[length];
                in.readFully(payload);
                yield new Message.CommandMessage(sequence, commandType, payload);
            }
            case COMMAND_RESULT -> new Message.CommandResult(in.readLong(), in.readBoolean(), readText(in, Protocol.MAX_TEXT_CHARS));
            case CLOCK -> new Message.ClockMessage(
                    in.readLong(), readEnum(in, ClockAction.values(), "clock action"), readEnum(in, Speed.values(), "speed"));
            case CHAT -> new Message.Chat(readText(in, Protocol.MAX_NAME_CHARS), readText(in, Protocol.MAX_TEXT_CHARS));
            case PING -> new Message.Ping(in.readLong());
            case PONG -> new Message.Pong(in.readLong());
            default -> throw new ProtocolException("unknown message type " + type);
        };
    }

    private static String readText(DataInputStream in, int maxChars) throws IOException {
        String text = in.readUTF();
        if (text.length() > maxChars) {
            throw new ProtocolException("text of " + text.length() + " characters is over the limit of " + maxChars);
        }
        return text;
    }

    private static int readCount(DataInputStream in) throws IOException {
        int count = in.readInt();
        if (count < 0 || count > Protocol.MAX_LIST_ENTRIES) {
            throw new ProtocolException("list of " + count + " entries is out of range");
        }
        return count;
    }

    private static <E extends Enum<E>> E readEnum(DataInputStream in, E[] values, String what) throws IOException {
        int ordinal = in.readUnsignedByte();
        if (ordinal >= values.length) {
            throw new ProtocolException("unknown " + what + " " + ordinal);
        }
        return values[ordinal];
    }

    private static WorldGenConfig readConfig(DataInputStream in) throws IOException {
        try {
            return new WorldGenConfig(
                    in.readLong(), in.readInt(), in.readInt(), in.readDouble(), in.readInt(), in.readInt(), in.readInt());
        } catch (IllegalArgumentException e) {
            throw new ProtocolException("invalid world config: " + e.getMessage());
        }
    }

    private static Snapshot readSnapshot(DataInputStream in) throws IOException {
        long day = in.readLong();
        int count = readCount(in);
        List<CampSnapshot> camps = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            camps.add(new CampSnapshot(
                    in.readInt(),
                    readText(in, Protocol.MAX_NAME_CHARS),
                    in.readInt(),
                    in.readInt(),
                    in.readInt(),
                    in.readDouble(),
                    in.readDouble(),
                    in.readDouble(),
                    in.readDouble(),
                    in.readLong(),
                    in.readLong()));
        }
        return new Snapshot(day, camps);
    }
}
