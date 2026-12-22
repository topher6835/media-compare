package io.github.topher6835.mediacompare.session;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import io.github.topher6835.mediacompare.MediaCompareApplication;
import io.github.topher6835.mediacompare.config.CatalogOwnership;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.io.TempDir;

class SessionTests {
    @TempDir Path directory;

    @Test
    void manifestNamedDirectoryAllowsSiblingsAndNormalCollisionHandling() throws Exception {
        Path folder = Files.createDirectory(directory.resolve("session.json"));
        Path contents = Files.writeString(folder.resolve("notes"), "keep");
        var service = new SessionCreationService();
        assertEquals("Family", service.create(directory, "Family").name());
        assertEquals("session.json (001)", service.create(directory, "session.json").name());
        assertEquals("keep", Files.readString(contents));
    }

    @Test
    void cliAllowsManifestNamedTargetAndMissingIntermediateButStillRejectsNesting() throws Exception {
        for (String path : new String[] {"session.json", "another/session.json/missing/Family", "case/SESSION.JSON"}) {
            Path target = directory.resolve(path);
            SessionCommand.run(new String[] {"session", "create", target.toString()});
            assertEquals(target.toRealPath(), Session.open(target).root());
            assertThrows(IOException.class, () -> Session.create(target.resolve("inner")));
            assertFalse(Files.exists(target.resolve("inner")));
        }
    }

    @Test
    void manifestNamedCacheDirectoryStillBlocksDeletionAndProtectsNestedContents() throws Exception {
        Session outer = Session.create(directory.resolve("outer"));
        Path marker = Files.createDirectories(outer.previewCacheRoot().resolve("session.json"));
        Path asset = Files.writeString(outer.previewCacheRoot().resolve("thumbnail"), "keep");
        assertThrows(IOException.class, () -> Session.delete(outer.root()));
        Session sibling = Session.create(directory.resolve("inner"));
        Path inner = Files.move(sibling.root(), marker.resolve("inner"));
        Files.writeString(inner.resolve("catalog.db"), "catalog");
        assertThrows(IOException.class, () -> Session.delete(outer.root()));
        assertEquals("catalog", Files.readString(Session.open(inner).catalogPath()));
        assertEquals("keep", Files.readString(asset));
        assertTrue(Files.exists(outer.manifestPath()));
    }

    @Test
    void manifestAppearingAfterDirectoryCreationStopsPublicationWithoutCleanupOrSuffixRetry() throws Exception {
        Session template = Session.create(directory.resolve("template"));
        Path parent = Files.createDirectory(directory.resolve("parent"));
        var service = new SessionCreationService((phase, child) -> {
            if (phase == SessionCreationService.Phase.BEFORE_MANIFEST) {
                Files.copy(template.manifestPath(), parent.resolve("session.json"));
            }
        });
        var failure = assertThrows(SessionCreationService.CreationFailure.class,
                () -> service.create(parent, "child"));
        assertTrue(failure.mutationAttempted());
        assertTrue(failure.directoryCreated());
        assertTrue(Files.isDirectory(parent.resolve("child")));
        assertFalse(Files.exists(parent.resolve("child/session.json")));
        assertFalse(Files.exists(parent.resolve("child (001)")));
    }

    @Test
    void linkedManifestCannotEstablishSeparation() throws Exception {
        Session outer = Session.create(directory.resolve("outer"));
        Path cache = Files.createDirectory(outer.root().resolve("cache"));
        Path other = Files.createDirectory(directory.resolve("other"));
        Path target = Files.writeString(directory.resolve("unrelated.json"), "{}");
        createLink(other.resolve("session.json"), target);
        createLink(cache.resolve("session.json"), target);
        assertThrows(IOException.class, () -> Session.create(other.resolve("new")));
        assertFalse(Files.exists(other.resolve("new")));
        assertThrows(IOException.class, () -> Session.delete(outer.root()));
        assertTrue(Files.exists(outer.manifestPath()));
        assertEquals("{}", Files.readString(target));

        Path parent = Files.createDirectory(directory.resolve("parent"));
        createLink(parent.resolve("session.json"), other);
        assertThrows(IOException.class, () -> new SessionCreationService().create(parent, "Family"));
        assertFalse(Files.exists(parent.resolve("Family")));
    }

    @Test
    void unrelatedJsonAllowsSiblingsButMalformedAndFutureManifestsBlockCreationAndDeletion() throws Exception {
        Files.writeString(directory.resolve("session.json"), "{\"app\":\"other\"}");
        Session outer = Session.create(directory.resolve("one"));
        Session sibling = new SessionCreationService().create(directory, "one").session();
        assertEquals("one (001)", sibling.root().getFileName().toString());
        Path cache = Files.createDirectory(outer.root().resolve("cache"));
        Path marker = cache.resolve("session.json");
        for (String evidence : new String[] {"{", "{\"type\":\"media-compare-session\",\"formatVersion\":2}"}) {
            Files.writeString(marker, evidence);
            assertThrows(IOException.class, () -> Session.delete(outer.root()));
            assertEquals(evidence, Files.readString(marker));
            assertTrue(Files.exists(outer.manifestPath()));
            Files.writeString(directory.resolve("session.json"), evidence);
            assertThrows(IOException.class, () -> Session.create(directory.resolve("missing/new")));
            assertFalse(Files.exists(directory.resolve("missing")));
        }
        Files.writeString(marker, "{\"app\":\"other\"}");
        Path catalog = Files.writeString(cache.resolve("catalog.db"), "orphan");
        assertThrows(IOException.class, () -> Session.delete(outer.root()));
        assertEquals("orphan", Files.readString(catalog));
        Files.delete(catalog);
        Session.delete(outer.root());
        assertFalse(Files.exists(outer.root()));
    }

    @Test
    void missingDescendantsThroughAliasCannotBypassEnclosingSession() throws Exception {
        Session outer = Session.create(directory.resolve("outer"));
        Path previews = Files.createDirectories(outer.previewCacheRoot());
        Path alias = directory.resolve("alias");
        createLink(alias, previews);
        assertThrows(IOException.class, () -> Session.create(alias.resolve("missing/new")));
        assertFalse(Files.exists(previews.resolve("missing")));
    }

    @Test
    void cliRejectsNestedTargetsBeforeCreatingAnything() throws Exception {
        Session outer = Session.create(directory.resolve("outer"));
        Path empty = Files.createDirectories(outer.previewCacheRoot().resolve("empty"));
        for (String target : new String[] {"direct", "missing/deep/session", "cache/previews/empty",
                "cache/previews/new", "catalog.db", "catalog.db.lock", "catalog.db-wal"}) {
            Path path = outer.root().resolve(target);
            assertThrows(IOException.class, () -> SessionCommand.run(
                    new String[] {"session", "create", path.toString()}), target);
            if (!path.equals(empty)) assertFalse(Files.exists(path));
        }
        assertFalse(Files.exists(outer.root().resolve("missing")));
        try (var entries = Files.list(empty)) { assertTrue(entries.findAny().isEmpty()); }
        assertEquals(outer.root(), Session.open(outer.root()).root());
    }

    @Test
    void cliRefusesOuterDeletionWithIdleNestedSession() throws Exception {
        verifyNestedDeletion(false);
    }

    @Test
    void cliRefusesOuterDeletionWithOwnedNestedSession() throws Exception {
        verifyNestedDeletion(true);
    }

    private void verifyNestedDeletion(boolean active) throws Exception {
        Session outer = Session.create(directory.resolve("outer"));
        Files.writeString(outer.catalogPath(), "outer catalog");
        Path previews = Files.createDirectories(outer.previewCacheRoot());
        Path asset = Files.writeString(previews.resolve("thumbnail"), "keep");
        Session sibling = Session.create(directory.resolve("inner"));
        Session inner = Session.open(Files.move(sibling.root(), previews.resolve("inner")));
        Files.writeString(inner.catalogPath(), "inner catalog");
        Path extra = Files.writeString(inner.root().resolve("extra"), "retained");
        try (var ownership = active ? CatalogOwnership.acquire(inner.catalogJdbcUrl()) : null) {
            IOException failure = assertThrows(IOException.class, () -> SessionCommand.run(
                    new String[] {"session", "delete", outer.root().toString()}));
            assertTrue(failure.getMessage().contains("nested Session"));
            assertEquals("outer catalog", Files.readString(Session.open(outer.root()).catalogPath()));
            assertEquals("inner catalog", Files.readString(Session.open(inner.root()).catalogPath()));
            assertEquals("keep", Files.readString(asset));
            assertEquals("retained", Files.readString(extra));
            if (active) assertTrue(Files.exists(ownership.lockPath()));
        }
    }

    @Test
    void createsMinimalManifestAndReopensWithoutCreatingCatalogOrCache() throws Exception {
        Path root = directory.resolve("a session");
        Session created = Session.create(root);
        assertEquals(root.toRealPath(), created.root());
        assertEquals(created.root().resolve("session.json"), created.manifestPath());
        assertEquals(created.root().resolve("catalog.db"), created.catalogPath());
        assertEquals(created.root().resolve("cache/previews"), created.previewCacheRoot());
        assertEquals("""
                {
                  "type": "media-compare-session",
                  "formatVersion": 1
                }
                """, Files.readString(created.manifestPath()));
        assertFalse(Files.exists(created.catalogPath()));
        assertFalse(Files.exists(created.previewCacheRoot()));
        assertEquals(created.catalogPath(), Session.open(root.resolve("../a session")).catalogPath());
        assertThrows(IOException.class, () -> Session.create(root));
    }

    @Test
    void cliStillCreatesMissingAncestorsAndAcceptsExistingEmptyDirectory() throws Exception {
        Path nested = directory.resolve("missing/ancestors/new Session");
        MediaCompareApplication.main(new String[] {"session", "create", nested.toString()});
        Path empty = Files.createDirectory(directory.resolve("empty"));
        MediaCompareApplication.main(new String[] {"session", "create", empty.toString()});
        assertEquals(Files.readString(nested.resolve("session.json")), Files.readString(empty.resolve("session.json")));
        assertEquals(empty.toRealPath(), Session.open(empty).root());
        assertFalse(Files.exists(empty.resolve("catalog.db")));
    }

    @Test
    void sharedInitializerNeverRecreatesDirectoryAndNeverOverwritesConcurrentManifest() throws Exception {
        Path missing = directory.resolve("not-created");
        assertThrows(IOException.class, () -> Session.initializeEmptyDirectory(missing, () -> { }));
        assertFalse(Files.exists(missing));

        Path root = Files.createDirectory(directory.resolve("concurrent"));
        int[] checks = { 0 };
        assertThrows(IOException.class, () -> Session.initializeEmptyDirectory(root, () -> {
            if (++checks[0] == 2) Files.writeString(root.resolve("session.json"), "keep concurrent file");
        }));
        assertEquals("keep concurrent file", Files.readString(root.resolve("session.json")));
    }

    @Test
    void refusesArbitraryNonemptyDirectoryAndInvalidRoots() throws Exception {
        Path root = directory.resolve("existing");
        Files.createDirectory(root);
        Files.writeString(root.resolve("other.txt"), "keep");
        assertThrows(IOException.class, () -> Session.create(root));
        assertEquals("keep", Files.readString(root.resolve("other.txt")));
        assertThrows(IOException.class, () -> Session.open(directory.resolve("missing")));
        assertThrows(IOException.class, () -> Session.open(root));
    }

    @Test
    void rejectsInvalidAndUnsupportedManifests() throws Exception {
        Path root = directory.resolve("session");
        Session.create(root);
        Path manifest = root.resolve("session.json");
        for (String invalid : new String[] {
                "{", "[]", "{}", "{\"type\":\"other\",\"formatVersion\":1}",
                "{\"type\":\"media-compare-session\",\"formatVersion\":2}",
                "{\"type\":\"media-compare-session\",\"formatVersion\":\"1\"}",
                "{\"type\":\"media-compare-session\",\"formatVersion\":1,\"id\":\"extra\"}",
                "{\"type\":\"media-compare-session\",\"formatVersion\":1,\"formatVersion\":1}" }) {
            Files.writeString(manifest, invalid);
            assertThrows(IOException.class, () -> Session.open(root), invalid);
            assertEquals(invalid, Files.readString(manifest));
        }
    }

    @Test
    void refusesLinkedSessionOwnedPaths() throws Exception {
        Path root = directory.resolve("session");
        Session.create(root);
        Path outside = directory.resolve("outside");
        Files.createDirectory(outside);
        createLink(root.resolve("cache"), outside);
        assertThrows(IOException.class, () -> Session.open(root));
        Files.delete(root.resolve("cache"));
        createLink(root.resolve("catalog.db"), outside.resolve("catalog.db"));
        assertThrows(IOException.class, () -> Session.open(root));
    }

    @Test
    void deletesUnusedSessionAndRecognizedCatalogCacheAndSqliteSidecars() throws Exception {
        Session session = Session.create(directory.resolve("disposable"));
        Files.writeString(session.catalogPath(), "catalog");
        for (String suffix : new String[] {"-wal", "-shm", "-journal"}) {
            Files.writeString(session.root().resolve("catalog.db" + suffix), "sidecar");
        }
        Path asset = session.previewCacheRoot().resolve("small-thumbnail/ab/asset.png");
        Files.createDirectories(asset.getParent());
        Files.writeString(asset, "preview");
        try (CatalogOwnership ignored = CatalogOwnership.acquire(session.catalogJdbcUrl())) {
            // Closing ownership leaves a stale .lock file, which is safe to remove later.
        }
        Session.delete(session.root());
        assertFalse(Files.exists(session.root()));
    }

    @Test
    void activeCatalogOwnershipBlocksDeletionWithoutChangingSession() throws Exception {
        Session session = Session.create(directory.resolve("active"));
        try (CatalogOwnership ignored = CatalogOwnership.acquire(session.catalogJdbcUrl())) {
            assertThrows(IllegalStateException.class, () -> Session.delete(session.root()));
            assertTrue(Files.exists(session.manifestPath()));
            assertTrue(Files.exists(session.root().resolve("catalog.db.lock")));
        }
        Session.delete(session.root());
        assertFalse(Files.exists(session.root()));
    }

    @Test
    void unknownRootEntriesSurviveAndPreventFolderRemoval() throws Exception {
        Session session = Session.create(directory.resolve("with-user-file"));
        Path unknown = session.root().resolve("notes.txt");
        Files.writeString(unknown, "keep");
        assertThrows(java.nio.file.DirectoryNotEmptyException.class, () -> Session.delete(session.root()));
        assertEquals("keep", Files.readString(unknown));
        assertFalse(Files.exists(session.manifestPath()));
        assertFalse(Files.exists(session.root().resolve("catalog.db.lock")));
    }

    @Test
    void rejectsLinkedCacheEntriesAndNeverTouchesTheirTargets() throws Exception {
        Session session = Session.create(directory.resolve("linked-cache"));
        Path outside = directory.resolve("external-media");
        Files.createDirectory(outside);
        Path media = outside.resolve("photo.jpg");
        Files.writeString(media, "original");
        Path cache = session.root().resolve("cache");
        Files.createDirectory(cache);
        createLink(cache.resolve("external"), outside);
        assertThrows(IOException.class, () -> Session.delete(session.root()));
        assertEquals("original", Files.readString(media));
        assertTrue(Files.isSymbolicLink(cache.resolve("external")));
        assertTrue(Files.exists(session.manifestPath()));
    }

    @Test
    void rejectsNonSessionsAndLinkedOwnedFiles() throws Exception {
        Path arbitrary = directory.resolve("arbitrary");
        Files.createDirectory(arbitrary);
        Files.writeString(arbitrary.resolve("photo.jpg"), "original");
        assertThrows(IOException.class, () -> Session.delete(arbitrary));
        assertEquals("original", Files.readString(arbitrary.resolve("photo.jpg")));

        Session session = Session.create(directory.resolve("linked-catalog"));
        Path outside = directory.resolve("outside.db");
        Files.writeString(outside, "keep");
        createLink(session.catalogPath(), outside);
        assertThrows(IOException.class, () -> Session.delete(session.root()));
        assertEquals("keep", Files.readString(outside));
        assertTrue(Files.isSymbolicLink(session.catalogPath()));
    }

    @Test
    void lifecycleCommandsExitWithoutStartingSpring() throws Exception {
        Path root = directory.resolve("from-command");
        MediaCompareApplication.main(new String[] {"session", "create", root.toString()});
        assertEquals(Session.open(root).catalogPath(), root.toRealPath().resolve("catalog.db"));
        assertFalse(Files.exists(root.resolve("catalog.db")));
        MediaCompareApplication.main(new String[] {"session", "delete", root.toString()});
        assertFalse(Files.exists(root));
        assertThrows(IllegalArgumentException.class,
                () -> MediaCompareApplication.main(new String[] {"session", "create"}));
    }

    private static void createLink(Path link, Path target) {
        try {
            Files.createSymbolicLink(link, target);
        } catch (IOException | UnsupportedOperationException | SecurityException exception) {
            Assumptions.assumeTrue(false, "Host cannot create symbolic-link test fixtures: " + exception);
        }
    }
}
