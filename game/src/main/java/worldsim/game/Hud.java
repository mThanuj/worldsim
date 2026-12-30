package worldsim.game;

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import java.util.EnumMap;
import java.util.Map;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

/**
 * The user interface drawn over the map: a top bar with the date, pause, speed and population, a
 * province panel on the right (shown while a province is selected) and the map mode buttons.
 */
public final class Hud {

    /** What the buttons do. */
    public interface Actions {
        void togglePause();

        void setSpeed(Speed speed);

        void setMode(MapMode mode);
    }

    private static final float PAD = 8f;
    private static final float PANEL_WIDTH = 340f;

    private final Stage stage = new Stage(new ScreenViewport());
    private final Skin skin;
    private final Label dateLabel;
    private final Label statusLabel;
    private final Label populationLabel;
    private final Label youLabel;
    private final Table sidePanel;
    private final Label sideLabel;
    private final TextButton pauseButton;
    private final Map<Speed, TextButton> speedButtons = new EnumMap<>(Speed.class);
    private final Map<MapMode, TextButton> modeButtons = new EnumMap<>(MapMode.class);
    private final Table provincePanel;
    private final Label provinceTitle;
    private final Label provinceBody;

    public Hud(Style style, Actions actions) {
        skin = UiSkin.create(style);
        dateLabel = new Label("", skin);
        dateLabel.setName("date");
        statusLabel = new Label("", skin);
        statusLabel.setName("status");
        populationLabel = new Label("", skin);
        populationLabel.setName("population");
        youLabel = new Label("", skin);
        youLabel.setName("you");
        sideLabel = new Label("", skin);
        sideLabel.setName("side");
        sidePanel = new Table(skin);
        sidePanel.setBackground("panel");
        sidePanel.pad(PAD);
        sidePanel.add(sideLabel).left();
        sidePanel.setVisible(false);

        pauseButton = button("Pause", "pause");
        pauseButton.addListener(new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                actions.togglePause();
            }
        });

        Table bar = new Table(skin);
        bar.setBackground("panel");
        bar.pad(PAD);
        bar.add(dateLabel).left().width(260f);
        bar.add(statusLabel).left().width(150f);
        bar.add(pauseButton).padRight(PAD).width(90f);
        for (Speed speed : Speed.values()) {
            TextButton speedButton = button(HudText.speed(speed), "speed-" + speed.name());
            speedButton.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    actions.setSpeed(speed);
                }
            });
            speedButtons.put(speed, speedButton);
            bar.add(speedButton).padRight(PAD / 2).width(56f);
        }
        bar.add(youLabel).padLeft(PAD * 2).left();
        bar.add().expandX();
        bar.add(populationLabel).right();

        provinceTitle = new Label("", skin);
        provinceTitle.setName("province-title");
        provinceBody = new Label("", skin);
        provinceBody.setName("province-body");
        provincePanel = new Table(skin);
        provincePanel.setBackground("panel");
        provincePanel.pad(PAD);
        provincePanel.add(provinceTitle).left().padBottom(PAD).row();
        provincePanel.add(provinceBody).left();
        provincePanel.setVisible(false);

        Table modes = new Table(skin);
        for (MapMode mode : MapMode.values()) {
            TextButton modeButton = button(mode.label(), "mode-" + mode.name());
            modeButton.addListener(new ChangeListener() {
                @Override
                public void changed(ChangeEvent event, Actor actor) {
                    actions.setMode(mode);
                }
            });
            modeButtons.put(mode, modeButton);
            modes.add(modeButton).padRight(PAD / 2).width(110f);
        }

        Table root = new Table();
        root.setFillParent(true);
        root.top();
        root.add(bar).growX().colspan(2);
        root.row();
        root.add(sidePanel).top().left().pad(PAD).expand();
        root.add(provincePanel).top().right().width(PANEL_WIDTH).pad(PAD).expandY();
        root.row();
        root.add(modes).left().colspan(2).pad(PAD);
        stage.addActor(root);
    }

    private TextButton button(String text, String name) {
        TextButton button = new TextButton(text, skin);
        button.setName(name);
        button.setProgrammaticChangeEvents(false);
        return button;
    }

    public Stage stage() {
        return stage;
    }

    public void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    /**
     * Refreshes every label and button state from the latest simulation state.
     *
     * @param panel what to show about the selected province, or null if none is selected
     */
    public void update(Snapshot snapshot, boolean paused, Speed speed, MapMode mode, ProvincePanelModel.Panel panel) {
        dateLabel.setText(HudText.date(snapshot));
        statusLabel.setText(HudText.status(paused, speed));
        populationLabel.setText(HudText.population(snapshot));
        pauseButton.setText(paused ? "Play" : "Pause");
        for (Map.Entry<Speed, TextButton> entry : speedButtons.entrySet()) {
            entry.getValue().setChecked(entry.getKey() == speed);
        }
        for (Map.Entry<MapMode, TextButton> entry : modeButtons.entrySet()) {
            entry.getValue().setChecked(entry.getKey() == mode);
        }
        provincePanel.setVisible(panel != null);
        if (panel != null) {
            provinceTitle.setText(panel.title());
            provinceBody.setText(panel.body());
        }
    }

    /** Shows or hides the pause and speed buttons (a multiplayer world has a fixed speed). */
    public void setClockControlsVisible(boolean visible) {
        pauseButton.setVisible(visible);
        for (TextButton speedButton : speedButtons.values()) {
            speedButton.setVisible(visible);
        }
    }

    /**
     * Sets the words about who is playing.
     *
     * @param you       what the top bar says about this player (for example "You lead Varnis")
     * @param sideText  the side panel's text; the panel is hidden when it is empty
     */
    public void setSession(String you, String sideText) {
        youLabel.setText(you);
        sideLabel.setText(sideText);
        sidePanel.setVisible(!sideText.isEmpty());
    }

    public void draw(float delta) {
        stage.act(delta);
        stage.draw();
    }

    public void dispose() {
        stage.dispose();
        skin.dispose();
    }
}
