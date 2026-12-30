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
                });
                hud.resize(1280, 800);
                hud.update(SNAPSHOT, true, Speed.X1);
                assertThat(text(hud, "date")).isEqualTo("Year 1, month 4, day 11");
                assertThat(text(hud, "status")).isEqualTo("Paused");
                assertThat(text(hud, "population")).isEqualTo("Population 60");
                assertThat(text(hud, "pause")).isEqualTo("Play");
                hud.update(SNAPSHOT, false, Speed.X5);
                assertThat(text(hud, "status")).isEqualTo("Running 5x");
                assertThat(text(hud, "pause")).isEqualTo("Pause");
                assertThat(((TextButton) hud.stage().getRoot().findActor("speed-X5")).isChecked()).isTrue();
                assertThat(((TextButton) hud.stage().getRoot().findActor("speed-X1")).isChecked()).isFalse();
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
                });
                click(hud.stage().getRoot().findActor("pause"));
                click(hud.stage().getRoot().findActor("speed-X2"));
                click(hud.stage().getRoot().findActor("speed-MAX"));
                hud.dispose();
            }
        }, 1);
        assertThat(calls).containsExactly("pause", "speed X2", "speed MAX");
    }
}
