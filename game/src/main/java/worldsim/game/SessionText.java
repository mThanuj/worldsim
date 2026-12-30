package worldsim.game;

import java.util.ArrayList;
import java.util.List;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Protocol;

/** The words about who is playing, for the top bar and the side panel. Pure, so it can be tested without a window. */
final class SessionText {

    private SessionText() {}

    /** "You lead Varnis", or "Watching" for a spectator. */
    static String you(int nation, List<NationInfo> nations) {
        if (nation == Protocol.SPECTATOR) {
            return "Watching";
        }
        return "You lead " + nationName(nation, nations);
    }

    /**
     * The text of the side panel: a notice if the connection ended, in a multiplayer world how to
     * join (when hosting) and the list of players. Empty when there is nothing to say (solo play).
     */
    static String sidePanel(
            boolean multiplayer, String hostLine, String disconnectReason, List<PlayerInfo> players, List<NationInfo> nations) {
        List<String> lines = new ArrayList<>();
        if (!disconnectReason.isEmpty()) {
            lines.add("Disconnected: " + disconnectReason);
        }
        if (multiplayer) {
            if (!hostLine.isEmpty()) {
                lines.add(hostLine);
            }
            lines.add("Players");
            for (PlayerInfo player : players) {
                String role = player.nation() == Protocol.SPECTATOR ? "watching" : nationName(player.nation(), nations);
                lines.add("  " + player.name() + " - " + role + (player.connected() ? "" : " (away)"));
            }
        }
        return String.join("\n", lines);
    }

    private static String nationName(int nation, List<NationInfo> nations) {
        for (NationInfo info : nations) {
            if (info.nation() == nation) {
                return info.name();
            }
        }
        return "nation " + nation;
    }
}
