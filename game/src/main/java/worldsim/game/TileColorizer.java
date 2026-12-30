package worldsim.game;

import java.util.Optional;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.world.ResourceDeposit;
import worldsim.world.Terrain;
import worldsim.world.Tile;
import worldsim.world.World;

/** Works out the colour of every tile for a map mode. Pure: no drawing, no OpenGL. */
public final class TileColorizer {

    /** Mean happiness at or below this is drawn fully "low"; at or above {@link #HAPPY_AT} fully "high". */
    static final double UNHAPPY_AT = 0.30;
    static final double HAPPY_AT = 0.80;
    private static final double GOLDEN_ANGLE_DEGREES = 137.508;

    private TileColorizer() {}

    /** One 0xRRGGBB colour per tile, indexed like the world's grid. */
    public static int[] colors(World world, MapMode mode, Snapshot snapshot, Style style) {
        int[] colors = new int[world.tileCount()];
        for (int i = 0; i < colors.length; i++) {
            colors[i] = color(world.tile(i), mode, snapshot, style);
        }
        return colors;
    }

    private static int color(Tile tile, MapMode mode, Snapshot snapshot, Style style) {
        return switch (mode) {
            case TERRAIN -> style.terrainColor(tile.terrain());
            case PROVINCE -> tile.provinceId() < 0 ? style.color("map.water") : provinceColor(tile.provinceId());
            case RESOURCE -> resourceColor(tile, style);
            case HAPPINESS -> happinessColor(tile, snapshot, style);
        };
    }

    private static int resourceColor(Tile tile, Style style) {
        ResourceDeposit deposit = tile.deposit();
        if (deposit != null) {
            return style.resourceColor(deposit.type());
        }
        return tile.terrain().isLand() ? style.color("map.landNoResource") : style.color("map.water");
    }

    private static int happinessColor(Tile tile, Snapshot snapshot, Style style) {
        if (tile.terrain() == Terrain.OCEAN) {
            return style.color("map.water");
        }
        Optional<CampSnapshot> camp = tile.provinceId() < 0 ? Optional.empty() : snapshot.campInProvince(tile.provinceId());
        if (camp.isEmpty()) {
            return style.color("map.neutral");
        }
        double t = (camp.get().happiness() - UNHAPPY_AT) / (HAPPY_AT - UNHAPPY_AT);
        return blend(style.color("map.happinessLow"), style.color("map.happinessHigh"), Math.max(0.0, Math.min(1.0, t)));
    }

    /** A distinct, fairly light colour per province id, spread around the hue circle by the golden angle. */
    static int provinceColor(int provinceId) {
        double hue = (provinceId * GOLDEN_ANGLE_DEGREES) % 360.0;
        double value = 0.78 + 0.14 * ((provinceId * 7) % 5) / 4.0;
        return hsv(hue, 0.50, value);
    }

    /** Linear blend of two 0xRRGGBB colours; t = 0 gives {@code a}, t = 1 gives {@code b}. */
    static int blend(int a, int b, double t) {
        int red = (int) Math.round(((a >> 16) & 0xff) * (1 - t) + ((b >> 16) & 0xff) * t);
        int green = (int) Math.round(((a >> 8) & 0xff) * (1 - t) + ((b >> 8) & 0xff) * t);
        int blue = (int) Math.round((a & 0xff) * (1 - t) + (b & 0xff) * t);
        return (red << 16) | (green << 8) | blue;
    }

    static int hsv(double hueDegrees, double saturation, double value) {
        double c = value * saturation;
        double x = c * (1 - Math.abs((hueDegrees / 60.0) % 2 - 1));
        double m = value - c;
        double r;
        double g;
        double b;
        int sector = (int) (hueDegrees / 60.0) % 6;
        switch (sector) {
            case 0 -> {
                r = c;
                g = x;
                b = 0;
            }
            case 1 -> {
                r = x;
                g = c;
                b = 0;
            }
            case 2 -> {
                r = 0;
                g = c;
                b = x;
            }
            case 3 -> {
                r = 0;
                g = x;
                b = c;
            }
            case 4 -> {
                r = x;
                g = 0;
                b = c;
            }
            default -> {
                r = c;
                g = 0;
                b = x;
            }
        }
        return ((int) Math.round((r + m) * 255) << 16) | ((int) Math.round((g + m) * 255) << 8) | (int) Math.round((b + m) * 255);
    }
}
