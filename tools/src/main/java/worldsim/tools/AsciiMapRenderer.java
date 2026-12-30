package worldsim.tools;

import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;
import worldsim.world.HexGrid;
import worldsim.world.ResourceDeposit;
import worldsim.world.ResourceType;
import worldsim.world.Settlement;
import worldsim.world.SettlementKind;
import worldsim.world.Terrain;
import worldsim.world.Tile;
import worldsim.world.World;

/**
 * Draws a world as text, one character per tile. Odd rows are indented by one space so the hex
 * stagger is visible. Terrain and resource maps mark settlement homes: 1-9 for founding nations
 * (in id order, '+' beyond the ninth) and 'v' for villages.
 */
public final class AsciiMapRenderer {

    public enum Mode {
        TERRAIN,
        PROVINCE,
        RESOURCE
    }

    private static final String PROVINCE_SYMBOLS =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final char VILLAGE_SYMBOL = 'v';
    private static final char MANY_NATIONS_SYMBOL = '+';
    private static final char NO_RESOURCE_SYMBOL = '.';

    private AsciiMapRenderer() {}

    public static String render(World world, Mode mode) {
        HexGrid grid = world.grid();
        char[] marks = new char[grid.size()];
        if (mode != Mode.PROVINCE) {
            for (Settlement settlement : world.settlements()) {
                marks[settlement.homeTile()] =
                        settlement.kind() == SettlementKind.FOUNDING ? nationSymbol(settlement.id()) : VILLAGE_SYMBOL;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int row = 0; row < grid.height(); row++) {
            if (row > 0) {
                out.append('\n');
            }
            if ((row & 1) == 1) {
                out.append(' ');
            }
            for (int col = 0; col < grid.width(); col++) {
                int index = grid.index(col, row);
                out.append(marks[index] != 0 ? marks[index] : symbol(world.tile(index), mode));
            }
        }
        return out.toString();
    }

    /** One line explaining the symbols used by {@link #render}. */
    public static String legend(Mode mode) {
        String marks = "  1-9 founding nation home  v village";
        return switch (mode) {
            case TERRAIN -> Arrays.stream(Terrain.values())
                            .map(t -> t.symbol() + " " + t.name().toLowerCase(Locale.ROOT))
                            .collect(Collectors.joining("  "))
                    + marks;
            case PROVINCE -> "0-9 A-Z a-z province id (repeats every 62)  ~ ocean";
            case RESOURCE -> Arrays.stream(ResourceType.values())
                            .map(r -> r.symbol() + " " + r.name().toLowerCase(Locale.ROOT))
                            .collect(Collectors.joining("  "))
                    + "  " + NO_RESOURCE_SYMBOL + " none  " + Terrain.OCEAN.symbol() + " ocean" + marks;
        };
    }

    private static char symbol(Tile tile, Mode mode) {
        return switch (mode) {
            case TERRAIN -> tile.terrain().symbol();
            case PROVINCE -> tile.provinceId() < 0
                    ? Terrain.OCEAN.symbol()
                    : PROVINCE_SYMBOLS.charAt(tile.provinceId() % PROVINCE_SYMBOLS.length());
            case RESOURCE -> {
                ResourceDeposit deposit = tile.deposit();
                if (deposit != null) {
                    yield deposit.type().symbol();
                }
                yield tile.terrain().isLand() ? NO_RESOURCE_SYMBOL : Terrain.OCEAN.symbol();
            }
        };
    }

    private static char nationSymbol(int id) {
        return id < 9 ? (char) ('1' + id) : MANY_NATIONS_SYMBOL;
    }
}
