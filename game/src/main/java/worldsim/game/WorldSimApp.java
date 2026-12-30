package worldsim.game;

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.utils.ScreenUtils;

/** The viewer application. For now it only clears the window; later tasks add the map and panels. */
public final class WorldSimApp extends ApplicationAdapter {

    private final LaunchOptions options;

    public WorldSimApp(LaunchOptions options) {
        this.options = options;
    }

    public LaunchOptions options() {
        return options;
    }

    @Override
    public void render() {
        ScreenUtils.clear(0.08f, 0.10f, 0.16f, 1f);
    }
}
