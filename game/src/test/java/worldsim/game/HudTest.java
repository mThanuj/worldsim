package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.ui.Label;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import worldsim.sim.CampSnapshot;
import worldsim.sim.Snapshot;
import worldsim.sim.Speed;

class HudTest {

    private static final Snapshot SNAPSHOT =
            new Snapshot(100, List.of(new CampSnapshot(0, "A", 0, 60, 12, 0.7, 0.7, 100, 1, 0, 0)));

    private static void click(Actor actor) {
        actor.fire(new ChangeListener.ChangeEvent());
    }

    private static String text(Hud hud, String name) {
        Actor actor = hud.stage().getRoot().findActor(name);
        return actor instanceof Label label ? label.getText().toString() : ((TextButton) actor).getText().toString();
    }

    @Test
    void theTopBarShowsTheDateStatusAndPopulation() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                Hud hud = new Hud(Style.builtIn(), new Hud.Actions() {
                    @Override
                    public void togglePause() {}

                    @Override
                    public void setSpeed(Speed speed) {}

                    @Override
                    public void setMode(MapMode mode) {}
                });
                hud.resize(1280, 800);
                hud.update(SNAPSHOT, true, Speed.X1, MapMode.TERRAIN, null);
                assertThat(text(hud, "date")).isEqualTo("Year 1, month 4, day 11");
                assertThat(text(hud, "status")).isEqualTo("Paused");
                assertThat(text(hud, "population")).isEqualTo("Population 60");
                assertThat(text(hud, "pause")).isEqualTo("Play");
                hud.update(SNAPSHOT, false, Speed.X5, MapMode.RESOURCE, null);
                assertThat(text(hud, "status")).isEqualTo("Running 5x");
                assertThat(text(hud, "pause")).isEqualTo("Pause");
                assertThat(((TextButton) hud.stage().getRoot().findActor("speed-X5")).isChecked()).isTrue();
                assertThat(((TextButton) hud.stage().getRoot().findActor("speed-X1")).isChecked()).isFalse();
                assertThat(((TextButton) hud.stage().getRoot().findActor("mode-RESOURCE")).isChecked()).isTrue();
                assertThat(((TextButton) hud.stage().getRoot().findActor("mode-TERRAIN")).isChecked()).isFalse();
                hud.draw(0.016f);
                hud.dispose();
            }
        }, 1);
    }

    @Test
    void theProvincePanelAppearsOnlyWhileAProvinceIsSelected() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                Hud hud = new Hud(Style.builtIn(), new Hud.Actions() {
                    @Override
                    public void togglePause() {}

                    @Override
                    public void setSpeed(Speed speed) {}

                    @Override
                    public void setMode(MapMode mode) {}
                });
                hud.resize(1280, 800);
                Actor title = hud.stage().getRoot().findActor("province-title");
                hud.update(SNAPSHOT, true, Speed.X1, MapMode.TERRAIN, null);
                assertThat(title.getParent().isVisible()).isFalse();
                hud.update(SNAPSHOT, true, Speed.X1, MapMode.TERRAIN,
                        new ProvincePanelModel.Panel("Eastmoor", List.of("Land tiles: 80", "Fishing: 5 tiles")));
                assertThat(title.getParent().isVisible()).isTrue();
                assertThat(text(hud, "province-title")).isEqualTo("Eastmoor");
                assertThat(text(hud, "province-body")).isEqualTo("Land tiles: 80\nFishing: 5 tiles");
                hud.draw(0.016f);
                hud.dispose();
            }
        }, 1);
    }

    @Test
    void theButtonsCallTheActions() {
        List<String> calls = new ArrayList<>();
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                Hud hud = new Hud(Style.builtIn(), new Hud.Actions() {
                    @Override
                    public void togglePause() {
                        calls.add("pause");
                    }

                    @Override
                    public void setSpeed(Speed speed) {
                        calls.add("speed " + speed);
                    }

                    @Override
                    public void setMode(MapMode mode) {
                        calls.add("mode " + mode);
                    }
                });
                click(hud.stage().getRoot().findActor("pause"));
                click(hud.stage().getRoot().findActor("speed-X2"));
                click(hud.stage().getRoot().findActor("speed-MAX"));
                click(hud.stage().getRoot().findActor("mode-HAPPINESS"));
                hud.dispose();
            }
        }, 1);
        assertThat(calls).containsExactly("pause", "speed X2", "speed MAX", "mode HAPPINESS");
    }

    @Test
    void theClockControlsCanBeHiddenAndTheSessionWordsAreShownOrHidden() {
        HeadlessHarness.run(new ApplicationAdapter() {
            @Override
            public void create() {
                Hud hud = new Hud(Style.builtIn(), new Hud.Actions() {
                    @Override
                    public void togglePause() {}

                    @Override
                    public void setSpeed(Speed speed) {}

                    @Override
                    public void setMode(MapMode mode) {}
                });
                hud.resize(1280, 800);
                Actor pause = hud.stage().getRoot().findActor("pause");
                Actor speed = hud.stage().getRoot().findActor("speed-X5");
                assertThat(pause.isVisible() && speed.isVisible()).isTrue();
                hud.setClockControlsVisible(false);
                assertThat(pause.isVisible() || speed.isVisible()).isFalse();
                hud.setClockControlsVisible(true);
                assertThat(pause.isVisible() && speed.isVisible()).isTrue();

                Actor sideLabel = hud.stage().getRoot().findActor("side");
                assertThat(sideLabel.getParent().isVisible()).as("hidden until there is something to say").isFalse();
                hud.setSession("You lead Varnis", "Players\n  Ada - Varnis");
                assertThat(text(hud, "you")).isEqualTo("You lead Varnis");
                assertThat(text(hud, "side")).isEqualTo("Players\n  Ada - Varnis");
                assertThat(sideLabel.getParent().isVisible()).isTrue();
                hud.setSession("Watching", "");
                assertThat(sideLabel.getParent().isVisible()).isFalse();
                hud.draw(0.016f);
                hud.dispose();
            }
        }, 2);
    }
}
