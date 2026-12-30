package worldsim.net;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.gen.WorldGenConfig;

class CodecTest {

    private static final Snapshot SNAPSHOT = new Snapshot(
            412,
            List.of(
                    new CampSnapshot(0, "Varnis", 17, 61, 18, 0.71, 0.66, 1234.5, 0.98, 14, 9),
                    new CampSnapshot(1, "Eastmoor", 40, 48, 15, 0.64, 0.58, 20.25, 0.81, 6, 12)));

    static Stream<Message> samples() {
        return Stream.of(
                new Message.Hello(Protocol.VERSION, "Ada", "secret"),
                new Message.Hello(Protocol.VERSION, "Ada", ""),
                new Message.Welcome(
                        WorldGenConfig.defaults(42),
                        -7_654_321L,
                        Mode.MULTIPLAYER,
                        Speed.X2,
                        99,
                        List.of(new NationInfo(0, "Varnis", ""), new NationInfo(1, "Eastmoor", "Ada"))),
                new Message.Rejected("the server is full"),
                new Message.ChooseNation(3),
                new Message.ChooseNation(Protocol.SPECTATOR),
                new Message.Joined(5),
                new Message.SnapshotMessage(SNAPSHOT, false, Speed.MAX),
                new Message.SnapshotMessage(new Snapshot(0, List.of()), true, Speed.X1),
                new Message.Players(List.of(new PlayerInfo("Ada", 1, true), new PlayerInfo("Bo", Protocol.SPECTATOR, false))),
                new Message.CommandMessage(9, 3, new byte[] {1, 2, 3, -128, 127}),
                new Message.CommandMessage(10, 0, new byte[0]),
                new Message.CommandResult(9, true, ""),
                new Message.CommandResult(10, false, "unknown command type 77"),
                new Message.ClockMessage(4, ClockAction.SET_SPEED, Speed.X5),
                new Message.ClockMessage(5, ClockAction.PAUSE, Speed.X1),
                new Message.Chat("Ada", "hello \u00e9\u4e16\u754c"),
                new Message.Ping(123_456_789_012L),
                new Message.Pong(-1L));
    }

    @ParameterizedTest
    @MethodSource("samples")
    void everyMessageSurvivesARoundTrip(Message message) throws ProtocolException {
        assertThat(Codec.decode(Codec.encode(message))).isEqualTo(message);
    }

    @Test
    void theSamplesCoverEveryMessageType() {
        List<Class<?>> covered = samples().map(Object::getClass).distinct().toList();
        assertThat(Message.class.getPermittedSubclasses()).containsExactlyInAnyOrderElementsOf(covered);
    }

    @Test
    void emptyAndUnknownInputIsRejectedWithAReadableReason() {
        assertThatThrownBy(() -> Codec.decode(new byte[0])).isInstanceOf(ProtocolException.class).hasMessage("truncated message");
        assertThatThrownBy(() -> Codec.decode(new byte[] {99})).isInstanceOf(ProtocolException.class).hasMessage("unknown message type 99");
        assertThatThrownBy(() -> Codec.decode(new byte[] {0})).isInstanceOf(ProtocolException.class).hasMessage("unknown message type 0");
    }

    @Test
    void everyTruncatedPrefixOfAMessageIsRejected() {
        samples().forEach(message -> {
            byte[] bytes = Codec.encode(message);
            for (int length = 0; length < bytes.length; length++) {
                byte[] prefix = Arrays.copyOf(bytes, length);
                assertThatThrownBy(() -> Codec.decode(prefix)).as("%s cut to %d bytes", message, length).isInstanceOf(ProtocolException.class);
            }
        });
    }

    @Test
    void extraBytesAfterAMessageAreRejected() {
        byte[] bytes = Codec.encode(new Message.Ping(1));
        byte[] longer = Arrays.copyOf(bytes, bytes.length + 1);
        assertThatThrownBy(() -> Codec.decode(longer)).isInstanceOf(ProtocolException.class).hasMessage("unexpected extra bytes after the message");
    }

    @Test
    void overLongFieldsAreRefusedWhenEncoding() {
        assertThatThrownBy(() -> Codec.encode(new Message.Hello(1, "x".repeat(Protocol.MAX_NAME_CHARS + 1), "")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Codec.encode(new Message.Chat("Ada", "x".repeat(Protocol.MAX_TEXT_CHARS + 1))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Codec.encode(new Message.CommandMessage(1, 1, new byte[Protocol.MAX_PAYLOAD_BYTES + 1])))
                .isInstanceOf(IllegalArgumentException.class);
        List<PlayerInfo> many = java.util.stream.IntStream.range(0, Protocol.MAX_LIST_ENTRIES + 1)
                .mapToObj(i -> new PlayerInfo("p" + i, 0, true))
                .toList();
        assertThatThrownBy(() -> Codec.encode(new Message.Players(many))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void overLongFieldsAreRejectedWhenDecoding() throws IOException {
        byte[] longName = bytes(out -> {
            out.writeByte(1);
            out.writeInt(Protocol.VERSION);
            out.writeUTF("x".repeat(Protocol.MAX_NAME_CHARS + 1));
            out.writeUTF("");
        });
        assertThatThrownBy(() -> Codec.decode(longName)).isInstanceOf(ProtocolException.class).hasMessageContaining("over the limit");

        byte[] hugeList = bytes(out -> {
            out.writeByte(7);
            out.writeInt(Integer.MAX_VALUE);
        });
        assertThatThrownBy(() -> Codec.decode(hugeList)).isInstanceOf(ProtocolException.class).hasMessageContaining("out of range");

        byte[] negativeList = bytes(out -> {
            out.writeByte(7);
            out.writeInt(-1);
        });
        assertThatThrownBy(() -> Codec.decode(negativeList)).isInstanceOf(ProtocolException.class);

        byte[] hugePayload = bytes(out -> {
            out.writeByte(8);
            out.writeLong(1);
            out.writeInt(1);
            out.writeInt(Integer.MAX_VALUE);
        });
        assertThatThrownBy(() -> Codec.decode(hugePayload)).isInstanceOf(ProtocolException.class).hasMessageContaining("out of range");
    }

    @Test
    void unknownEnumValuesAndInvalidWorldConfigsAreRejected() throws IOException {
        byte[] badSpeed = bytes(out -> {
            out.writeByte(10);
            out.writeLong(1);
            out.writeByte(0);
            out.writeByte(9);
        });
        assertThatThrownBy(() -> Codec.decode(badSpeed)).isInstanceOf(ProtocolException.class).hasMessage("unknown speed 9");

        byte[] badConfig = bytes(out -> {
            out.writeByte(2);
            out.writeLong(1);
            out.writeInt(200);
            out.writeInt(120);
            out.writeDouble(0.99);
            out.writeInt(120);
            out.writeInt(8);
            out.writeInt(30);
        });
        assertThatThrownBy(() -> Codec.decode(badConfig)).isInstanceOf(ProtocolException.class).hasMessageContaining("invalid world config");
    }

    @Test
    void randomAndDamagedInputNeverThrowAnythingButProtocolException() {
        Random random = new Random(20261230);
        for (int i = 0; i < 3000; i++) {
            byte[] noise = new byte[random.nextInt(80)];
            random.nextBytes(noise);
            decodeOrReject(noise);
        }
        List<byte[]> valid = samples().map(Codec::encode).toList();
        for (int i = 0; i < 6000; i++) {
            byte[] damaged = valid.get(random.nextInt(valid.size())).clone();
            if (damaged.length > 0) {
                damaged[random.nextInt(damaged.length)] = (byte) random.nextInt(256);
            }
            decodeOrReject(damaged);
        }
    }

    private static void decodeOrReject(byte[] input) {
        try {
            Codec.decode(input);
        } catch (ProtocolException expected) {
            // fine: a clean rejection
        }
    }

    @Test
    void aCommandMessageDoesNotShareItsPayloadArray() {
        byte[] payload = {1, 2, 3};
        Message.CommandMessage message = new Message.CommandMessage(1, 1, payload);
        payload[0] = 99;
        assertThat(message.payload()).containsExactly(1, 2, 3);
        message.payload()[1] = 99;
        assertThat(message.payload()).containsExactly(1, 2, 3);
        assertThat(message).isEqualTo(new Message.CommandMessage(1, 1, new byte[] {1, 2, 3}));
        assertThat(message.hashCode()).isEqualTo(new Message.CommandMessage(1, 1, new byte[] {1, 2, 3}).hashCode());
    }

    @FunctionalInterface
    private interface Writer {
        void write(DataOutputStream out) throws IOException;
    }

    private static byte[] bytes(Writer writer) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            writer.write(out);
        }
        return bytes.toByteArray();
    }
}
