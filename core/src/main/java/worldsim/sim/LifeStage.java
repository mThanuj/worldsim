package worldsim.sim;

/** Age-dependent rules: how much people eat, how much they can work, and how frail they are. */
public final class LifeStage {

    public static final int ADULT_AGE = 16;

    private LifeStage() {}

    public static boolean isAdult(int age) {
        return age >= ADULT_AGE;
    }

    /** Food units a person of this age eats per day (the "normal" ration). */
    public static double foodNeed(int age) {
        if (age < 5) {
            return 0.5;
        }
        return age < 12 ? 0.75 : 1.0;
    }

    /** Share of a full worker's effort this age can give: children and the old work less. */
    public static double workCapacity(int age) {
        if (age < 12) {
            return 0.0;
        }
        if (age < ADULT_AGE) {
            return 0.5;
        }
        return age < 60 ? 1.0 : 0.5;
    }

    /** The best health this age can reach: 1.0 until 50, then falling by 0.012 a year to 0.3. */
    public static double healthCap(int age) {
        return Math.max(0.3, 1.0 - 0.012 * Math.max(0, age - 50));
    }
}
