package worldsim.sim;

import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

/** Worlds for simulation tests. */
final class TestWorlds {

    private TestWorlds() {}

    /** A small world; scenario tests put hand-made camps into it. */
    static World small() {
        return WorldGenerator.generate(new WorldGenConfig(3, 60, 40, 0.40, 10, 2, 0));
    }

    static World standard(long seed) {
        return WorldGenerator.generate(WorldGenConfig.defaults(seed));
    }
}
