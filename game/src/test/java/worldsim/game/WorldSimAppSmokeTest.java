package worldsim.game;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.badlogic.gdx.ApplicationAdapter;
import org.junit.jupiter.api.Test;

class WorldSimAppSmokeTest {

    @Test
    void theAppCreatesRendersAndDisposesWithoutAWindow() {
        WorldSimApp app = new WorldSimApp(LaunchOptions.parse(new String[0]));
        HeadlessHarness.run(app, 5);
        assertThat(app.options().config().seed()).isEqualTo(1);
    }

    @Test
    void theHarnessReportsAnExceptionThrownWhileRendering() {
        ApplicationAdapter broken = new ApplicationAdapter() {
            @Override
            public void render() {
                throw new IllegalStateException("boom");
            }
        };
        assertThatThrownBy(() -> HeadlessHarness.run(broken, 3))
                .isInstanceOf(AssertionError.class)
                .hasMessageContaining("boom");
    }
}
