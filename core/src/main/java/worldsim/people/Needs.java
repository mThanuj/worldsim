package worldsim.people;

import java.util.Arrays;

/** One human's need scores. Every score starts at 1.0 and is clamped to [0, 1]. */
public final class Needs {

    private static final Need[] ALL = Need.values();
    private static final Layer[] LAYERS = Layer.values();
    private static final int[][] NEEDS_BY_LAYER = new int[LAYERS.length][];

    static {
        for (Layer layer : LAYERS) {
            NEEDS_BY_LAYER[layer.ordinal()] =
                    Arrays.stream(ALL).filter(n -> n.layer() == layer).mapToInt(Need::ordinal).toArray();
        }
    }

    private final double[] scores = new double[ALL.length];

    public Needs() {
        Arrays.fill(scores, 1.0);
    }

    public double get(Need need) {
        return scores[need.ordinal()];
    }

    public void set(Need need, double score) {
        scores[need.ordinal()] = Math.max(0.0, Math.min(1.0, score));
    }

    /** Layer score: the mean of the scores of the needs in that layer. */
    public double layer(Layer layer) {
        int[] members = NEEDS_BY_LAYER[layer.ordinal()];
        double sum = 0;
        for (int index : members) {
            sum += scores[index];
        }
        return sum / members.length;
    }

    /** The layer with the lowest score (the earlier layer wins ties). */
    public Layer weakestLayer() {
        Layer weakest = LAYERS[0];
        double lowest = layer(weakest);
        for (int i = 1; i < LAYERS.length; i++) {
            double score = layer(LAYERS[i]);
            if (score < lowest) {
                lowest = score;
                weakest = LAYERS[i];
            }
        }
        return weakest;
    }

    /** The grievance (spec 5.4): the lowest-scoring need within the lowest-scoring layer. */
    public Need topGrievance() {
        int[] members = NEEDS_BY_LAYER[weakestLayer().ordinal()];
        int worst = members[0];
        for (int index : members) {
            if (scores[index] < scores[worst]) {
                worst = index;
            }
        }
        return ALL[worst];
    }
}
