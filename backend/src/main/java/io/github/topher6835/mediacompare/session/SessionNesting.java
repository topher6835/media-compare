package io.github.topher6835.mediacompare.session;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;

import io.github.topher6835.mediacompare.filesystem.HostFileSystems;

/** Creation and recursive removal need separation even from damaged or newer Sessions. */
final class SessionNesting {
    private SessionNesting() { }

    static final class UnsafeLocation extends IOException {
        UnsafeLocation() {
            super("A possible Session already contains this location. Choose a folder outside all Sessions.");
        }

        UnsafeLocation(Throwable cause) {
            super("Cannot rule out an enclosing Session. Choose a folder outside all Sessions "
                    + "and check access to ancestor folders and session.json files.", cause);
        }
    }

    static void checkParent(Path parent) throws IOException {
        // CLI targets may have missing ancestors. Resolve permitted aliases before walking upward.
        try {
            while (parent != null && Files.notExists(parent, LinkOption.NOFOLLOW_LINKS)) {
                parent = parent.getParent();
            }
            if (parent == null) throw new IOException("No existing parent");
            if (HostFileSystems.current().isWindows()) {
                var attributes = Files.readAttributes(parent, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                if (HostFileSystems.current().unsafeElement(parent, attributes)) {
                    throw new IOException("Unsafe Session parent");
                }
            }
            for (Path current = parent.toRealPath(); current != null; current = current.getParent()) {
                if (hasManifest(current, true)) throw new UnsafeLocation();
            }
        } catch (UnsafeLocation nested) {
            throw nested;
        } catch (IOException | SecurityException failure) {
            throw new UnsafeLocation(failure);
        }
    }

    static void checkCacheDirectory(Path directory) throws IOException {
        if (hasManifest(directory, false) || attributesIfPresent(directory.resolve("catalog.db")) != null) {
            throw new IOException("Possible nested Session in cache");
        }
    }

    private static boolean hasManifest(Path directory, boolean creating) throws IOException {
        Path manifest = directory.resolve("session.json");
        var attributes = attributesIfPresent(manifest);
        if (attributes == null) return false;
        // A sibling (or the new Session itself) may have this name. Keep deletion strict.
        if (attributes.isDirectory()) {
            if (!creating || HostFileSystems.current().unsafeElement(manifest, attributes)
                    || !Files.isReadable(manifest)) {
                throw new IOException("Cannot exclude Session evidence at a manifest directory");
            }
            return false;
        }
        var document = Session.readManifest(manifest);
        // Ignore unrelated JSON objects. Treat incomplete format evidence as ambiguous.
        return document == null || !document.isObject() || document.has("formatVersion")
                || "media-compare-session".equals(document.path("type").asString(""));
    }

    private static BasicFileAttributes attributesIfPresent(Path path) throws IOException {
        try {
            return Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        } catch (NoSuchFileException absent) {
            return null;
        }
    }
}
