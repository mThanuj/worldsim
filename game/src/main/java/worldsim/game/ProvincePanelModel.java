package worldsim.game;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.world.Province;
import worldsim.world.ProvinceStats;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.World;

/** The text of the province panel: what the player sees about a selected province. Pure. */
public final class ProvincePanelModel {

    /** A panel: a title and one line per fact; an empty string is a gap. */
    public record Panel(String title, List<String> lines) {

        public Panel {
            lines = List.copyOf(lines);
        }

        public String body() {
            return String.join("\n", lines);
        }
    }

    private ProvincePanelModel() {}

    public static Panel of(World world, Snapshot snapshot, int provinceId) {
        Province province = world.province(provinceId);
        ProvinceStats stats = province.stats();
        List<String> lines = new ArrayList<>();
        lines.add("Land tiles: " + stats.landTiles());
        lines.add(String.format(Locale.ROOT, "Soil fertility: %.2f", stats.fertility()));
        lines.add(String.format(Locale.ROOT, "Defence bonus: %.2f   Movement cost: %.2f", stats.defenseBonus(), stats.movementCost()));
        for (ResourceType type : ResourceType.values()) {
            lines.add(String.format(Locale.ROOT, "%s: %d tiles", resourceName(type), stats.tiles(type)));
        }
        world.settlementIn(provinceId).ifPresent(settlement -> {
            lines.add("");
            lines.add(settlementLine(settlement));
        });
        snapshot.campInProvince(provinceId).ifPresent(camp -> {
            lines.addAll(campLines(camp));
        });
        return new Panel(province.name(), lines);
    }

    static String resourceName(ResourceType type) {
        return switch (type) {
            case TIMBER -> "Timber";
            case STONE -> "Stone";
            case CLAY -> "Clay";
            case ORE -> "Ore";
            case FERTILE_SOIL -> "Farmland";
            case FISH -> "Fishing";
        };
    }

    private static String settlementLine(Settlement settlement) {
        String kind = settlement.kind() == SettlementKind.FOUNDING ? "founding camp" : "village";
        return settlement.name() + " (" + kind + ")";
    }

    private static List<String> campLines(CampSnapshot camp) {
        List<String> lines = new ArrayList<>();
        lines.add(String.format(Locale.ROOT, "People: %,d in %d households", camp.population(), camp.households()));
        lines.add(String.format(Locale.ROOT, "Happiness: %.0f%%   Approval: %.0f%%", camp.happiness() * 100, camp.approval() * 100));
        lines.add(String.format(Locale.ROOT, "Food stored: %,.0f   Fed: %.0f%%", camp.foodStored(), camp.foodSatisfaction() * 100));
        lines.add(String.format(Locale.ROOT, "Births: %,d   Deaths: %,d", camp.births(), camp.deaths()));
        return lines;
    }
}
