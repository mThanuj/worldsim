package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import worldsim.world.Settlement;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;
import worldsim.world.gen.WorldGenerator;

class MapPickerTest {

    private static final World WORLD = WorldGenerator.generate(new WorldGenConfig(7, 60, 40, 0.40, 10, 2, 3));
    private static final HexLayout LAYOUT = new HexLayout(WORLD.grid(), 1.0);

    private static CameraModel camera() {
        CameraModel camera = new CameraModel(LAYOUT.worldWidth(), LAYOUT.worldHeight(), 1000, 700);
        camera.set(LAYOUT.worldWidth() / 2, LAYOUT.worldHeight() / 2, camera.fitZoom() * 1.5);
        return camera;
    }

    @Test
    void aClickOnATilesCentrePicksThatTileAndItsProvince() {
        CameraModel camera = camera();
        for (int tile = 0; tile < WORLD.tileCount(); tile += 11) {
            int sx = (int) Math.round(camera.screenX(LAYOUT.centerX(tile)));
            int sy = (int) Math.round(camera.screenY(LAYOUT.centerY(tile)));
            if (sx < 0 || sy < 0 || sx >= 1000 || sy >= 700) {
                continue;
            }
            assertThat(MapPicker.tileAt(LAYOUT, camera, sx, sy)).as("tile %d", tile).isEqualTo(tile);
            assertThat(MapPicker.provinceAt(WORLD, LAYOUT, camera, sx, sy)).isEqualTo(WORLD.tile(tile).provinceId());
        }
    }

    @Test
    void aSettlementHomePicksItsProvince() {
        CameraModel camera = camera();
        Settlement settlement = WORLD.settlements().get(0);
        int sx = (int) Math.round(camera.screenX(LAYOUT.centerX(settlement.homeTile())));
        int sy = (int) Math.round(camera.screenY(LAYOUT.centerY(settlement.homeTile())));
        assertThat(MapPicker.provinceAt(WORLD, LAYOUT, camera, sx, sy)).isEqualTo(settlement.provinceId());
    }

    @Test
    void outsideTheMapAndOverSaltWaterThereIsNoProvince() {
        CameraModel camera = new CameraModel(LAYOUT.worldWidth(), LAYOUT.worldHeight(), 1000, 700);
        assertThat(MapPicker.provinceAt(WORLD, LAYOUT, camera, 0, 0)).isEqualTo(-1);
        int ocean = -1;
        for (int i = 0; i < WORLD.tileCount() && ocean < 0; i++) {
            if (WORLD.tile(i).provinceId() < 0) {
                ocean = i;
            }
        }
        int sx = (int) Math.round(camera.screenX(LAYOUT.centerX(ocean)));
        int sy = (int) Math.round(camera.screenY(LAYOUT.centerY(ocean)));
        assertThat(MapPicker.provinceAt(WORLD, LAYOUT, camera, sx, sy)).isEqualTo(-1);
    }
}
