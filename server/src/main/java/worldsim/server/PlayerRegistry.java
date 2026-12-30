package worldsim.server;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import worldsim.net.Message.NationInfo;
import worldsim.net.Message.PlayerInfo;
import worldsim.net.Protocol;

/**
 * Who leads which nation. A name that takes a nation keeps it until the server stops, so it gets
 * the same nation back when it reconnects. Spectators are remembered only while connected.
 */
final class PlayerRegistry {

    /** The outcome of choosing a nation. */
    record Choice(boolean ok, int nation, String reason) {

        static Choice joined(int nation) {
            return new Choice(true, nation, "");
        }

        static Choice refused(String reason) {
            return new Choice(false, Protocol.SPECTATOR, reason);
        }
    }

    private final Map<Integer, String> nationNames = new HashMap<>();
    private final List<Integer> nationIds = new ArrayList<>();
    private final Map<Integer, String> holders = new HashMap<>();
    private final Set<String> connected = new HashSet<>();

    /** Creates a registry for the given nations (id and display name), all free. */
    PlayerRegistry(List<NationInfo> nations) {
        for (NationInfo nation : nations) {
            nationIds.add(nation.nation());
            nationNames.put(nation.nation(), nation.name());
        }
    }

    /** Why a name cannot be used, or null if it can. */
    static String problemWithName(String name) {
        if (name.isBlank() || !name.equals(name.strip())) {
            return "please give a name without spaces at the start or end";
        }
        if (name.length() > Protocol.MAX_NAME_CHARS) {
            return "the name can have at most " + Protocol.MAX_NAME_CHARS + " characters";
        }
        for (int i = 0; i < name.length(); i++) {
            if (Character.isISOControl(name.charAt(i))) {
                return "the name has a character that cannot be shown";
            }
        }
        return null;
    }

    /** Marks a name as connected. Returns why not (it is already connected), or null on success. */
    synchronized String connect(String name) {
        if (!connected.add(name)) {
            return "the name '" + name + "' is already connected";
        }
        return null;
    }

    synchronized void disconnect(String name) {
        connected.remove(name);
    }

    /** The nation a name leads, or {@link Protocol#SPECTATOR}. */
    synchronized int nationOf(String name) {
        for (Map.Entry<Integer, String> entry : holders.entrySet()) {
            if (entry.getValue().equals(name)) {
                return entry.getKey();
            }
        }
        return Protocol.SPECTATOR;
    }

    /**
     * Applies a player's choice. A name that already leads a nation gets that nation back whatever
     * it asks for; otherwise it takes the nation if it is free, or spectates.
     */
    synchronized Choice choose(String name, int requested) {
        int held = nationOf(name);
        if (held != Protocol.SPECTATOR) {
            return Choice.joined(held);
        }
        if (requested == Protocol.SPECTATOR) {
            return Choice.joined(Protocol.SPECTATOR);
        }
        if (!nationNames.containsKey(requested)) {
            return Choice.refused("there is no nation " + requested);
        }
        String holder = holders.get(requested);
        if (holder != null) {
            return Choice.refused(nationNames.get(requested) + " is already led by " + holder);
        }
        holders.put(requested, name);
        return Choice.joined(requested);
    }

    /** All nations with their holders (empty text if free), in nation order. */
    synchronized List<NationInfo> nations() {
        List<NationInfo> list = new ArrayList<>();
        for (int id : nationIds) {
            list.add(new NationInfo(id, nationNames.get(id), holders.getOrDefault(id, "")));
        }
        return list;
    }

    /** Nation leaders (connected or not) in nation order, then connected spectators by name. */
    synchronized List<PlayerInfo> players() {
        List<PlayerInfo> list = new ArrayList<>();
        for (int id : nationIds) {
            String holder = holders.get(id);
            if (holder != null) {
                list.add(new PlayerInfo(holder, id, connected.contains(holder)));
            }
        }
        for (String name : new TreeSet<>(connected)) {
            if (!holders.containsValue(name)) {
                list.add(new PlayerInfo(name, Protocol.SPECTATOR, true));
            }
        }
        return list;
    }
}
