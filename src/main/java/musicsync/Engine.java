package musicsync;

import java.nio.file.*;
import java.nio.file.attribute.*;
import java.io.*;
import java.security.*;
import java.util.*;
import java.util.function.*;

public final class Engine {
    public enum Status {
        SAME, DIFFERENT, ABSENT
    }

    public record Entry(Path relative, boolean directory, long size, long time) {
    }

    public record Scan(Map<Path, Entry> left, Map<Path, Entry> right, Map<Path, Status> status) {
    }

    static void check(BooleanSupplier stop) throws IOException {
        if (stop.getAsBoolean())
            throw new InterruptedIOException("Annulé");
    }

    public static void roots(Path a, Path b) throws IOException {
        a = a.toRealPath();
        b = b.toRealPath();
        if (a.startsWith(b) || b.startsWith(a))
            throw new IOException("Dossiers identiques ou imbriqués");
    }

    static Map<Path, Entry> walk(Path root, Set<String> ext, BooleanSupplier stop) throws IOException {
        Map<Path, Entry> m = new LinkedHashMap<>();
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            public FileVisitResult preVisitDirectory(Path p, BasicFileAttributes a) throws IOException {
                check(stop);
                if (!p.equals(root)) {
                    if (a.isOther() || Files.isSymbolicLink(p))
                        return FileVisitResult.SKIP_SUBTREE;
                    Path r = root.relativize(p);
                    m.put(r, new Entry(r, true, 0, 0));
                }
                return FileVisitResult.CONTINUE;
            }

            public FileVisitResult visitFile(Path p, BasicFileAttributes a) throws IOException {
                check(stop);
                String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                if (a.isRegularFile() && (ext.contains("*") || ext.stream().anyMatch(x -> n.endsWith("." + x)))) {
                    Path r = root.relativize(p);
                    m.put(r, new Entry(r, false, a.size(), a.lastModifiedTime().toMillis()));
                }
                return FileVisitResult.CONTINUE;
            }
        });
        return m;
    }

    static byte[] hash(Path p, BooleanSupplier stop) throws IOException {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            try (InputStream in = Files.newInputStream(p)) {
                byte[] buf = new byte[262144];
                int n;
                while ((n = in.read(buf)) != -1) {
                    check(stop);
                    d.update(buf, 0, n);
                }
            }
            return d.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    public static Scan scan(Path a, Path b, Set<String> ext, boolean deep, BooleanSupplier stop) throws IOException {
        roots(a, b);
        var l = walk(a, ext, stop);
        var r = walk(b, ext, stop);
        Map<Path, Status> s = new HashMap<>();
        for (var e : l.values()) {
            check(stop);
            var f = r.get(e.relative());
            Status t = Status.ABSENT;
            if (f != null) {
                t = Status.DIFFERENT;
                if (e.directory() == f.directory() && (e.directory() || e.size() == f.size() && (deep
                        ? Arrays.equals(hash(a.resolve(e.relative()), stop), hash(b.resolve(e.relative()), stop))
                        : Math.abs(e.time() - f.time()) <= 2000)))
                    t = Status.SAME;
            }
            s.put(e.relative(), t);
        }
        for (Path p : r.keySet())
            if (!l.containsKey(p))
                for (Path q = p.getParent(); q != null; q = q.getParent())
                    if (s.get(q) == Status.SAME)
                        s.put(q, Status.DIFFERENT);
        var paths = new ArrayList<>(l.keySet());
        paths.sort(Comparator.comparingInt(Path::getNameCount).reversed());
        for (Path p : paths) {
            Path q = p.getParent();
            if (q != null && s.get(p) != Status.SAME && s.get(q) == Status.SAME)
                s.put(q, Status.DIFFERENT);
        }
        return new Scan(l, r, s);
    }

    static Path safe(Path root, Path rel) throws IOException {
        Path p = root.resolve(rel).normalize();
        if (!p.startsWith(root) || p.equals(root))
            throw new IOException("Chemin interdit");
        for (Path q = p; q != null && !q.equals(root); q = q.getParent())
            if (Files.exists(q, LinkOption.NOFOLLOW_LINKS)
                    && (Files.isSymbolicLink(q) || !q.toRealPath().startsWith(root.toRealPath())))
                throw new IOException("Lien interdit: " + q);
        return p;
    }

    public static void copy(Path a, Path b, Path rel, BooleanSupplier stop) throws IOException {
        roots(a, b);
        Path src = safe(a, rel), dst = safe(b, rel);
        Files.createDirectories(dst.getParent());
        Path tmp = Files.createTempFile(dst.getParent(), ".musicsync-", ".tmp");
        try {
            try (var in = Files.newInputStream(src); var out = Files.newOutputStream(tmp)) {
                byte[] buf = new byte[262144];
                int n;
                while ((n = in.read(buf)) != -1) {
                    check(stop);
                    out.write(buf, 0, n);
                }
            }
            if (!Arrays.equals(hash(src, stop), hash(tmp, stop)))
                throw new IOException("Vérification échouée: " + rel);
            Files.setLastModifiedTime(tmp, Files.getLastModifiedTime(src));
            check(stop);
            try {
                Files.move(tmp, dst, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, dst, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    public static void delete(Path a, Path b, Path rel) throws IOException {
        roots(a, b);
        Path p = safe(b, rel);
        Files.walkFileTree(p, new SimpleFileVisitor<Path>() {
            public FileVisitResult visitFile(Path f, BasicFileAttributes x) throws IOException {
                Files.delete(f);
                return FileVisitResult.CONTINUE;
            }

            public FileVisitResult postVisitDirectory(Path d, IOException e) throws IOException {
                if (e != null)
                    throw e;
                Files.delete(d);
                return FileVisitResult.CONTINUE;
            }
        });
    }
}
