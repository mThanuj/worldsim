package worldsim.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.ButtonGroup;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.ui.TextField;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import java.util.function.Consumer;
import worldsim.net.GameClient;
import worldsim.net.GameVersion;
import worldsim.net.Protocol;
import worldsim.sim.Speed;

/**
 * The first screen when the game is started without saying how to play: a name, then play alone,
 * host a world for friends, or join a friend's. It checks the form and hands a {@link StartRequest}
 * to its listener; everything it says about problems is in plain words.
 */
final class StartScreen {

    private static final float FIELD_WIDTH = 300f;
    private static final float PAD = 8f;

    private final Stage stage = new Stage(new ScreenViewport());
    private final Skin skin;
    private final TextField nameField;
    private final TextField seedField;
    private final TextField hostPortField;
    private final TextField hostPasswordField;
    private final TextField joinAddressField;
    private final TextField joinPasswordField;
    private final TextButton[] speedButtons = new TextButton[3];
    private final TextButton firstFreeButton;
    private final TextButton watchButton;
    private final TextButton soloButton;
    private final TextButton hostButton;
    private final TextButton joinButton;
    private final Label statusLabel;
    private final Color normalColor;
    private final Color accentColor;
    private final Color errorColor = new Color(1f, 0.55f, 0.5f, 1f);
    private boolean busy;

    /**
     * @param defaults the values the fields start with (from the command line)
     * @param listener called with a valid request when the player presses one of the three buttons
     */
    StartScreen(Style style, LaunchOptions defaults, Consumer<StartRequest> listener) {
        skin = UiSkin.create(style);
        normalColor = UiSkin.color(style.color("ui.text"), 1f);
        accentColor = UiSkin.color(style.color("ui.accent"), 1f);
        nameField = field("name", defaults.playerName());
        seedField = field("seed", String.valueOf(defaults.config().seed()));
        hostPortField = field("host-port", String.valueOf(defaults.port()));
        hostPasswordField = field("host-password", defaults.password());
        joinAddressField = field("join-address", defaults.joinHost().isEmpty() ? "" : defaults.joinHost() + ":" + defaults.port());
        joinPasswordField = field("join-password", defaults.password());

        ButtonGroup<TextButton> speeds = new ButtonGroup<>();
        Speed[] choices = {Speed.X1, Speed.X2, Speed.X5};
        for (int i = 0; i < choices.length; i++) {
            speedButtons[i] = button(HudText.speed(choices[i]), "speed-" + choices[i].daysPerSecond());
            speeds.add(speedButtons[i]);
            speedButtons[i].setChecked(choices[i] == defaults.speed());
        }
        if (speeds.getChecked() == null) {
            speedButtons[0].setChecked(true);
        }
        ButtonGroup<TextButton> nations = new ButtonGroup<>();
        firstFreeButton = button("First free nation", "nation-auto");
        watchButton = button("Just watch", "nation-spectate");
        nations.add(firstFreeButton);
        nations.add(watchButton);
        (defaults.nation() == Protocol.SPECTATOR ? watchButton : firstFreeButton).setChecked(true);

        soloButton = button("Play alone", "solo");
        soloButton.addListener(clicked(() -> submit(StartRequest.solo(nameField.getText(), seedField.getText()), listener)));
        hostButton = button("Host a world", "host");
        hostButton.addListener(clicked(() -> submit(
                StartRequest.host(nameField.getText(), seedField.getText(), hostPortField.getText(), chosenSpeed(), hostPasswordField.getText()),
                listener)));
        joinButton = button("Join", "join");
        joinButton.addListener(clicked(() -> submit(
                StartRequest.join(nameField.getText(), joinAddressField.getText(), joinPasswordField.getText(), chosenNation()), listener)));

        statusLabel = new Label("", skin);
        statusLabel.setName("status");
        statusLabel.setWrap(true);

        Table form = new Table(skin);
        form.setBackground("panel");
        form.pad(PAD * 3);
        Label versionLabel = new Label(GameVersion.describe(), skin);
        versionLabel.setName("version");
        form.add(new Label("WorldSim", skin)).colspan(2).left().row();
        form.add(versionLabel).colspan(2).left().padBottom(PAD * 2).row();
        row(form, "Your name", nameField);
        heading(form, "Play alone");
        row(form, "World seed", seedField);
        form.add(soloButton).colspan(2).left().padTop(PAD).row();
        heading(form, "Host a world for friends");
        row(form, "Port", hostPortField);
        Table speedRow = new Table();
        for (TextButton speedButton : speedButtons) {
            speedRow.add(speedButton).padRight(PAD).width(56f);
        }
        form.add(new Label("Days per second", skin)).left().padRight(PAD * 2);
        form.add(speedRow).left().row();
        row(form, "Password (optional)", hostPasswordField);
        form.add(hostButton).colspan(2).left().padTop(PAD).row();
        heading(form, "Join a friend's world");
        row(form, "Address", joinAddressField);
        row(form, "Password", joinPasswordField);
        Table nationRow = new Table();
        nationRow.add(firstFreeButton).padRight(PAD);
        nationRow.add(watchButton);
        form.add(new Label("Play as", skin)).left().padRight(PAD * 2);
        form.add(nationRow).left().row();
        form.add(joinButton).colspan(2).left().padTop(PAD).row();
        form.add(statusLabel).colspan(2).left().width(FIELD_WIDTH + 150f).padTop(PAD * 2);

        Table root = new Table();
        root.setFillParent(true);
        root.add(form);
        stage.addActor(root);
    }

    private TextField field(String name, String text) {
        TextField field = new TextField(text, skin);
        field.setName(name);
        return field;
    }

    private TextButton button(String text, String name) {
        TextButton button = new TextButton(text, skin);
        button.setName(name);
        button.setProgrammaticChangeEvents(false);
        return button;
    }

    private void row(Table form, String label, TextField field) {
        form.add(new Label(label, skin)).left().padRight(PAD * 2).padTop(PAD / 2);
        form.add(field).width(FIELD_WIDTH).left().padTop(PAD / 2).row();
    }

    private void heading(Table form, String text) {
        Label heading = new Label(text, skin);
        heading.setColor(accentColor);
        form.add(heading).colspan(2).left().padTop(PAD * 2).row();
    }

    private static ChangeListener clicked(Runnable action) {
        return new ChangeListener() {
            @Override
            public void changed(ChangeEvent event, Actor actor) {
                action.run();
            }
        };
    }

    private Speed chosenSpeed() {
        if (speedButtons[2].isChecked()) {
            return Speed.X5;
        }
        return speedButtons[1].isChecked() ? Speed.X2 : Speed.X1;
    }

    private int chosenNation() {
        return watchButton.isChecked() ? Protocol.SPECTATOR : GameClient.FIRST_FREE;
    }

    private void submit(StartRequest.Outcome outcome, Consumer<StartRequest> listener) {
        if (busy) {
            return;
        }
        if (outcome.ok()) {
            listener.accept(outcome.request());
        } else {
            showStatus(outcome.problem(), true);
        }
    }

    /** Shows a line under the form, in the warning colour if it is an error. */
    void showStatus(String text, boolean error) {
        statusLabel.setText(text);
        statusLabel.setColor(error ? errorColor : normalColor);
    }

    /** While a world is starting or a join is in progress the three buttons do nothing. */
    void setBusy(boolean busy) {
        this.busy = busy;
        soloButton.setDisabled(busy);
        hostButton.setDisabled(busy);
        joinButton.setDisabled(busy);
    }

    Stage stage() {
        return stage;
    }

    void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
    }

    void draw(float delta) {
        stage.act(delta);
        stage.draw();
    }

    void dispose() {
        stage.dispose();
        skin.dispose();
    }
}
