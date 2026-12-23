package musicsync;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EngineTest {
    @TempDir
    Path root;

    @Test
    void checkStopsWhenRequested() {
        assertDoesNotThrow(() -> Engine.check(() -> false));
        assertThrows(InterruptedIOException.class, () -> Engine.check(() -> true));
    }

    @Test
    void rootsAcceptsSeparateDirectoriesAndRejectsNestedDirectories() throws Exception {
        Path a = Files.createDirectory(root.resolve("a"));
        Path b = Files.createDirectory(root.resolve("b"));
        Files.createDirectory(a.resolve("child"));

        assertDoesNotThrow(() -> Engine.roots(a, b));
        assertThrows(IOException.class, () -> Engine.roots(a, a.resolve("child")));
    }

    @Test
    void walkFindsMatchingFilesAndDirectories() throws Exception {
        Path source = Files.createDirectory(root.resolve("walk"));
        Files.createDirectory(source.resolve("Artist"));
        Files.writeString(source.resolve("Artist/song.mp3"), "song");
        Files.writeString(source.resolve("Artist/notes.txt"), "notes");

        var entries = Engine.walk(source, Set.of("mp3"), () -> false);

        assertTrue(entries.containsKey(Path.of("Artist")));
        assertTrue(entries.containsKey(Path.of("Artist/song.mp3")));
        assertEquals(2, entries.size());
    }

    @Test
    void hashReturnsSha256Digest() throws Exception {
        Path file = root.resolve("hash.txt");
        Files.writeString(file, "music");

        byte[] expected = {
                (byte) 0x80, (byte) 0xf1, (byte) 0x89, (byte) 0x98,
                (byte) 0x4e, (byte) 0x5c, (byte) 0xa7, (byte) 0x02,
                (byte) 0x87, (byte) 0xd1, (byte) 0x33, (byte) 0x42,
                (byte) 0xf6, (byte) 0xda, (byte) 0xa0, (byte) 0xdb,
                (byte) 0x45, (byte) 0xcb, (byte) 0xa3, (byte) 0xc1,
                (byte) 0x31, (byte) 0xc4, (byte) 0xe4, (byte) 0x6d,
                (byte) 0xc8, (byte) 0x13, (byte) 0x60, (byte) 0xf3,
                (byte) 0xa4, (byte) 0xc4, (byte) 0xf6, (byte) 0x90
        };
        assertArrayEquals(expected, Engine.hash(file, () -> false));
    }

    @Test
    void scanReportsAbsentSameAndDifferentEntries() throws Exception {
        Path a = Files.createDirectory(root.resolve("scan-a"));
        Path b = Files.createDirectory(root.resolve("scan-b"));
        Files.createDirectories(a.resolve("Album"));
        Files.createDirectories(b.resolve("Album"));
        Path same = Path.of("Album/same.mp3");
        Path different = Path.of("Album/different.mp3");
        Files.writeString(a.resolve(same), "same");
        Files.writeString(b.resolve(same), "same");
        Files.writeString(a.resolve(different), "left");
        Files.writeString(b.resolve(different), "right");
        Files.writeString(a.resolve("Album/absent.mp3"), "absent");

        var result = Engine.scan(a, b, Set.of("mp3"), true, () -> false);

        assertEquals(Engine.Status.SAME, result.status().get(same));
        assertEquals(Engine.Status.DIFFERENT, result.status().get(different));
        assertEquals(Engine.Status.ABSENT, result.status().get(Path.of("Album/absent.mp3")));
    }

    @Test
    void safeAcceptsChildAndRejectsInvalidPaths() throws Exception {
        Path source = Files.createDirectory(root.resolve("safe"));
        Files.writeString(source.resolve("song.mp3"), "song");

        assertEquals(source.resolve("song.mp3").normalize(), Engine.safe(source, Path.of("song.mp3")));
        assertThrows(IOException.class, () -> Engine.safe(source, Path.of("../outside.mp3")));
        assertThrows(IOException.class, () -> Engine.safe(source, Path.of(".")));
    }

    @Test
    void copyCopiesFileAndPreservesItsTimestamp() throws Exception {
        Path a = Files.createDirectory(root.resolve("copy-a"));
        Path b = Files.createDirectory(root.resolve("copy-b"));
        Path source = a.resolve("Artist/Album");
        Files.createDirectories(source);
        Path file = source.resolve("song.mp3");
        Files.writeString(file, "music");
        FileTime timestamp = FileTime.fromMillis(1_700_000_000_000L);
        Files.setLastModifiedTime(file, timestamp);

        Engine.copy(a, b, Path.of("Artist/Album/song.mp3"), () -> false);

        assertEquals("music", Files.readString(b.resolve("Artist/Album/song.mp3")));
        assertEquals(timestamp, Files.getLastModifiedTime(b.resolve("Artist/Album/song.mp3")));
    }

    @Test
    void deleteRemovesDirectoryTree() throws Exception {
        Path a = Files.createDirectory(root.resolve("delete-a"));
        Path b = Files.createDirectory(root.resolve("delete-b"));
        Files.createDirectories(b.resolve("Artist/Album"));
        Files.writeString(b.resolve("Artist/Album/song.mp3"), "music");

        Engine.delete(a, b, Path.of("Artist"));

        assertTrue(Files.notExists(b.resolve("Artist")));
    }
}
