package worldsim.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import worldsim.game.LaunchOptions;
import worldsim.game.WorldSimApp;

/** Opens the viewer window. */
public final class Main {

    private Main() {}

    public static void main(String[] args) {
        LaunchOptions options;
        try {
            options = LaunchOptions.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println("error: " + e.getMessage());
            System.err.println(LaunchOptions.usage());
            System.exit(2);
            return;
        }
        if (options.help()) {
            System.out.println(LaunchOptions.usage());
            return;
        }
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("WorldSim");
        config.setWindowedMode(1280, 800);
        config.useVsync(true);
        config.setForegroundFPS(60);
        new Lwjgl3Application(new WorldSimApp(options), config);
    }
}
