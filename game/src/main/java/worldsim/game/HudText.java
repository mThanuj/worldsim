package worldsim.game;

import java.util.Locale;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

/** The words shown in the top bar. Pure, so it can be tested without a window. */
public final class HudText {

    private HudText() {}

    public static String date(Snapshot snapshot) {
        String date = snapshot.date();
        return Character.toUpperCase(date.charAt(0)) + date.substring(1);
    }

    public static String population(Snapshot snapshot) {
        return String.format(Locale.ROOT, "Population %,d", snapshot.totalPopulation());
    }

    public static String speed(Speed speed) {
        return speed.isMax() ? "Max" : speed.daysPerSecond() + "x";
    }

    public static String status(boolean paused, Speed speed) {
        return paused ? "Paused" : "Running " + speed(speed);
    }
}
