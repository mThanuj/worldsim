package worldsim.desktop;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DirectorySignatureTest {

    @Test
    void anUnchangedDirectoryHasAStableSignatureAndMissingDirectoriesCountAsEmpty(@TempDir Path dir) throws IOException {
        Files.writeString(dir.resolve("A.class"), "a");
        List<Path> roots = List.of(dir, dir.resolve("missing"));
        assertThat(DirectorySignature.of(roots)).isEqualTo(DirectorySignature.of(roots));
        assertThat(DirectorySignature.of(List.of(dir.resolve("missing")))).isEqualTo(DirectorySignature.of(List.of()));
    }

    @Test
    void addingAFileChangesTheSignatureEvenInASubdirectory(@TempDir Path dir) throws IOException {
        Files.createDirectories(dir.resolve("pkg"));
        long before = DirectorySignature.of(List.of(dir));
        Files.writeString(dir.resolve("pkg").resolve("B.class"), "b");
        assertThat(DirectorySignature.of(List.of(dir))).isNotEqualTo(before);
    }

    @Test
    void rewritingAFileChangesTheSignature(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("A.class");
        Files.writeString(file, "one");
        long before = DirectorySignature.of(List.of(dir));
        Files.writeString(file, "three");
        assertThat(DirectorySignature.of(List.of(dir))).isNotEqualTo(before);
    }

    @Test
    void touchingAFileWithoutChangingItsSizeStillChangesTheSignature(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("A.class");
        Files.writeString(file, "same");
        Files.setLastModifiedTime(file, FileTime.fromMillis(1_000_000));
        long before = DirectorySignature.of(List.of(dir));
        Files.setLastModifiedTime(file, FileTime.fromMillis(2_000_000));
        assertThat(DirectorySignature.of(List.of(dir))).isNotEqualTo(before);
    }

    @Test
    void removingAFileChangesTheSignature(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("A.class");
        Files.writeString(file, "a");
        long before = DirectorySignature.of(List.of(dir));
        Files.delete(file);
        assertThat(DirectorySignature.of(List.of(dir))).isNotEqualTo(before);
    }

    @Test
    void aSingleFileCanBeWatchedAndChangesWhenItIsRewritten(@TempDir Path dir) throws IOException {
        Path file = dir.resolve("dev.properties");
        Files.writeString(file, "seed=1\n");
        Files.setLastModifiedTime(file, FileTime.fromMillis(1_000_000));
        long before = DirectorySignature.of(List.of(file));
        assertThat(DirectorySignature.of(List.of(file))).isEqualTo(before);
        assertThat(before).isNotEqualTo(DirectorySignature.of(List.of(dir.resolve("missing.properties"))));
        Files.writeString(file, "seed=2\n");
        Files.setLastModifiedTime(file, FileTime.fromMillis(2_000_000));
        assertThat(DirectorySignature.of(List.of(file))).isNotEqualTo(before);
    }
}
