package worldsim.tools;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import worldsim.world.ResourceType;
import worldsim.world.SettlementKind;
import worldsim.world.Terrain;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class AsciiMapRendererTest {

    private static final World WORLD = WorldGenerator.generate(new WorldGenConfig(7, 60, 40, 0.40, 10, 2, 3));

    private static long count(String text, char symbol) {
        return text.chars().filter(c -> c == symbol).count();
    }

    private static long tilesWhere(IntPredicate condition) {
        return IntStream.range(0, WORLD.tileCount()).filter(condition).count();
    }

    @Test
    void mapHasOneLinePerRowAndOddRowsAreIndented() {
        for (AsciiMapRenderer.Mode mode : AsciiMapRenderer.Mode.values()) {
            String[] lines = AsciiMapRenderer.render(WORLD, mode).split("\n", -1);
            assertThat(lines).hasSize(40);
            for (int row = 0; row < lines.length; row++) {
                assertThat(lines[row]).hasSize(row % 2 == 0 ? 60 : 61);
            }
        }
    }

    @Test
    void terrainMapShowsTerrainSymbolsAndSettlementMarks() {
        String map = AsciiMapRenderer.render(WORLD, AsciiMapRenderer.Mode.TERRAIN);
        long founders = WORLD.settlements().stream().filter(s -> s.kind() == SettlementKind.FOUNDING).count();
        assertThat(count(map, 'v')).isEqualTo(WORLD.settlements().size() - founders);
        assertThat(count(map, '1')).isEqualTo(1);
        assertThat(count(map, '2')).isEqualTo(1);
        assertThat(count(map, Terrain.OCEAN.symbol()))
                .isEqualTo(tilesWhere(i -> WORLD.tile(i).terrain() == Terrain.OCEAN));
    }

    @Test
    void provinceMapHasNoSettlementMarksAndMarksOceanOnly() {
        String map = AsciiMapRenderer.render(WORLD, AsciiMapRenderer.Mode.PROVINCE);
        assertThat(count(map, 'v')).isZero();
        assertThat(count(map, '~')).isEqualTo(tilesWhere(i -> WORLD.tile(i).provinceId() < 0));
    }

    @Test
    void resourceMapShowsEveryTimberTile() {
        String map = AsciiMapRenderer.render(WORLD, AsciiMapRenderer.Mode.RESOURCE);
        long timber = tilesWhere(i -> WORLD.tile(i).deposit() != null
                && WORLD.tile(i).deposit().type() == ResourceType.TIMBER);
        assertThat(count(map, ResourceType.TIMBER.symbol())).isEqualTo(timber);
    }

    @Test
    void legendsExplainTheSymbols() {
        assertThat(AsciiMapRenderer.legend(AsciiMapRenderer.Mode.TERRAIN)).contains("~ ocean", "^ mountains", "v village");
        assertThat(AsciiMapRenderer.legend(AsciiMapRenderer.Mode.RESOURCE)).contains("T timber", "F fish");
        assertThat(AsciiMapRenderer.legend(AsciiMapRenderer.Mode.PROVINCE)).contains("province id");
    }
}
