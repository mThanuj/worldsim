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

/** The user interface drawn over the map: a top bar with the date, pause, speed and population. */
public final class Hud {

    /** What the buttons do. */
    public interface Actions {
        void togglePause();

        void setSpeed(Speed speed);
    }

    private static final float PAD = 8f;

    private final Stage stage = new Stage(new ScreenViewport());
    private final Skin skin;
    private final Label dateLabel;
    private final Label statusLabel;
    private final Label populationLabel;
    private final TextButton pauseButton;
    private final Map<Speed, TextButton> speedButtons = new EnumMap<>(Speed.class);

    public Hud(Style style, Actions actions) {
        skin = UiSkin.create(style);
        dateLabel = new Label("", skin);
        dateLabel.setName("date");
        statusLabel = new Label("", skin);
        statusLabel.setName("status");
        populationLabel = new Label("", skin);
        populationLabel.setName("population");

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
        bar.add().expandX();
        bar.add(populationLabel).right();

        Table root = new Table();
        root.setFillParent(true);
        root.top();
        root.add(bar).growX();
        root.row();
        root.add().expand();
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

    /** Refreshes every label and button state from the latest simulation state. */
    public void update(Snapshot snapshot, boolean paused, Speed speed) {
        dateLabel.setText(HudText.date(snapshot));
        statusLabel.setText(HudText.status(paused, speed));
        populationLabel.setText(HudText.population(snapshot));
        pauseButton.setText(paused ? "Play" : "Pause");
        for (Map.Entry<Speed, TextButton> entry : speedButtons.entrySet()) {
            entry.getValue().setChecked(entry.getKey() == speed);
        }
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
