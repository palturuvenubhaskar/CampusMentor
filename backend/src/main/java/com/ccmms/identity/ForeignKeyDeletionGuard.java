package com.ccmms.identity;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
public class ForeignKeyDeletionGuard {

    private static final String REFERENCES_QUERY = """
            SELECT source_namespace.nspname AS schema_name,
                   source_table.relname AS table_name,
                   source_column.attname AS column_name
            FROM pg_constraint foreign_key
            JOIN pg_class source_table ON source_table.oid = foreign_key.conrelid
            JOIN pg_namespace source_namespace ON source_namespace.oid = source_table.relnamespace
            JOIN pg_attribute source_column
              ON source_column.attrelid = source_table.oid
             AND source_column.attnum = ANY (foreign_key.conkey)
            WHERE foreign_key.contype = 'f'
              AND foreign_key.confrelid = to_regclass(?)
            """;

    private final JdbcTemplate jdbcTemplate;

    public ForeignKeyDeletionGuard(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void requireUnreferenced(String table, UUID id, String label, String... ignoredReferences) {
        Set<String> ignored = Set.of(ignoredReferences);
        List<UserReference> references = jdbcTemplate.query(
                REFERENCES_QUERY,
                (resultSet, rowNumber) -> new UserReference(
                        resultSet.getString("schema_name"),
                        resultSet.getString("table_name"),
                        resultSet.getString("column_name")),
                table);
        boolean referenced = references.stream()
                .filter(reference -> !ignored.contains(reference.schema() + "." + reference.table()))
                .anyMatch(reference -> jdbcTemplate.queryForObject(
                        "SELECT EXISTS (SELECT 1 FROM " + quote(reference.schema()) + "." + quote(reference.table())
                                + " WHERE " + quote(reference.column()) + " = ?)",
                        Boolean.class,
                        id));
        if (referenced) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot permanently delete this " + label + " because other records depend on it. "
                            + "Deactivate it instead to preserve those records.");
        }
    }

    public void requireNoAuditHistory(String targetType, UUID id, String label) {
        Boolean hasHistory = jdbcTemplate.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM public.audit_log WHERE target_type = ? AND target_id = ?)",
                Boolean.class,
                targetType,
                id.toString());
        if (Boolean.TRUE.equals(hasHistory)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot permanently delete this " + label + " because audit history exists. "
                            + "Deactivate it instead to preserve those records.");
        }
    }

    private static String quote(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    private record UserReference(String schema, String table, String column) {
    }
}
