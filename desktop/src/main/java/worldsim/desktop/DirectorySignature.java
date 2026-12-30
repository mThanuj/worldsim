package worldsim.desktop;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * A fingerprint of every file under some directories: path, size and modification time. When any
 * file is added, removed or rewritten the fingerprint changes. Comparing fingerprints by polling is
 * simple and works the same on macOS and Windows, where the JDK's file watcher is slow or coarse.
 */
public final class DirectorySignature {

    private DirectorySignature() {}

    /** The fingerprint of the directories; directories that do not exist count as empty. */
    public static long of(List<Path> roots) {
        long hash = 1125899906842597L;
        for (Path root : roots) {
            if (!Files.isDirectory(root)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(root)) {
                for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile).sorted()::iterator) {
                    hash = 31 * hash + file.toString().hashCode();
                    try {
                        hash = 31 * hash + Files.size(file);
                        hash = 31 * hash + Files.getLastModifiedTime(file).toMillis();
                    } catch (IOException e) {
                        hash = 31 * hash + 1; // the file vanished while we looked: that is a change too
                    }
                }
            } catch (IOException e) {
                hash = 31 * hash + 2;
            }
        }
        return hash;
    }
}
