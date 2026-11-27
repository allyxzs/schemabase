package com.schemabase.generator;

import com.schemabase.comparator.SchemaComparator;
import com.schemabase.comparator.SchemaDiff;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.Table;

import java.util.List;

/**
 * Gera scripts de migração comparando dois esquemas (origem e destino).
 */
public class MigrationGenerator {

    private final SchemaComparator comparator;
    private final SqlGenerator generator;

    public MigrationGenerator(SqlGenerator.Dialect dialect) {
        this.comparator = new SchemaComparator();
        this.generator = new SqlGenerator(dialect);
    }

    public String generateMigration(DatabaseSchema from, DatabaseSchema to) {
        SchemaDiff diff = comparator.compare(from, to);
        StringBuilder sb = new StringBuilder();

        sb.append("-- Migration generated at ").append(java.time.LocalDateTime.now()).append("\n");
        sb.append("-- From: ").append(from.getName()).append("\n");
        sb.append("-- To: ").append(to.getName()).append("\n\n");

        for (var table : diff.getDroppedTables()) {
            sb.append("-- DROP TABLE (destructive!)\n");
            sb.append("DROP TABLE IF EXISTS ").append(table.getName()).append(" CASCADE;\n\n");
        }

        for (var table : diff.getCreatedTables()) {
            sb.append("-- CREATE TABLE\n");
            sb.append(generator.generateCreateTable(table)).append("\n\n");
        }

        for (var change : diff.getAlteredTables()) {
            sb.append("-- ALTER TABLE: ").append(change.getTableName()).append("\n");
            for (var col : change.getAddedColumns()) {
                sb.append("ALTER TABLE ").append(change.getTableName())
                        .append(" ADD COLUMN ").append(col.getName()).append(" ")
                        .append(generator.mapType(col)).append(";\n");
            }
            for (var col : change.getDroppedColumns()) {
                sb.append("-- DROP COLUMN (destructive!)\n");
                sb.append("ALTER TABLE ").append(change.getTableName())
                        .append(" DROP COLUMN ").append(col.getName()).append(";\n");
            }
            sb.append("\n");
        }

        return sb.toString();
    }

    public boolean hasDestructiveChanges(DatabaseSchema from, DatabaseSchema to) {
        SchemaDiff diff = comparator.compare(from, to);
        return !diff.getDroppedTables().isEmpty() || diff.getAlteredTables().stream()
                .anyMatch(c -> !c.getDroppedColumns().isEmpty());
    }
}