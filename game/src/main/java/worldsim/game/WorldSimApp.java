package worldsim.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.ScreenUtils;
import java.io.IOException;
import worldsim.sim.Simulation;
import worldsim.sim.SimulationRunner;
import worldsim.world.World;
import worldsim.world.gen.WorldGenerator;

/** The viewer application: generates the world, runs the simulation and draws the map. */
public final class WorldSimApp extends ApplicationAdapter {

    private final LaunchOptions options;
    private Style style;
    private World world;
    private SimulationRunner runner;
    private HexLayout layout;
    private CameraModel cameraModel;
    private OrthographicCamera camera;
    private MapMesh mapMesh;
    private OverlayRenderer overlay;
    private int selectedProvince = -1;
    private MapMode mode = MapMode.TERRAIN;
    private MapInputHandler input;

    public WorldSimApp(LaunchOptions options) {
        this.options = options;
    }

    public LaunchOptions options() {
        return options;
    }

    @Override
    public void create() {
        style = loadStyle();
        world = WorldGenerator.generate(options.config());
        runner = new SimulationRunner(Simulation.create(world));
        runner.start();
        layout = new HexLayout(world.grid(), 1.0);
        cameraModel = new CameraModel(
                layout.worldWidth(), layout.worldHeight(), Math.max(1, Gdx.graphics.getWidth()), Math.max(1, Gdx.graphics.getHeight()));
        camera = new OrthographicCamera();
        mapMesh = new MapMesh(world.grid(), layout);
        overlay = new OverlayRenderer(world, layout, style);
        refreshColors();
        input = new MapInputHandler(cameraModel, new MapInputHandler.Listener() {
            @Override
            public void modeSelected(MapMode newMode) {
                mode = newMode;
                refreshColors();
            }

            @Override
            public void clicked(int screenX, int screenY) {
                selectedProvince = MapPicker.provinceAt(world, layout, cameraModel, screenX, screenY);
            }

            @Override
            public void togglePause() {
                runner.setPaused(!runner.isPaused());
            }

            @Override
            public void reloadStyle() {
                style = loadStyle();
                overlay.setStyle(style);
                refreshColors();
            }

            @Override
            public void clearSelection() {
                selectedProvince = -1;
            }
        });
        Gdx.input.setInputProcessor(input);
    }

    private Style loadStyle() {
        if (options.stylePath() == null) {
            return Style.builtIn();
        }
        try {
            return Style.load(options.stylePath());
        } catch (IOException e) {
            throw new IllegalStateException("cannot read style file " + options.stylePath(), e);
        }
    }

    private void refreshColors() {
        mapMesh.setColors(TileColorizer.colors(world, mode, runner.snapshot(), style));
    }

    @Override
    public void resize(int width, int height) {
        if (width > 0 && height > 0) {
            cameraModel.resize(width, height);
        }
    }

    @Override
    public void render() {
        int background = style.color("ui.background");
        ScreenUtils.clear(
                ((background >> 16) & 0xff) / 255f, ((background >> 8) & 0xff) / 255f, (background & 0xff) / 255f, 1f);
        double zoom = cameraModel.zoom();
        camera.setToOrtho(false, (float) (cameraModel.viewWidth() / zoom), (float) (cameraModel.viewHeight() / zoom));
        camera.position.set((float) cameraModel.centerX(), (float) cameraModel.centerY(), 0f);
        camera.update();
        mapMesh.render(camera.combined);
        overlay.draw(camera, cameraModel, runner.snapshot(), selectedProvince);
    }

    @Override
    public void dispose() {
        runner.stop();
        mapMesh.dispose();
        overlay.dispose();
    }

    /** The input handler, for tests. */
    MapInputHandler inputHandler() {
        return input;
    }

    CameraModel cameraModel() {
        return cameraModel;
    }

    MapMode mode() {
        return mode;
    }

    SimulationRunner runner() {
        return runner;
    }

    World world() {
        return world;
    }

    HexLayout layout() {
        return layout;
    }

    int selectedProvince() {
        return selectedProvince;
    }
}
