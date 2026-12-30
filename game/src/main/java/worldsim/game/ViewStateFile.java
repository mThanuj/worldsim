package worldsim.game;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.Properties;

/** Saving and loading a {@link ViewState} as a properties file. */
public final class ViewStateFile {

    private ViewStateFile() {}

    /** Writes the state by writing a temporary file next to the target and moving it into place. */
    public static void save(Path file, ViewState state) throws IOException {
        Path parent = file.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        Path temporary = Files.createTempFile(parent, "view-state", ".tmp");
        try (OutputStream out = Files.newOutputStream(temporary)) {
            state.toProperties().store(out, "WorldSim view state");
        }
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
    }

    /** Reads the state; empty if the file is missing, unreadable or not a valid state. Never throws. */
    public static Optional<ViewState> load(Path file) {
        if (!Files.isRegularFile(file)) {
            return Optional.empty();
        }
        Properties properties = new Properties();
        try (InputStream in = Files.newInputStream(file)) {
            properties.load(in);
        } catch (IOException | IllegalArgumentException e) {
            return Optional.empty();
        }
        return ViewState.fromProperties(properties);
    }
}
