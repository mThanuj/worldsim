package worldsim.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputMultiplexer;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.utils.ScreenUtils;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicReference;
import worldsim.net.GameClient;
import worldsim.net.Mode;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;
import worldsim.world.World;
import worldsim.world.gen.WorldGenConfig;

/**
 * The viewer application: generates the world, runs the simulation and draws the map. The view
 * state is saved every {@link #SAVE_INTERVAL_SECONDS} seconds and on exit; started with
 * {@code --resume}, it re-simulates to the saved day and restores the view.
 */
public final class WorldSimApp extends ApplicationAdapter {

    /** How often the view state is written while the window is open. */
    static final float SAVE_INTERVAL_SECONDS = 2f;

    /** While the happiness map shows, its colours are recomputed at most this often (in seconds) as days pass. */
    static final float COLOR_REFRESH_SECONDS = 0.25f;

    private final LaunchOptions options;
    private float secondsSinceSave;
    private boolean viewStateUnsavable;
    private Style style;
    private World world;
    private Session session;
    private GameClient client;
    private HexLayout layout;
    private CameraModel cameraModel;
    private OrthographicCamera camera;
    private MapMesh mapMesh;
    private OverlayRenderer overlay;
    private Hud hud;
    private int selectedProvince = -1;
    private MapMode mode = MapMode.TERRAIN;
    private long coloredDay;
    private float secondsSinceColors;
    private MapInputHandler input;
    private LaunchOptions.PlayMode playing;
    private StartScreen startScreen;
    private boolean starterRunning;
    private volatile boolean disposed;
    private final AtomicReference<Started> starting = new AtomicReference<>();

    /** The outcome of starting a world from the start screen: a session, or the reason there is none. */
    private record Started(Session session, StartRequest request, String problem) {}

    public WorldSimApp(LaunchOptions options) {
        this.options = options;
    }

    public LaunchOptions options() {
        return options;
    }

    @Override
    public void create() {
        style = loadStyle();
        if (options.playMode() == LaunchOptions.PlayMode.MENU) {
            startScreen = new StartScreen(style, options, this::startFromMenu);
            Gdx.input.setInputProcessor(startScreen.stage());
            return;
        }
        ViewState saved = options.resume() && options.statePath() != null
                ? ViewStateFile.load(options.statePath()).orElse(null)
                : null;
        StartRequest request = StartRequest.from(options);
        if (saved != null) {
            request = request.withSeed(saved.seed());
        }
        enterWorld(openSession(request, saved), request.mode(), saved);
    }

    /** Starts the world the player chose on the start screen, off the window thread: it can take seconds. */
    private void startFromMenu(StartRequest request) {
        if (starterRunning) {
            return;
        }
        starterRunning = true;
        startScreen.setBusy(true);
        startScreen.showStatus(request.mode() == LaunchOptions.PlayMode.JOIN ? "Joining..." : "Starting the world...", false);
        Thread starter = new Thread(() -> {
            Started result;
            try {
                result = new Started(openSession(request, null), request, "");
            } catch (SessionException e) {
                result = new Started(null, request, e.getMessage());
            }
            if (disposed && result.session() != null) {
                result.session().close();
                return;
            }
            starting.set(result);
        }, "world-starter");
        starter.setDaemon(true);
        starter.start();
    }

    /** Builds everything the window needs around a world that is ready: the map, the overlays, the panels and the input. */
    private void enterWorld(Session newSession, LaunchOptions.PlayMode playMode, ViewState saved) {
        session = newSession;
        playing = playMode;
        client = session.client();
        world = client.world();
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
                WorldSimApp.this.togglePause();
            }

            @Override
            public void reloadStyle() {
                style = loadStyle();
                overlay.setStyle(style);
                refreshColors();
                hud.dispose();
                hud = newHud();
                Gdx.input.setInputProcessor(new InputMultiplexer(hud.stage(), input));
            }

            @Override
            public void clearSelection() {
                selectedProvince = -1;
            }
        });
        hud = newHud();
        Gdx.input.setInputProcessor(new InputMultiplexer(hud.stage(), input));
        if (saved != null) {
            mode = saved.mode();
            selectedProvince = saved.selectedProvince() < world.provinces().size() ? saved.selectedProvince() : -1;
            cameraModel.set(saved.cameraX(), saved.cameraY(), saved.zoom());
            refreshColors();
        }
    }

    private Session openSession(StartRequest request, ViewState saved) {
        try {
            WorldGenConfig config = WorldGenConfig.defaults(request.seed());
            return switch (request.mode()) {
                case SOLO -> saved == null
                        ? Session.solo(config, 0, Speed.X1, true)
                        : Session.solo(config, saved.day(), saved.speed(), saved.paused());
                case HOST -> Session.host(config, request.speed(), request.password(), request.port(), request.name());
                case JOIN -> Session.join(request.joinHost(), request.port(), request.name(), request.password(), request.nation());
                case MENU -> throw new IllegalStateException("the start screen is not a way to play");
            };
        } catch (IOException e) {
            throw new SessionException(switch (request.mode()) {
                case SOLO, MENU -> "cannot start the world: " + e.getMessage();
                case HOST -> "cannot host on port " + request.port() + ": " + e.getMessage();
                case JOIN -> "cannot join " + request.joinHost() + ":" + request.port() + ": " + e.getMessage();
            }, e);
        }
    }

    /** The current view as a state that {@code --resume} can restore. */
    ViewState captureViewState() {
        return new ViewState(
                world.seed(), client.snapshot().day(), client.speed(), client.isPaused(), mode,
                cameraModel.centerX(), cameraModel.centerY(), cameraModel.zoom(), selectedProvince);
    }

    void saveViewState() {
        if (playing != LaunchOptions.PlayMode.SOLO || options.statePath() == null || viewStateUnsavable) {
            return; // only a solo world is restored, and only when the player asked for a saved view
        }
        try {
            ViewStateFile.save(options.statePath(), captureViewState());
        } catch (IOException e) {
            // A view that cannot be saved must never stop the window: say so once and go on.
            viewStateUnsavable = true;
            System.err.println("cannot save the view to " + options.statePath() + ": " + e.getMessage()
                    + " (carrying on without saving it)");
        }
    }

    private Hud newHud() {
        Hud created = new Hud(style, new Hud.Actions() {
            @Override
            public void togglePause() {
                WorldSimApp.this.togglePause();
            }

            @Override
            public void setSpeed(Speed speed) {
                client.setSpeed(speed);
            }

            @Override
            public void setMode(MapMode newMode) {
                mode = newMode;
                refreshColors();
            }
        });
        created.setClockControlsVisible(client.mode() == Mode.SOLO);
        created.resize(cameraModel.viewWidth(), cameraModel.viewHeight());
        return created;
    }

    private void togglePause() {
        if (client.mode() != Mode.SOLO) {
            return; // the clock of a multiplayer world is fixed
        }
        if (client.isPaused()) {
            client.resume();
        } else {
            client.pause();
        }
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
        Snapshot snapshot = client.snapshot();
        mapMesh.setColors(TileColorizer.colors(world, mode, snapshot, style));
        coloredDay = snapshot.day();
        secondsSinceColors = 0;
    }

    /** The happiness map depends on the simulation, so it is recomputed as days pass (not every frame: it touches every tile). */
    private void keepHappinessMapCurrent(Snapshot snapshot, float delta) {
        secondsSinceColors += delta;
        if (mode == MapMode.HAPPINESS && snapshot.day() != coloredDay && secondsSinceColors >= COLOR_REFRESH_SECONDS) {
            refreshColors();
        }
    }

    @Override
    public void resize(int width, int height) {
        if (width > 0 && height > 0) {
            if (startScreen != null) {
                startScreen.resize(width, height);
                return;
            }
            cameraModel.resize(width, height);
            hud.resize(width, height);
        }
    }

    @Override
    public void render() {
        int background = style.color("ui.background");
        ScreenUtils.clear(
                ((background >> 16) & 0xff) / 255f, ((background >> 8) & 0xff) / 255f, (background & 0xff) / 255f, 1f);
        if (startScreen != null) {
            renderStartScreen();
            return;
        }
        double zoom = cameraModel.zoom();
        camera.setToOrtho(false, (float) (cameraModel.viewWidth() / zoom), (float) (cameraModel.viewHeight() / zoom));
        camera.position.set((float) cameraModel.centerX(), (float) cameraModel.centerY(), 0f);
        camera.update();
        mapMesh.render(camera.combined);
        overlay.draw(camera, cameraModel, client.snapshot(), selectedProvince);
        Snapshot snapshot = client.snapshot();
        keepHappinessMapCurrent(snapshot, Gdx.graphics.getDeltaTime());
        ProvincePanelModel.Panel panel =
                selectedProvince < 0 ? null : ProvincePanelModel.of(world, snapshot, selectedProvince);
        hud.update(snapshot, client.isPaused(), client.speed(), mode, panel);
        hud.setSession(
                SessionText.you(client.nation(), client.nations()),
                SessionText.sidePanel(
                        client.mode() == Mode.MULTIPLAYER,
                        session.hostLine(),
                        client.disconnectReason(),
                        client.players(),
                        client.nations()));
        hud.draw(Gdx.graphics.getDeltaTime());
        secondsSinceSave += Gdx.graphics.getDeltaTime();
        if (secondsSinceSave >= SAVE_INTERVAL_SECONDS) {
            secondsSinceSave = 0;
            saveViewState();
        }
    }

    /** Draws the start screen, and moves on to the world once the one the player asked for is ready. */
    private void renderStartScreen() {
        Started result = starting.getAndSet(null);
        if (result != null) {
            starterRunning = false;
            if (result.session() != null) {
                startScreen.dispose();
                startScreen = null;
                enterWorld(result.session(), result.request().mode(), null);
                return;
            }
            startScreen.showStatus(result.problem(), true);
            startScreen.setBusy(false);
        }
        startScreen.draw(Gdx.graphics.getDeltaTime());
    }

    @Override
    public void dispose() {
        disposed = true;
        if (startScreen != null) {
            startScreen.dispose();
        }
        if (session == null) {
            return;
        }
        saveViewState();
        session.close();
        mapMesh.dispose();
        overlay.dispose();
        hud.dispose();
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

    long coloredDay() {
        return coloredDay;
    }

    GameClient client() {
        return client;
    }

    Session session() {
        return session;
    }

    /** The start screen while it is showing, else null. */
    StartScreen startScreen() {
        return startScreen;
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

    Hud hud() {
        return hud;
    }
}
