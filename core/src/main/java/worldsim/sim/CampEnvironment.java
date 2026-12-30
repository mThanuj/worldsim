package worldsim.sim;

/**
 * The surroundings that decide a camp's need scores, each in [0, 1] except shelter capacity.
 * Later milestones derive these from buildings, laws and war; in the founding camp they are
 * fixed values.
 *
 * @param foodStorage     food units the camp can store; anything beyond is lost
 * @param shelterCapacity number of people the camp's shelter can hold
 * @param shelterQuality  comfort of that shelter
 * @param healerCoverage  share of people reached by healers
 * @param orderLevel      law and order
 * @param amenityCoverage share of people reached by taverns and similar amenities
 * @param rightsLevel     freedom granted by the rights law
 * @param fairnessLevel   fairness of taxes and inequality
 * @param peaceLevel      absence of war and occupation
 */
public record CampEnvironment(
        double foodStorage,
        double shelterCapacity,
        double shelterQuality,
        double healerCoverage,
        double orderLevel,
        double amenityCoverage,
        double rightsLevel,
        double fairnessLevel,
        double peaceLevel) {

    /**
     * A fresh founding camp: room to store 6,000 food units, tents for 80 people, no healer or
     * amenities, moderate rights, no tax, at peace.
     */
    public static CampEnvironment founding() {
        return new CampEnvironment(6000, 80, 0.6, 0.0, 0.7, 0.0, 0.7, 1.0, 1.0);
    }
}
