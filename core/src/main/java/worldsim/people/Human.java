package worldsim.people;

/** One simulated person. Created and removed only through {@link Population}. */
public final class Human {

    /** Value of {@link #daysSinceFamilyLoss()} meaning "no recent loss". */
    public static final int NO_RECENT_LOSS = 1_000_000;

    private static final double INITIAL_EXPECTATION = 0.75;
    private static final double INITIAL_APPROVAL = 0.70;

    private final int id;
    private final Sex sex;
    private final long birthDay;
    private final Traits traits;
    private final double[] weights;
    private final Needs needs = new Needs();

    private Household household;
    private Human spouse;
    private double health = 1.0;
    private double expectation = INITIAL_EXPECTATION;
    private double happiness = INITIAL_EXPECTATION;
    private double approval = INITIAL_APPROVAL;
    private int daysSinceFamilyLoss = NO_RECENT_LOSS;

    Human(int id, Sex sex, long birthDay, Traits traits, Household household) {
        this.id = id;
        this.sex = sex;
        this.birthDay = birthDay;
        this.traits = traits;
        this.weights = HappinessModel.weights(traits);
        this.household = household;
    }

    public int id() {
        return id;
    }

    public Sex sex() {
        return sex;
    }

    /** Day number of birth; negative for people born before the game started. */
    public long birthDay() {
        return birthDay;
    }

    public Traits traits() {
        return traits;
    }

    /** Layer weights for this human's traits. The array is shared: do not modify it. */
    public double[] weights() {
        return weights;
    }

    public Needs needs() {
        return needs;
    }

    public Household household() {
        return household;
    }

    /** The spouse, or null if single or widowed. */
    public Human spouse() {
        return spouse;
    }

    public double health() {
        return health;
    }

    public double expectation() {
        return expectation;
    }

    public double happiness() {
        return happiness;
    }

    public double approval() {
        return approval;
    }

    public int daysSinceFamilyLoss() {
        return daysSinceFamilyLoss;
    }

    public void setHealth(double value) {
        health = clamp(value);
    }

    public void setExpectation(double value) {
        expectation = clamp(value);
    }

    public void setHappiness(double value) {
        happiness = clamp(value);
    }

    public void setApproval(double value) {
        approval = clamp(value);
    }

    /** Records a death in the household today. */
    public void markFamilyLoss() {
        daysSinceFamilyLoss = 0;
    }

    /** Advances the "days since a family loss" counter by one day. */
    public void tickFamilyLoss() {
        if (daysSinceFamilyLoss < NO_RECENT_LOSS) {
            daysSinceFamilyLoss++;
        }
    }

    /** Makes the two humans spouses of each other. */
    public void marry(Human other) {
        this.spouse = other;
        other.spouse = this;
    }

    void setHousehold(Household household) {
        this.household = household;
    }

    void clearSpouse() {
        this.spouse = null;
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }
}
