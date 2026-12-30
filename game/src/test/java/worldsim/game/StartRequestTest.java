package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import worldsim.net.GameClient;
import worldsim.net.Protocol;
import worldsim.sim.Speed;

class StartRequestTest {

    @Test
    void aSoloRequestNeedsANameAndAWholeNumberSeed() {
        StartRequest.Outcome ok = StartRequest.solo("  Ada ", " 42 ");
        assertThat(ok.ok()).isTrue();
        assertThat(ok.request()).isEqualTo(new StartRequest(
                LaunchOptions.PlayMode.SOLO, 42, Protocol.DEFAULT_PORT, Speed.X1, "", "", "Ada", GameClient.FIRST_FREE));
        assertThat(StartRequest.solo("", "1").problem()).isEqualTo("Please type your name.");
        assertThat(StartRequest.solo("   ", "1").ok()).isFalse();
        assertThat(StartRequest.solo("x".repeat(25), "1").problem()).isEqualTo("The name can have at most 24 characters.");
        assertThat(StartRequest.solo("Ada", "abc").problem()).isEqualTo("The world seed must be a whole number.");
        assertThat(StartRequest.solo("Ada", "").ok()).isFalse();
        assertThat(StartRequest.solo("Ada", "-7").request().seed()).isEqualTo(-7);
    }

    @Test
    void aHostRequestCarriesTheSeedPortSpeedAndPassword() {
        StartRequest request = StartRequest.host("Ada", "5", "6000", Speed.X5, "pw").request();
        assertThat(request).isEqualTo(new StartRequest(
                LaunchOptions.PlayMode.HOST, 5, 6000, Speed.X5, "pw", "", "Ada", GameClient.FIRST_FREE));
        assertThat(StartRequest.host("Ada", "5", "", Speed.X2, "").request().port()).as("a blank port means the default").isEqualTo(Protocol.DEFAULT_PORT);
        assertThat(StartRequest.host("Ada", "5", "0", Speed.X1, "").request().port()).isZero();
    }

    @Test
    void badHostFormsAreExplained() {
        assertThat(StartRequest.host("Ada", "5", "70000", Speed.X1, "").problem()).isEqualTo("The port must be a number from 0 to 65535.");
        assertThat(StartRequest.host("Ada", "5", "port", Speed.X1, "").problem()).isEqualTo("The port must be a number from 0 to 65535.");
        assertThat(StartRequest.host("Ada", "x", "6000", Speed.X1, "").problem()).isEqualTo("The world seed must be a whole number.");
        assertThat(StartRequest.host("", "5", "6000", Speed.X1, "").problem()).isEqualTo("Please type your name.");
        assertThat(StartRequest.host("Ada", "5", "6000", Speed.X1, "p".repeat(65)).problem()).contains("at most 64");
    }

    @Test
    void aJoinRequestSplitsTheAddressAndKeepsTheNationChoice() {
        StartRequest request = StartRequest.join("Bo", " 192.168.1.5:5000 ", "pw", Protocol.SPECTATOR).request();
        assertThat(request.mode()).isEqualTo(LaunchOptions.PlayMode.JOIN);
        assertThat(request.joinHost()).isEqualTo("192.168.1.5");
        assertThat(request.port()).isEqualTo(5000);
        assertThat(request.password()).isEqualTo("pw");
        assertThat(request.nation()).isEqualTo(Protocol.SPECTATOR);
        assertThat(request.name()).isEqualTo("Bo");
        assertThat(StartRequest.join("Bo", "example.org", "", GameClient.FIRST_FREE).request().port()).isEqualTo(Protocol.DEFAULT_PORT);
    }

    @Test
    void badJoinFormsAreExplained() {
        assertThat(StartRequest.join("Bo", "", "", GameClient.FIRST_FREE).problem()).startsWith("Type the host's address");
        assertThat(StartRequest.join("Bo", ":5000", "", GameClient.FIRST_FREE).ok()).isFalse();
        assertThat(StartRequest.join("Bo", "host:99999", "", GameClient.FIRST_FREE).ok()).isFalse();
        assertThat(StartRequest.join("", "host", "", GameClient.FIRST_FREE).problem()).isEqualTo("Please type your name.");
    }

    @Test
    void theCommandLineBecomesTheSameKindOfRequest() {
        LaunchOptions options = LaunchOptions.parse(new String[] {"--join", "h:5000", "--name", "Cy", "--nation", "2", "--password", "p"});
        assertThat(StartRequest.from(options)).isEqualTo(new StartRequest(
                LaunchOptions.PlayMode.JOIN, 1, 5000, Speed.X1, "p", "h", "Cy", 2));
        assertThat(StartRequest.from(options).withSeed(9).seed()).isEqualTo(9);
    }
}
