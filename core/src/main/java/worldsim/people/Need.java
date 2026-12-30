package worldsim.people;

/** The ten needs of the ladder (spec 5.2). Each is scored in [0, 1] per human, recomputed daily. */
public enum Need {
    FOOD(Layer.SURVIVAL),
    SHELTER(Layer.SURVIVAL),
    HEALTH(Layer.SURVIVAL),
    ORDER(Layer.SAFETY),
    JOB_SECURITY(Layer.SAFETY),
    PEACE(Layer.SAFETY),
    FAMILY(Layer.BELONGING),
    COMMUNITY(Layer.BELONGING),
    RIGHTS(Layer.FREEDOM),
    FAIRNESS(Layer.FREEDOM);

    private final Layer layer;

    Need(Layer layer) {
        this.layer = layer;
    }

    public Layer layer() {
        return layer;
    }
}
