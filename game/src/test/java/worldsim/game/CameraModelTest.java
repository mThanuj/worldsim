package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class CameraModelTest {

    private static CameraModel camera() {
        return new CameraModel(400, 200, 800, 600);
    }

    @Test
    void startsFittingTheWholeWorldCentred() {
        CameraModel camera = camera();
        assertThat(camera.zoom()).isCloseTo(camera.fitZoom(), within(1e-12));
        assertThat(camera.centerX()).isEqualTo(200);
        assertThat(camera.centerY()).isEqualTo(100);
        assertThat(camera.worldX(0)).isLessThan(0);
        assertThat(camera.worldX(800)).isGreaterThan(400);
    }

    @Test
    void screenAndWorldPointsRoundTrip() {
        CameraModel camera = camera();
        camera.set(150, 90, 6.0);
        assertThat(camera.worldX(400)).isCloseTo(camera.centerX(), within(1e-9));
        assertThat(camera.worldY(300)).isCloseTo(camera.centerY(), within(1e-9));
        assertThat(camera.worldX(500) - camera.worldX(400)).isCloseTo(100 / 6.0, within(1e-9));
        assertThat(camera.worldY(200) - camera.worldY(300)).isCloseTo(100 / 6.0, within(1e-9));
    }

    @Test
    void worldPointsMapToScreenPointsAndBack() {
        CameraModel camera = camera();
        camera.set(150, 90, 6.0);
        for (double sx : new double[] {0, 123.5, 400, 799}) {
            assertThat(camera.screenX(camera.worldX(sx))).isCloseTo(sx, within(1e-9));
        }
        for (double sy : new double[] {0, 77.25, 300, 599}) {
            assertThat(camera.screenY(camera.worldY(sy))).isCloseTo(sy, within(1e-9));
        }
        assertThat(camera.screenX(camera.centerX())).isCloseTo(400, within(1e-9));
        assertThat(camera.screenY(camera.centerY())).isCloseTo(300, within(1e-9));
    }

    @Test
    void zoomingKeepsThePointUnderTheCursorFixed() {
        CameraModel camera = camera();
        camera.set(200, 100, 4.0);
        double wx = camera.worldX(250);
        double wy = camera.worldY(420);
        camera.zoomAt(250, 420, 1.5);
        assertThat(camera.zoom()).isCloseTo(6.0, within(1e-9));
        assertThat(camera.worldX(250)).isCloseTo(wx, within(1e-9));
        assertThat(camera.worldY(420)).isCloseTo(wy, within(1e-9));
    }

    @Test
    void zoomIsLimitedBetweenFitAndTheMaximum() {
        CameraModel camera = camera();
        camera.zoomAt(400, 300, 0.001);
        assertThat(camera.zoom()).isCloseTo(camera.fitZoom(), within(1e-12));
        camera.zoomAt(400, 300, 1e9);
        assertThat(camera.zoom()).isEqualTo(80.0);
    }

    @Test
    void draggingMovesTheContentWithThePointer() {
        CameraModel camera = camera();
        camera.set(200, 100, 6.0);
        camera.panByPixels(60, -30);
        assertThat(camera.centerX()).isCloseTo(200 - 10, within(1e-9));
        assertThat(camera.centerY()).isCloseTo(100 - 5, within(1e-9));
    }

    @Test
    void theViewNeverLeavesTheWorld() {
        CameraModel camera = camera();
        camera.set(200, 100, 6.0);
        camera.panByPixels(100000, 100000);
        assertThat(camera.worldX(0)).isGreaterThanOrEqualTo(-1e-9);
        assertThat(camera.worldY(0)).isLessThanOrEqualTo(200 + 1e-9);
        camera.panByPixels(-1000000, -1000000);
        assertThat(camera.worldX(800)).isLessThanOrEqualTo(400 + 1e-9);
        assertThat(camera.worldY(600)).isGreaterThanOrEqualTo(-1e-9);
    }

    @Test
    void resizingKeepsTheViewInsideTheWorld() {
        CameraModel camera = camera();
        camera.set(380, 190, 6.0);
        camera.resize(1600, 1200);
        assertThat(camera.worldX(1600)).isLessThanOrEqualTo(400 + 1e-9);
        assertThat(camera.viewWidth()).isEqualTo(1600);
        assertThat(camera.zoom()).isGreaterThanOrEqualTo(camera.fitZoom());
    }
}
