package musicsync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class EngineIntegrationTest {
    @TempDir
    Path root;

    @Test
    void engineOperations() throws Exception {
        Path a = Files.createDirectory(root.resolve("a"));
        Path b = Files.createDirectory(root.resolve("b"));

        Files.createDirectories(a.resolve("Artist/Album"));
        Path p = Path.of("Artist/Album/01.mp3");
        Files.writeString(a.resolve(p), "abc");
        var s = Engine.scan(a, b, Set.of("mp3"), true, () -> false);
        assertEquals(Engine.Status.ABSENT, s.status().get(p));

        Engine.copy(a, b, p, () -> false);
        s = Engine.scan(a, b, Set.of("mp3"), true, () -> false);
        assertEquals(Engine.Status.SAME, s.status().get(Path.of("Artist")));

        Files.writeString(b.resolve(p), "xyz");
        s = Engine.scan(a, b, Set.of("mp3"), true, () -> false);
        assertEquals(Engine.Status.DIFFERENT, s.status().get(p));
        assertEquals(Engine.Status.DIFFERENT, s.status().get(Path.of("Artist")));

        Engine.copy(a, b, p, () -> false);
        Files.writeString(b.resolve("Artist/extra.mp3"), "extra");
        s = Engine.scan(a, b, Set.of("mp3"), true, () -> false);
        assertEquals(Engine.Status.DIFFERENT, s.status().get(Path.of("Artist")));

        Engine.delete(a, b, Path.of("Artist"));
        assertTrue(Files.exists(a.resolve(p)));
        assertFalse(Files.exists(b.resolve(p)));
    }
}
