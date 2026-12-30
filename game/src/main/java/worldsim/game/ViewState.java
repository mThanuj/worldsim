package worldsim.game;

import java.util.Properties;
import java.util.Optional;
import worldsim.sim.Speed;

/**
 * Everything needed to put the window back where it was: which world, how far the simulation had
 * got, and how the view looked. Saved by the viewer and read back with {@code --resume}.
 *
 * @param seed             world seed
 * @param day              simulated days so far
 * @param speed            the chosen speed
 * @param paused           whether the simulation was paused
 * @param mode             the map mode
 * @param cameraX          world x at the centre of the view
 * @param cameraY          world y at the centre of the view
 * @param zoom             pixels per world unit
 * @param selectedProvince the selected province, or -1
 */
public record ViewState(
        long seed,
        long day,
        Speed speed,
        boolean paused,
        MapMode mode,
        double cameraX,
        double cameraY,
        double zoom,
        int selectedProvince) {

    public Properties toProperties() {
        Properties properties = new Properties();
        properties.setProperty("seed", Long.toString(seed));
        properties.setProperty("day", Long.toString(day));
        properties.setProperty("speed", speed.name());
        properties.setProperty("paused", Boolean.toString(paused));
        properties.setProperty("mode", mode.name());
        properties.setProperty("camera.x", Double.toString(cameraX));
        properties.setProperty("camera.y", Double.toString(cameraY));
        properties.setProperty("camera.zoom", Double.toString(zoom));
        properties.setProperty("selected", Integer.toString(selectedProvince));
        return properties;
    }

    /** Reads a state back; empty if any value is missing, malformed or out of range. */
    public static Optional<ViewState> fromProperties(Properties properties) {
        try {
            long seed = Long.parseLong(required(properties, "seed"));
            long day = Long.parseLong(required(properties, "day"));
            Speed speed = Speed.valueOf(required(properties, "speed"));
            boolean paused = parseBoolean(required(properties, "paused"));
            MapMode mode = MapMode.valueOf(required(properties, "mode"));
            double x = Double.parseDouble(required(properties, "camera.x"));
            double y = Double.parseDouble(required(properties, "camera.y"));
            double zoom = Double.parseDouble(required(properties, "camera.zoom"));
            int selected = Integer.parseInt(required(properties, "selected"));
            boolean sane = day >= 0 && zoom > 0 && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(zoom) && selected >= -1;
            return sane ? Optional.of(new ViewState(seed, day, speed, paused, mode, x, y, zoom, selected)) : Optional.empty();
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static String required(Properties properties, String key) {
        String value = properties.getProperty(key);
        if (value == null) {
            throw new IllegalArgumentException("missing " + key);
        }
        return value.trim();
    }

    private static boolean parseBoolean(String text) {
        if (text.equals("true")) {
            return true;
        }
        if (text.equals("false")) {
            return false;
        }
        throw new IllegalArgumentException("not a boolean: " + text);
    }
}
