package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Protocol;

class SessionTextTest {

    private static final List<NationInfo> NATIONS = List.of(new NationInfo(0, "Varnis", "Ada"), new NationInfo(1, "Eastmoor", "Bo"));

    @Test
    void thePlayerSeesWhichNationTheyLeadOrThatTheyAreWatching() {
        assertThat(SessionText.you(1, NATIONS)).isEqualTo("You lead Eastmoor");
        assertThat(SessionText.you(Protocol.SPECTATOR, NATIONS)).isEqualTo("Watching");
        assertThat(SessionText.you(7, NATIONS)).isEqualTo("You lead nation 7");
    }

    @Test
    void aSoloWorldHasNoSidePanel() {
        assertThat(SessionText.sidePanel(false, "", "", List.of(new PlayerInfo("You", 0, true)), NATIONS)).isEmpty();
    }

    @Test
    void aMultiplayerWorldListsEveryoneWithTheirNationAndWhoIsAway() {
        List<PlayerInfo> players = List.of(
                new PlayerInfo("Ada", 0, true), new PlayerInfo("Bo", 1, false), new PlayerInfo("Wanda", Protocol.SPECTATOR, true));
        assertThat(SessionText.sidePanel(true, "", "", players, NATIONS)).isEqualTo(String.join(
                "\n", "Players", "  Ada - Varnis", "  Bo - Eastmoor (away)", "  Wanda - watching"));
    }

    @Test
    void aHostSeesHowOthersCanJoinAndANoticeComesFirstWhenTheConnectionEnds() {
        String text = SessionText.sidePanel(
                true, "Hosting: others join at 192.168.1.5:47200", "the connection is closed", List.of(new PlayerInfo("Ada", 0, true)), NATIONS);
        assertThat(text).isEqualTo(String.join(
                "\n", "Disconnected: the connection is closed", "Hosting: others join at 192.168.1.5:47200", "Players", "  Ada - Varnis"));
    }
}
