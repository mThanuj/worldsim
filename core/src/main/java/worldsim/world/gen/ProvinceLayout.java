package worldsim.world.gen;

import java.util.List;
import worldsim.world.Province;

/** Result of province generation: the owning province of every tile (-1 for ocean) and the provinces. */
public record ProvinceLayout(int[] provinceOfTile, List<Province> provinces) {}
