package musicsync;


import java.nio.file.*;
import java.util.*;

public class EngineTest {
    public static void main(String[] args) throws Exception {
        Path root = Files.createTempDirectory("music-test"), a = Files.createDirectory(root.resolve("a")),
                b = Files.createDirectory(root.resolve("b"));
        try {
            Files.createDirectories(a.resolve("Artist/Album"));
            Path p = Path.of("Artist/Album/01.mp3");
            Files.writeString(a.resolve(p), "abc");
            var s = Engine.scan(a, b, Set.of("mp3"), true, () -> false);
            assert s.status().get(p) == Engine.Status.ABSENT;
            Engine.copy(a, b, p, () -> false);
            s = Engine.scan(a, b, Set.of("mp3"), true, () -> false);
            assert s.status().get(Path.of("Artist")) == Engine.Status.SAME;
            Files.writeString(b.resolve(p), "xyz");
            s = Engine.scan(a, b, Set.of("mp3"), true, () -> false);
            assert s.status().get(p) == Engine.Status.DIFFERENT;
            assert s.status().get(Path.of("Artist")) == Engine.Status.DIFFERENT;
            Engine.copy(a, b, p, () -> false);
            Files.writeString(b.resolve("Artist/extra.mp3"), "extra");
            s = Engine.scan(a, b, Set.of("mp3"), true, () -> false);
            assert s.status().get(Path.of("Artist")) == Engine.Status.DIFFERENT;
            Engine.delete(a, b, Path.of("Artist"));
            assert Files.exists(a.resolve(p));
            assert !Files.exists(b.resolve(p));
            System.out.println("EngineTest OK");
        } finally {
            try (var stream = Files.walk(root)) {
                for (Path p : stream.sorted(Comparator.reverseOrder()).toList())
                    Files.deleteIfExists(p);
            }
        }
    }
}
