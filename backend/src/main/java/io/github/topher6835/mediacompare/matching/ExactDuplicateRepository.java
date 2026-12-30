package io.github.topher6835.mediacompare.matching;

import io.github.topher6835.mediacompare.catalog.FileCategory;
import io.github.topher6835.mediacompare.catalog.HostPathProjection;
import io.github.topher6835.mediacompare.catalog.PersistedPhysicalActions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.Map;
import java.util.HashMap;
import io.github.topher6835.mediacompare.library.ExactSetReference;
import io.github.topher6835.mediacompare.analysis.ImageIoMediaMetadataDefinition;

import io.github.topher6835.mediacompare.analysis.Sha256AnalysisDefinition;

import org.sqlite.Function;
import org.sqlite.SQLiteConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class ExactDuplicateRepository {

    private static final String COMPLETED_STATUS = "COMPLETED";

    private static final String EXACT_HASH_MEMBERS_CTE = """
            WITH exact_members AS (
                SELECT content_hash.digest_hex,
                       analysis_record.content_record_id,
                       content_record.size_bytes
                FROM content_hash
                JOIN analysis_record ON analysis_record.id = content_hash.analysis_record_id
                JOIN content_record ON content_record.id = analysis_record.content_record_id
                WHERE analysis_record.status = ?
                  AND analysis_record.analysis_type = ?
                  AND analysis_record.analyzer_id = ?
                  AND analysis_record.analyzer_version = ?
                  AND analysis_record.configuration_version = ?
                  AND analysis_record.configuration_hash = ?
                  AND analysis_record.configuration_json = ?
                  AND content_hash.algorithm = ?
                  AND length(content_hash.digest_hex) = 64
                  AND content_hash.digest_hex NOT GLOB '*[^0-9a-f]*'
            )
            """;

    private static final String EXACT_MEMBERS_CTE = EXACT_HASH_MEMBERS_CTE + """
            , physical_entries AS (
                SELECT file_entry.id, file_entry.current_content_id, file_entry.extension_key,
                       CASE WHEN EXISTS (
                           SELECT 1 FROM source_membership AS membership
                           WHERE membership.file_entry_id = file_entry.id
                             AND membership.applicability_status = 'ACTIVE'
                             AND membership.presence_status = 'PRESENT'
                       ) THEN 'PRESENT' ELSE 'MISSING' END AS presence_status
                FROM file_entry
                WHERE EXISTS (
                    SELECT 1 FROM source_membership AS membership
                    WHERE membership.file_entry_id = file_entry.id
                      AND membership.applicability_status = 'ACTIVE'
                )
            )
            """;

    private final JdbcTemplate jdbcTemplate;

    public ExactDuplicateRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** Shared fail-closed checks for exact duplicate reads and the transient graph projection. */
    public void validateIntegrity() {
        OptionalLong invalidArtifactId = findFirstInvalidCompletedExactArtifactId();
        if (invalidArtifactId.isPresent()) {
            throw new ExactDuplicateIntegrityException(
                    "Completed exact AnalysisRecord " + invalidArtifactId.getAsLong() + " is invalid");
        }
        findFirstSizeMismatchedDigest().ifPresent(digest -> {
            throw new ExactDuplicateIntegrityException(
                    "ContentRecords in exact digest group " + digest + " disagree on size");
        });
    }

    public OptionalLong findFirstInvalidCompletedExactArtifactId() {
        List<Long> ids = jdbcTemplate.query("""
                SELECT analysis_record.id
                FROM analysis_record
                LEFT JOIN content_hash ON content_hash.analysis_record_id = analysis_record.id
                WHERE analysis_record.status = ?
                  AND analysis_record.analysis_type = ?
                  AND analysis_record.analyzer_id = ?
                  AND analysis_record.analyzer_version = ?
                  AND analysis_record.configuration_version = ?
                  AND analysis_record.configuration_hash = ?
                  AND (
                      analysis_record.configuration_json <> ?
                      OR content_hash.analysis_record_id IS NULL
                      OR content_hash.algorithm <> ?
                      OR length(content_hash.digest_hex) <> 64
                      OR content_hash.digest_hex GLOB '*[^0-9a-f]*'
                  )
                ORDER BY analysis_record.id
                LIMIT 1
                """, (resultSet, rowNumber) -> resultSet.getLong("id"), exactDefinitionParameters());
        return ids.isEmpty() ? OptionalLong.empty() : OptionalLong.of(ids.getFirst());
    }

    public Optional<String> findFirstSizeMismatchedDigest() {
        return jdbcTemplate.query(EXACT_HASH_MEMBERS_CTE + """
                SELECT digest_hex
                FROM exact_members
                GROUP BY digest_hex
                HAVING COUNT(DISTINCT content_record_id) >= 2
                   AND MIN(size_bytes) <> MAX(size_bytes)
                ORDER BY digest_hex
                LIMIT 1
                """, (resultSet, rowNumber) -> resultSet.getString("digest_hex"),
                exactDefinitionParameters()).stream().findFirst();
    }

    /**
     * After integrity validation, emit N-1 star edges per digest in digest/anchor/member order.
     * All grouping happens in SQL; physical occurrences and durable relationships are irrelevant.
     */
    List<ExactHashRelationshipEdge> findExactRelationshipEdges() {
        return jdbcTemplate.query(EXACT_HASH_MEMBERS_CTE + """
                , distinct_members AS (
                    SELECT DISTINCT digest_hex, content_record_id FROM exact_members
                ), anchored_members AS (
                    SELECT digest_hex, content_record_id,
                           MIN(content_record_id) OVER (PARTITION BY digest_hex) AS anchor_id
                    FROM distinct_members
                )
                SELECT anchor_id, content_record_id
                FROM anchored_members
                WHERE content_record_id > anchor_id
                ORDER BY digest_hex, anchor_id, content_record_id
                """, (resultSet, rowNumber) -> new ExactHashRelationshipEdge(
                        resultSet.getLong("anchor_id"), resultSet.getLong("content_record_id")),
                exactDefinitionParameters());
    }

    public List<ExactDuplicateGroupCounts> findGroupCounts(
            String afterDigestHex, int limit, ExactDuplicateFilter filter) {
        List<Object> parameters = new ArrayList<>(List.of(exactDefinitionParameters()));
        String matching = filter.hasPathFilter() ? matchingEntries(filter, parameters) : "";
        String pathClause = filter.hasPathFilter() ? " AND digest_hex IN (SELECT digest_hex FROM matching_entries)" : "";
        String presenceClause = filter.presentOnly() ? """
                AND digest_hex IN (
                    SELECT member.digest_hex FROM exact_members member
                    JOIN physical_entries entry ON entry.current_content_id = member.content_record_id
                    WHERE entry.presence_status = 'PRESENT'
                    GROUP BY member.digest_hex HAVING COUNT(DISTINCT entry.id) >= 2
                )
                """ : "";
        String sql = EXACT_MEMBERS_CTE + matching + """
                , eligible_groups AS (
                    SELECT digest_hex,
                           MIN(size_bytes) AS size_bytes,
                           COUNT(DISTINCT content_record_id) AS content_record_count
                    FROM exact_members
                    GROUP BY digest_hex
                    HAVING COUNT(DISTINCT content_record_id) >= 2
                )
                , selected_groups AS (
                    SELECT *
                    FROM eligible_groups
                    WHERE digest_hex > ? %s %s
                    ORDER BY digest_hex
                    LIMIT ?
                )
                SELECT selected_groups.digest_hex,
                       selected_groups.size_bytes,
                       selected_groups.content_record_count,
                       COALESCE(SUM(CASE WHEN file_entry.presence_status = 'PRESENT' THEN 1 ELSE 0 END), 0)
                           AS present_occurrence_count,
                       COALESCE(SUM(CASE WHEN file_entry.presence_status = 'MISSING' THEN 1 ELSE 0 END), 0)
                           AS missing_occurrence_count,
                       (SELECT COUNT(DISTINCT membership.source_id)
                        FROM exact_members AS source_member
                        JOIN file_entry AS source_entry
                          ON source_entry.current_content_id = source_member.content_record_id
                        JOIN source_membership AS membership
                          ON membership.file_entry_id = source_entry.id
                        WHERE source_member.digest_hex = selected_groups.digest_hex
                          AND membership.applicability_status = 'ACTIVE') AS source_count
                FROM selected_groups
                JOIN exact_members ON exact_members.digest_hex = selected_groups.digest_hex
                LEFT JOIN physical_entries AS file_entry
                  ON file_entry.current_content_id = exact_members.content_record_id
                GROUP BY selected_groups.digest_hex,
                         selected_groups.size_bytes,
                         selected_groups.content_record_count
                ORDER BY selected_groups.digest_hex
                """.formatted(pathClause, presenceClause);

        parameters.add(afterDigestHex);
        parameters.add(limit);
        return filteredQuery(sql, parameters, filter, (resultSet, rowNumber) -> mapGroupCounts(resultSet));
    }

    // A single active Source path must satisfy all criteria. Count each physical file once.
    private static String matchingEntries(ExactDuplicateFilter filter, List<Object> parameters) {
        String conditions = "";
        if (filter.hasTypeFilter()) {
            conditions += " AND entry.extension_key IN (" + placeholders(filter.effectiveExtensionKeys().size()) + ")";
            parameters.addAll(sorted(filter.effectiveExtensionKeys()));
        }
        if (!filter.sourceIds().isEmpty()) {
            conditions += " AND route.source_id IN (" + placeholders(filter.sourceIds().size()) + ")";
            parameters.addAll(filter.sourceIds());
        }
        if (!filter.query().isEmpty()) {
            conditions += " AND path_contains(route.relative_path, ?)";
            parameters.add(filter.query());
        }
        return """
                , matching_entries AS (
                    SELECT member.digest_hex, entry.id, entry.extension_key
                    FROM exact_members member
                    JOIN physical_entries entry ON entry.current_content_id = member.content_record_id
                    WHERE EXISTS (
                        SELECT 1 FROM source_membership route
                        WHERE route.file_entry_id = entry.id AND route.applicability_status = 'ACTIVE' %s
                    )
                )
                """.formatted(conditions);
    }

    private <T> List<T> filteredQuery(String sql, List<Object> parameters, ExactDuplicateFilter filter,
            RowMapper<T> mapper) {
        if (filter.query().isEmpty()) return jdbcTemplate.query(sql, mapper, parameters.toArray());
        // SQLite's built-in LIKE folds ASCII only. Use the detail view's literal Unicode comparison.
        return jdbcTemplate.query(connection -> {
            Function.create(connection.unwrap(SQLiteConnection.class), "path_contains", new Function() {
                @Override
                protected void xFunc() throws java.sql.SQLException {
                    result(ExactDuplicateFilter.matchesPath(value_text(0), value_text(1)) ? 1 : 0);
                }
            }, 2, Function.FLAG_DETERMINISTIC);
            var statement = connection.prepareStatement(sql);
            for (int i = 0; i < parameters.size(); i++) statement.setObject(i + 1, parameters.get(i));
            return statement;
        }, mapper);
    }

    public Optional<ExactDuplicateGroupCounts> findGroupCounts(String digestHex) {
        return jdbcTemplate.query(EXACT_MEMBERS_CTE + """
                , selected_group AS (
                    SELECT digest_hex,
                           MIN(size_bytes) AS size_bytes,
                           COUNT(DISTINCT content_record_id) AS content_record_count
                    FROM exact_members
                    WHERE digest_hex = ?
                    GROUP BY digest_hex
                    HAVING COUNT(DISTINCT content_record_id) >= 2
                )
                SELECT selected_group.digest_hex,
                       selected_group.size_bytes,
                       selected_group.content_record_count,
                       COALESCE(SUM(CASE WHEN file_entry.presence_status = 'PRESENT' THEN 1 ELSE 0 END), 0)
                           AS present_occurrence_count,
                       COALESCE(SUM(CASE WHEN file_entry.presence_status = 'MISSING' THEN 1 ELSE 0 END), 0)
                           AS missing_occurrence_count,
                       (SELECT COUNT(DISTINCT membership.source_id)
                        FROM exact_members AS source_member
                        JOIN file_entry AS source_entry
                          ON source_entry.current_content_id = source_member.content_record_id
                        JOIN source_membership AS membership
                          ON membership.file_entry_id = source_entry.id
                        WHERE source_member.digest_hex = selected_group.digest_hex
                          AND membership.applicability_status = 'ACTIVE') AS source_count
                FROM selected_group
                JOIN exact_members ON exact_members.digest_hex = selected_group.digest_hex
                LEFT JOIN physical_entries AS file_entry
                  ON file_entry.current_content_id = exact_members.content_record_id
                GROUP BY selected_group.digest_hex,
                         selected_group.size_bytes,
                         selected_group.content_record_count
                """, (resultSet, rowNumber) -> mapGroupCounts(resultSet),
                exactDefinitionParameters(digestHex)).stream().findFirst();
    }

    public List<ExactDuplicateMember> findMembers(String digestHex) {
        return jdbcTemplate.query(EXACT_MEMBERS_CTE + """
                SELECT content_record_id, size_bytes
                FROM exact_members
                WHERE digest_hex = ?
                ORDER BY content_record_id
                """, (resultSet, rowNumber) -> new ExactDuplicateMember(
                        resultSet.getLong("content_record_id"),
                        resultSet.getLong("size_bytes")),
                exactDefinitionParameters(digestHex));
    }

    public List<ExactDuplicateOccurrenceRow> findOccurrences(String digestHex) {
        return jdbcTemplate.query(EXACT_MEMBERS_CTE + """
                SELECT file_entry.id AS file_entry_id,
                       file_entry.current_content_id AS content_record_id,
                       membership.id AS membership_id,
                       membership.source_id,
                       source.name AS source_name,
                       membership.relative_path,
                       source.root_path, source.root_path_key, source.root_path_dialect,
                       file_entry.location_path, file_entry.location_key,
                       file_entry.extension_key, file_entry.current_content_id, file_entry.size_bytes,
                       file_entry.location_identity_status, file_entry.location_context_id,
                       file_entry.observation_revision, file_entry.modified_time_epoch_second, file_entry.modified_time_nano,
                       file_entry.occurrence_token, file_entry.observation_evidence_json,
                       physical_context.continuity_evidence_json AS physical_context_evidence,
                       membership.presence_status,
                       membership.applicability_status
                FROM exact_members
                JOIN file_entry ON file_entry.current_content_id = exact_members.content_record_id
                JOIN source_membership AS membership ON membership.file_entry_id = file_entry.id
                JOIN source ON source.id = membership.source_id
                LEFT JOIN location_context AS physical_context ON physical_context.id = file_entry.location_context_id
                WHERE exact_members.digest_hex = ?
                  AND membership.applicability_status = 'ACTIVE'
                ORDER BY file_entry.current_content_id, membership.source_id,
                         membership.relative_path, file_entry.id, membership.id
                """, (resultSet, rowNumber) -> {
                    String absolutePath = HostPathProjection.from(
                            resultSet.getString("root_path"), resultSet.getString("root_path_key"),
                            resultSet.getString("root_path_dialect"), resultSet.getString("relative_path"),
                            resultSet.getString("location_path"), resultSet.getString("location_key"));
                    boolean exfat = PersistedPhysicalActions.projectionIsExfat(resultSet);
                    boolean physicalActionsAvailable = absolutePath != null && !exfat;
                    return new ExactDuplicateOccurrenceRow(
                        resultSet.getLong("file_entry_id"),
                        resultSet.getLong("content_record_id"),
                        resultSet.getLong("membership_id"),
                        resultSet.getLong("source_id"),
                        resultSet.getString("source_name"),
                        resultSet.getString("relative_path"),
                        resultSet.getString("extension_key"),
                        resultSet.getString("presence_status"),
                        resultSet.getString("applicability_status"),
                        absolutePath, physicalActionsAvailable,
                        physicalActionsAvailable ? null : "AUTHORITY_UNAVAILABLE");
                },
                exactDefinitionParameters(digestHex));
    }

    public List<ExactDuplicateFilterMatchCount> findFilterMatchCounts(
            List<String> digestHexes, ExactDuplicateFilter filter) {
        if (digestHexes.isEmpty()) return List.of();
        List<Object> parameters = new ArrayList<>(List.of(exactDefinitionParameters()));
        String sql = EXACT_MEMBERS_CTE + matchingEntries(filter, parameters) + """
                SELECT digest_hex, extension_key, COUNT(*) AS occurrence_count
                FROM matching_entries
                WHERE digest_hex IN (%s)
                GROUP BY digest_hex, extension_key
                ORDER BY digest_hex, extension_key
                """.formatted(placeholders(digestHexes.size()));
        parameters.addAll(digestHexes);
        return filteredQuery(sql, parameters, filter, (resultSet, rowNumber) -> new ExactDuplicateFilterMatchCount(
                resultSet.getString("digest_hex"),
                resultSet.getString("extension_key"),
                resultSet.getLong("occurrence_count")));
    }

    public List<ExactDuplicateFilterOption> findFilterOptions() {
        return jdbcTemplate.query(EXACT_MEMBERS_CTE + """
                , duplicate_groups AS (
                    SELECT digest_hex
                    FROM exact_members
                    GROUP BY digest_hex
                    HAVING COUNT(DISTINCT content_record_id) >= 2
                )
                SELECT file_entry.extension_key,
                       COUNT(DISTINCT exact_members.digest_hex) AS exact_duplicate_group_count,
                       COUNT(*) AS retained_occurrence_count
                FROM duplicate_groups
                JOIN exact_members ON exact_members.digest_hex = duplicate_groups.digest_hex
                JOIN physical_entries AS file_entry
                  ON file_entry.current_content_id = exact_members.content_record_id
                WHERE file_entry.extension_key IS NOT NULL
                GROUP BY file_entry.extension_key
                ORDER BY file_entry.extension_key
                """, (resultSet, rowNumber) -> {
                    String extensionKey = resultSet.getString("extension_key");
                    return new ExactDuplicateFilterOption(
                            extensionKey,
                            FileCategory
                                    .fromExtensionKey(extensionKey).orElse(null),
                            resultSet.getLong("exact_duplicate_group_count"),
                            resultSet.getLong("retained_occurrence_count"));
                }, exactDefinitionParameters());
    }

    /** One bounded lookup for all Library items in a page; physical count matches PRESENT exact copies. */
    public Map<Long, ExactSetReference> findCurrentExactSets(List<Long> contentIds) {
        if (contentIds.isEmpty()) return Map.of();
        validateIntegrity();
        String sql = EXACT_MEMBERS_CTE + """
                , targets AS (
                    SELECT content_record_id, digest_hex FROM exact_members
                    WHERE content_record_id IN (%s)
                )
                SELECT targets.content_record_id, targets.digest_hex,
                       COUNT(DISTINCT members.content_record_id) AS member_count,
                       COUNT(DISTINCT CASE WHEN EXISTS (
                           SELECT 1 FROM source_membership AS membership
                           WHERE membership.file_entry_id = entry.id
                             AND membership.applicability_status = 'ACTIVE'
                             AND membership.presence_status = 'PRESENT'
                       ) THEN entry.id END) AS physical_count
                FROM targets
                JOIN exact_members AS members ON members.digest_hex = targets.digest_hex
                LEFT JOIN file_entry AS entry ON entry.current_content_id = members.content_record_id
                GROUP BY targets.content_record_id, targets.digest_hex
                HAVING member_count >= 2 AND physical_count >= 2
                """.formatted(placeholders(contentIds.size()));
        List<Object> parameters = new ArrayList<>(List.of(exactDefinitionParameters()));
        parameters.addAll(contentIds);
        Map<Long, ExactSetReference> results = new HashMap<>();
        jdbcTemplate.query(sql, (row, number) -> Map.entry(row.getLong("content_record_id"),
                new ExactSetReference(row.getString("digest_hex"), row.getLong("physical_count"))),
                parameters.toArray()).forEach(entry -> results.put(entry.getKey(), entry.getValue()));
        return results;
    }

    /** One representative decodable image candidate per requested digest, without per-card queries. */
    public Map<String, Long> findRepresentativeImageFileIds(List<String> digests) {
        if (digests.isEmpty()) return Map.of();
        var image = ImageIoMediaMetadataDefinition.definition();
        String sql = EXACT_HASH_MEMBERS_CTE + """
                SELECT members.digest_hex, MIN(entry.id) AS file_entry_id
                FROM exact_members AS members
                JOIN file_entry AS entry ON entry.current_content_id = members.content_record_id
                  AND entry.location_identity_status = 'RESOLVED'
                JOIN location_context AS context ON context.id = entry.location_context_id
                  AND context.lifecycle_status = 'ACTIVE' AND context.continuity_status = 'ACCEPTED'
                JOIN analysis_record AS image ON image.content_record_id = members.content_record_id
                  AND image.analysis_type = 'MEDIA_METADATA' AND image.analyzer_id = ?
                  AND image.analyzer_version = ? AND image.configuration_version = ?
                  AND image.configuration_hash = ? AND image.status = 'COMPLETED'
                WHERE members.digest_hex IN (%s)
                  AND CASE WHEN json_valid(image.result_json) THEN
                      json_extract(image.result_json, '$.outcome') = 'AVAILABLE'
                      AND json_extract(image.result_json, '$.mediaKind') = 'IMAGE'
                      AND json_extract(image.result_json, '$.image.format') IN ('jpeg', 'png')
                    ELSE 0 END
                  AND EXISTS (
                    SELECT 1 FROM source_membership AS membership
                    JOIN source ON source.id = membership.source_id
                    WHERE membership.file_entry_id = entry.id
                      AND membership.applicability_status = 'ACTIVE'
                      AND membership.presence_status = 'PRESENT'
                      AND membership.observed_file_entry_revision = entry.observation_revision
                      AND membership.observed_source_location_revision = source.location_revision
                      AND membership.observed_location_context_revision = context.revision
                      AND source.bound_location_context_id = context.id
                  )
                GROUP BY members.digest_hex
                """.formatted(placeholders(digests.size()));
        List<Object> parameters = new ArrayList<>(List.of(exactDefinitionParameters()));
        parameters.add(image.analyzerId());
        parameters.add(image.analyzerVersion());
        parameters.add(image.configurationVersion());
        parameters.add(image.configurationHash());
        parameters.addAll(digests);
        Map<String, Long> results = new HashMap<>();
        jdbcTemplate.query(sql, (row, number) -> Map.entry(row.getString("digest_hex"),
                row.getLong("file_entry_id")), parameters.toArray())
                .forEach(entry -> results.put(entry.getKey(), entry.getValue()));
        return results;
    }

    private static ExactDuplicateGroupCounts mapGroupCounts(java.sql.ResultSet resultSet)
            throws java.sql.SQLException {
        return new ExactDuplicateGroupCounts(
                resultSet.getString("digest_hex"),
                resultSet.getLong("size_bytes"),
                resultSet.getLong("content_record_count"),
                resultSet.getLong("present_occurrence_count"),
                resultSet.getLong("missing_occurrence_count"),
                resultSet.getLong("source_count"));
    }

    private static Object[] exactDefinitionParameters(Object... additionalParameters) {
        Object[] parameters = new Object[8 + additionalParameters.length];
        parameters[0] = COMPLETED_STATUS;
        parameters[1] = Sha256AnalysisDefinition.ANALYSIS_TYPE;
        parameters[2] = Sha256AnalysisDefinition.ANALYZER_ID;
        parameters[3] = Sha256AnalysisDefinition.ANALYZER_VERSION;
        parameters[4] = Sha256AnalysisDefinition.CONFIGURATION_VERSION;
        parameters[5] = Sha256AnalysisDefinition.CONFIGURATION_HASH;
        parameters[6] = Sha256AnalysisDefinition.CONFIGURATION_JSON;
        parameters[7] = Sha256AnalysisDefinition.ALGORITHM;
        System.arraycopy(additionalParameters, 0, parameters, 8, additionalParameters.length);
        return parameters;
    }

    private static String placeholders(int count) {
        return String.join(", ", Collections.nCopies(count, "?"));
    }

    private static List<String> sorted(Set<String> values) {
        return values.stream().sorted().toList();
    }
}
