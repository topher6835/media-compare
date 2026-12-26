package io.github.topher6835.mediacompare;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.transaction.annotation.Transactional;

import io.github.topher6835.mediacompare.catalog.CatalogRepository;
import io.github.topher6835.mediacompare.catalog.ContentAssignmentCandidate;
import io.github.topher6835.mediacompare.catalog.ContentAssignmentWriter;
import io.github.topher6835.mediacompare.catalog.CurrentMembershipAuthority;
import io.github.topher6835.mediacompare.catalog.Source;
import io.github.topher6835.mediacompare.catalog.SourcePreparationService;
import io.github.topher6835.mediacompare.catalog.SourceService;
import io.github.topher6835.mediacompare.config.CatalogOwnership;
import io.github.topher6835.mediacompare.filesystem.CheckoutTempDirFactory;
import io.github.topher6835.mediacompare.scan.IndexingRunReadService;
import io.github.topher6835.mediacompare.scan.Version2IndexingStartup;

/** A stale candidate is skipped without blocking later trusted candidates. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({IndexingRunApiTests.Hooks.class, AssignmentRollbackChecks.StaleWriterConfiguration.class})
@EnabledOnOs(OS.MAC)
class ContentAssignmentStaleServiceTests extends AssignmentRollbackChecks {}

@SpringBootTest
@AutoConfigureMockMvc
@EnabledOnOs(OS.WINDOWS)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
@Import({WindowsAssignmentRollbackTests.ExecutorConfiguration.class, AssignmentRollbackChecks.StaleWriterConfiguration.class})
class WindowsAssignmentRollbackTests extends AssignmentRollbackChecks {
    @TempDir(factory = CheckoutTempDirFactory.class) Path ntfs;
    @Autowired SourceService sources;
    @Autowired SourcePreparationService preparation;

    @Override
    Source source(String name) throws Exception {
        var source = sources.register(name, Files.createDirectory(ntfs.resolve(name)).toString());
        preparation.prepare(source.id());
        return source;
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ExecutorConfiguration {
        @Bean @Primary IndexingRunApiTests.ControlledExecutor controlledExecutor(
                CatalogOwnership ownership, Version2IndexingStartup startup, JdbcTemplate jdbc) {
            return new IndexingRunApiTests.ControlledExecutor(ownership, startup, jdbc);
        }
    }
}

abstract class AssignmentRollbackChecks extends V3ApiTestBase {
    @Autowired IndexingRunReadService reads;
    @Autowired FaultInjectingWriter writer;

    @Test
    void staleCandidateDoesNotBlockLaterAssignment() throws Exception {
        var source = source("stale-assignment");
        Path root = Path.of(source.rootPath());
        Files.writeString(root.resolve("a.txt"), "a");
        Files.writeString(root.resolve("b.txt"), "b");
        Files.writeString(root.resolve("c.txt"), "c");
        writer.inject(Fault.STALE, 2);

        var run = completed(source);

        assertEquals(3, count("file_entry"));
        assertEquals(2, count("content_record"));
        var result = reads.require(run.scanRun().id()).assignmentResult();
        assertEquals(2, result.assignedCount());
        assertEquals(1, result.skippedCount());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM file_entry WHERE current_content_id IS NULL", Long.class));
        completed(source);
        assertEquals(3, count("content_record"));
    }

    @Test
    void authorityMismatchFailsTheStageAndRollsBackEarlierRows() throws Exception {
        var source = source("authority-mismatch");
        Path root = Path.of(source.rootPath());
        Files.writeString(root.resolve("a.txt"), "a");
        Files.writeString(root.resolve("b.txt"), "b");
        writer.inject(Fault.AUTHORITY, 2);

        var run = completed(source);

        assertEquals("FAILED", reads.require(run.scanRun().id()).job().status());
        assertEquals(2, count("file_entry"));
        assertEquals(0, count("content_record"));
    }

    @Test
    void interruptionRollsBackOnlyUnfinishedBatchAndRescanFillsGaps() throws Exception {
        var source = source("interrupted-assignment");
        for (int i = 0; i < 12; i++) {
            Files.writeString(Path.of(source.rootPath()).resolve(i + ".txt"), "file " + i);
        }
        writer.inject(Fault.INTERRUPT, 12);
        var run = completed(source);

        assertEquals(10, count("content_record"));
        assertEquals(10, jdbc.queryForObject("SELECT COUNT(DISTINCT current_content_id) FROM file_entry", Long.class));
        var stopped = reads.require(run.scanRun().id()).job();
        assertEquals("FAILED", stopped.status());
        assertEquals("Execution interrupted", stopped.errorMessage());
        completed(source);
        assertEquals(12, count("content_record"));
        assertEquals(12, count("content_hash"));
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class StaleWriterConfiguration {
        @Bean @Primary FaultInjectingWriter staleWriter(CatalogRepository catalog, CurrentMembershipAuthority authority) {
            return new FaultInjectingWriter(catalog, authority);
        }
    }

    enum Fault { STALE, AUTHORITY, INTERRUPT }

    static class FaultInjectingWriter extends ContentAssignmentWriter {
        private Fault fault;
        private int remaining;

        FaultInjectingWriter(CatalogRepository catalog, CurrentMembershipAuthority authority) {
            super(catalog, authority);
        }

        void inject(Fault fault, int position) {
            this.fault = fault;
            remaining = position;
        }

        @Override @Transactional
        public void assign(ContentAssignmentCandidate candidate, long createdAtMs) {
            if (remaining == 0 || --remaining > 0) {
                super.assign(candidate, createdAtMs);
                return;
            }
            if (fault == Fault.INTERRUPT) {
                super.assign(candidate, createdAtMs);
                Thread.currentThread().interrupt();
                return;
            }
            // Exercise the real authority and conditional attachment checks.
            var changed = new ContentAssignmentCandidate(
                    candidate.fileEntryId(), candidate.membershipId(), candidate.sourceId(), candidate.contextId(),
                    candidate.sourceLocationRevision() + (fault == Fault.AUTHORITY ? 1 : 0),
                    candidate.contextRevision(), candidate.membershipRevision(),
                    candidate.observationRevision() + (fault == Fault.STALE ? 1 : 0), candidate.sizeBytes());
            super.assign(changed, createdAtMs);
        }
    }
}
