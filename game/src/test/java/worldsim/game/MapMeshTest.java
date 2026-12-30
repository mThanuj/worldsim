package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.math.Matrix4;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import worldsim.world.HexGrid;

class MapMeshTest {

    private static final HexGrid GRID = new HexGrid(100, 60);

    @Test
    void theMapIsSplitIntoChunksThatFitAMesh() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                MapMesh mesh = new MapMesh(GRID, new HexLayout(GRID, 1.0));
                assertThat(mesh.chunkCount()).isEqualTo((6000 + MapMesh.TILES_PER_CHUNK - 1) / MapMesh.TILES_PER_CHUNK);
                mesh.dispose();
            }
        }, 1);
    }

    @Test
    void settingColoursPaintsEveryVertexOfEveryTile() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                MapMesh mesh = new MapMesh(GRID, new HexLayout(GRID, 1.0));
                int[] colors = new int[GRID.size()];
                Arrays.setAll(colors, i -> (i * 2654435) & 0xffffff);
                mesh.setColors(colors);
                for (int tile = 0; tile < GRID.size(); tile += 37) {
                    int rgb = colors[tile];
                    float expected = Color.toFloatBits((rgb >> 16) & 0xff, (rgb >> 8) & 0xff, rgb & 0xff, 255);
                    assertThat(mesh.colorBits(tile)).as("tile %d", tile).isEqualTo(expected);
                }
                mesh.render(new Matrix4());
                mesh.dispose();
            }
        }, 1);
    }

    @Test
    void aWrongNumberOfColoursIsRejected() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                MapMesh mesh = new MapMesh(GRID, new HexLayout(GRID, 1.0));
                assertThatThrownBy(() -> mesh.setColors(new int[5])).isInstanceOf(IllegalArgumentException.class);
                mesh.dispose();
            }
        }, 1);
    }
}
