package worldsim.people;

/**
 * The happiness formulas of spec 5.3 and 5.4 as pure functions. Layer weights are indexed by
 * {@link Layer#ordinal()}: survival, safety, belonging, freedom.
 */
public final class HappinessModel {

    public static final double EXPECTATION_RATE = 0.01;
    public static final double EXPECTATION_GAIN = 0.5;
    public static final double APPROVAL_RATE = 0.05;
    /** Happiness at or above this counts as "content". */
    public static final double CONTENT_FROM = 0.6;
    /** Happiness below this counts as "miserable". */
    public static final double MISERABLE_BELOW = 0.3;

    private static final double BASE_SURVIVAL = 0.40;
    private static final double BASE_SAFETY = 0.25;
    private static final double BASE_BELONGING = 0.20;
    private static final double BASE_FREEDOM = 0.15;

    private HappinessModel() {}

    /**
     * Layer weights for one human: the base weights 0.40 / 0.25 / 0.20 / 0.15, with conformity
     * shifting weight toward safety (order) and greed toward freedom (fairness), renormalised to
     * sum to 1.
     */
    public static double[] weights(Traits traits) {
        double survival = BASE_SURVIVAL;
        double safety = BASE_SAFETY + 0.10 * (traits.conformity() - 0.5);
        double belonging = BASE_BELONGING;
        double freedom = BASE_FREEDOM + 0.08 * (traits.greed() - 0.5);
        double total = survival + safety + belonging + freedom;
        return new double[] {survival / total, safety / total, belonging / total, freedom / total};
    }

    /** Wellbeing W: higher layers count only as much as the layers beneath them are met. */
    public static double wellbeing(Needs needs, double[] weights) {
        double s = needs.layer(Layer.SURVIVAL);
        double sa = needs.layer(Layer.SAFETY);
        double b = needs.layer(Layer.BELONGING);
        double f = needs.layer(Layer.FREEDOM);
        double g1 = s;
        double g2 = Math.min(s, sa);
        double g3 = Math.min(g2, b);
        return weights[0] * s + weights[1] * sa * g1 + weights[2] * b * g2 + weights[3] * f * g3;
    }

    /** Expectation drifts toward wellbeing: E + 0.01 * (W - E). */
    public static double nextExpectation(double expectation, double wellbeing) {
        return expectation + EXPECTATION_RATE * (wellbeing - expectation);
    }

    /** Happiness H = clamp(W + 0.5 * (W - E), 0, 1). */
    public static double happiness(double wellbeing, double expectation) {
        double h = wellbeing + EXPECTATION_GAIN * (wellbeing - expectation);
        return Math.max(0.0, Math.min(1.0, h));
    }

    /** Weekly approval step: A + 0.05 * (H - A). */
    public static double nextApproval(double approval, double attributedHappiness) {
        return approval + APPROVAL_RATE * (attributedHappiness - approval);
    }
}
