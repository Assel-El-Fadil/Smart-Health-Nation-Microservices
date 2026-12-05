package ma.smarthealth.g5.portal.exchange;

import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
public class ExchangeSchemaMigration implements ApplicationRunner {
    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    public ExchangeSchemaMigration(DataSource dataSource, JdbcTemplate jdbc) {
        this.dataSource = dataSource;
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        addColumnIfMissing("request_reference", "VARCHAR(36)");
        addColumnIfMissing("patient_reference", "VARCHAR(100)");
        addColumnIfMissing("document_category", "VARCHAR(64)");
        addColumnIfMissing("requesting_user_id", "VARCHAR(100)");
        addColumnIfMissing("expires_at", "DATETIME(3)");
        backfillLegacyReferences();
        backfillRequestingUserId();
        backfillExpiry();
        ensureRequestReferenceIndex();
    }

    private void addColumnIfMissing(String column, String definition) throws Exception {
        try (var connection = dataSource.getConnection()) {
            DatabaseMetaData metadata = connection.getMetaData();
            String table = identifier(metadata, "exchange_requests");
            String columnPattern = identifier(metadata, column);
            try (ResultSet columns = metadata.getColumns(
                    connection.getCatalog(), null, table, columnPattern)) {
                if (!columns.next()) {
                    jdbc.execute("ALTER TABLE exchange_requests ADD COLUMN " + column + " " + definition);
                }
            }
        }
    }

    private void backfillLegacyReferences() {
        List<Long> ids = jdbc.query("""
                SELECT id FROM exchange_requests WHERE request_reference IS NULL OR request_reference = ''
                """, (rs, rowNum) -> rs.getLong(1));
        for (Long id : ids) {
            jdbc.update("UPDATE exchange_requests SET request_reference = ? WHERE id = ?",
                    UUID.randomUUID().toString(), id);
        }
    }

    private void backfillExpiry() {
        jdbc.update("""
                UPDATE exchange_requests
                SET expires_at = TIMESTAMPADD(HOUR, 72, created_at)
                WHERE expires_at IS NULL
                """);
    }

    private void backfillRequestingUserId() {
        jdbc.update("""
                UPDATE exchange_requests
                SET requesting_user_id = requesting_doctor_inpe
                WHERE requesting_user_id IS NULL OR requesting_user_id = ''
                """);
    }

    private void ensureRequestReferenceIndex() throws Exception {
        try (var connection = dataSource.getConnection()) {
            DatabaseMetaData metadata = connection.getMetaData();
            List<String> indexedColumns = new ArrayList<>();
            try (ResultSet indexes = metadata.getIndexInfo(
                    connection.getCatalog(), null,
                    identifier(metadata, "exchange_requests"), true, false)) {
                while (indexes.next()) {
                    String column = indexes.getString("COLUMN_NAME");
                    if (column != null) indexedColumns.add(column);
                }
            }
            if (!indexedColumns.stream().anyMatch(column -> column.equalsIgnoreCase("request_reference"))) {
                jdbc.execute("CREATE UNIQUE INDEX uq_exchange_request_reference "
                        + "ON exchange_requests (request_reference)");
            }
        }
    }

    private String identifier(DatabaseMetaData metadata, String value) throws Exception {
        return metadata.storesUpperCaseIdentifiers() ? value.toUpperCase(Locale.ROOT) : value;
    }
}
