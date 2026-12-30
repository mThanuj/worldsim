package worldsim.server;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Protocol;

class PlayerRegistryTest {

    private static PlayerRegistry registry() {
        return new PlayerRegistry(List.of(new NationInfo(0, "Varnis", ""), new NationInfo(1, "Eastmoor", ""), new NationInfo(2, "Garanfell", "")));
    }

    @Test
    void aFreeNationCanBeTakenAndThenShowsItsHolder() {
        PlayerRegistry registry = registry();
        assertThat(registry.connect("Ada")).isNull();
        PlayerRegistry.Choice choice = registry.choose("Ada", 1);
        assertThat(choice.ok()).isTrue();
        assertThat(choice.nation()).isEqualTo(1);
        assertThat(registry.nations()).containsExactly(
                new NationInfo(0, "Varnis", ""), new NationInfo(1, "Eastmoor", "Ada"), new NationInfo(2, "Garanfell", ""));
        assertThat(registry.nationOf("Ada")).isEqualTo(1);
    }

    @Test
    void aNationLedBySomeoneElseIsRefusedWithTheirName() {
        PlayerRegistry registry = registry();
        registry.connect("Ada");
        registry.connect("Bo");
        registry.choose("Ada", 1);
        PlayerRegistry.Choice choice = registry.choose("Bo", 1);
        assertThat(choice.ok()).isFalse();
        assertThat(choice.reason()).isEqualTo("Eastmoor is already led by Ada");
    }

    @Test
    void anUnknownNationIsRefused() {
        PlayerRegistry registry = registry();
        registry.connect("Ada");
        assertThat(registry.choose("Ada", 9).reason()).isEqualTo("there is no nation 9");
        assertThat(registry.choose("Ada", -5).ok()).isFalse();
    }

    @Test
    void spectatingTakesNoNation() {
        PlayerRegistry registry = registry();
        registry.connect("Ada");
        PlayerRegistry.Choice choice = registry.choose("Ada", Protocol.SPECTATOR);
        assertThat(choice.ok()).isTrue();
        assertThat(choice.nation()).isEqualTo(Protocol.SPECTATOR);
        assertThat(registry.nations()).allMatch(nation -> nation.holder().isEmpty());
    }

    @Test
    void aNameKeepsItsNationAcrossAReconnectAndGetsItBackWhateverItAsks() {
        PlayerRegistry registry = registry();
        registry.connect("Ada");
        registry.choose("Ada", 2);
        registry.disconnect("Ada");
        assertThat(registry.nations().get(2).holder()).as("the nation stays held").isEqualTo("Ada");
        assertThat(registry.connect("Ada")).isNull();
        assertThat(registry.choose("Ada", 0).nation()).isEqualTo(2);
        assertThat(registry.choose("Ada", Protocol.SPECTATOR).nation()).isEqualTo(2);
    }

    @Test
    void aConnectedNameCannotBeUsedTwiceButCanOnceItDisconnects() {
        PlayerRegistry registry = registry();
        assertThat(registry.connect("Ada")).isNull();
        assertThat(registry.connect("Ada")).isEqualTo("the name 'Ada' is already connected");
        registry.disconnect("Ada");
        assertThat(registry.connect("Ada")).isNull();
    }

    @Test
    void thePlayerListShowsLeadersInNationOrderThenConnectedSpectators() {
        PlayerRegistry registry = registry();
        registry.connect("Cy");
        registry.connect("Ada");
        registry.connect("Bo");
        registry.connect("Zed");
        registry.choose("Cy", 0);
        registry.choose("Ada", 2);
        registry.choose("Bo", Protocol.SPECTATOR);
        registry.choose("Zed", Protocol.SPECTATOR);
        registry.disconnect("Cy");
        registry.disconnect("Zed");
        assertThat(registry.players()).containsExactly(
                new PlayerInfo("Cy", 0, false), new PlayerInfo("Ada", 2, true), new PlayerInfo("Bo", Protocol.SPECTATOR, true));
    }

    @Test
    void namesAreCheckedForLengthSpacesAndControlCharacters() {
        assertThat(PlayerRegistry.problemWithName("Ada")).isNull();
        assertThat(PlayerRegistry.problemWithName("Ada Lovelace")).isNull();
        assertThat(PlayerRegistry.problemWithName("")).isNotNull();
        assertThat(PlayerRegistry.problemWithName("   ")).isNotNull();
        assertThat(PlayerRegistry.problemWithName(" Ada")).isNotNull();
        assertThat(PlayerRegistry.problemWithName("Ada ")).isNotNull();
        assertThat(PlayerRegistry.problemWithName("x".repeat(Protocol.MAX_NAME_CHARS))).isNull();
        assertThat(PlayerRegistry.problemWithName("x".repeat(Protocol.MAX_NAME_CHARS + 1))).contains("at most 24");
        assertThat(PlayerRegistry.problemWithName("Ada\nBo")).isNotNull();
    }
}
