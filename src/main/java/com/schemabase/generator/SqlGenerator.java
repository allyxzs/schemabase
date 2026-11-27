package com.schemabase.generator;

import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.ForeignKey;
import com.schemabase.model.Table;
import com.schemabase.model.UniqueConstraint;

import java.util.List;

/**
 * Gera SQL DDL a partir de um esquema de banco de dados.
 * Suporta PostgreSQL e MySQL.
 */
public class SqlGenerator {

    public enum Dialect {
        POSTGRESQL, MYSQL
    }

    private final Dialect dialect;

    public SqlGenerator(Dialect dialect) {
        this.dialect = dialect;
    }

    public String generateCreateSchema(DatabaseSchema schema) {
        StringBuilder sb = new StringBuilder();
        for (Table table : schema.getTables()) {
            sb.append(generateCreateTable(table)).append("\n\n");
        }
        for (Table table : schema.getTables()) {
            for (ForeignKey fk : table.getForeignKeys()) {
                sb.append(generateForeignKey(table, fk)).append("\n");
            }
        }
        return sb.toString();
    }

    public String generateCreateTable(Table table) {
        StringBuilder sb = new StringBuilder();
        sb.append("CREATE TABLE ").append(qualifiedName(table)).append(" (\n");

        List<Column> columns = table.getColumns();
        for (int i = 0; i < columns.size(); i++) {
            Column c = columns.get(i);
            sb.append("    ").append(c.getName()).append(" ").append(mapType(c));
            if (!c.isNullable()) {
                sb.append(" NOT NULL");
            }
            if (c.getDefaultValue() != null) {
                sb.append(" DEFAULT ").append(c.getDefaultValue());
            }
            if (i < columns.size() - 1 || !table.getPrimaryKeys().isEmpty() || !table.getUniqueConstraints().isEmpty()) {
                sb.append(",");
            }
            sb.append("\n");
        }

        if (!table.getPrimaryKeys().isEmpty()) {
            for (var pk : table.getPrimaryKeys()) {
                sb.append("    PRIMARY KEY (").append(String.join(", ", pk.getColumns())).append("),\n");
            }
        }

        for (var uc : table.getUniqueConstraints()) {
            sb.append("    UNIQUE (").append(String.join(", ", uc.getColumns())).append("),\n");
        }

        // remove trailing comma
        int lastComma = sb.lastIndexOf(",");
        if (lastComma != -1 && sb.substring(lastComma).contains("\n")) {
            sb.deleteCharAt(lastComma);
        }

        sb.append(");");
        return sb.toString();
    }

    public String generateForeignKey(Table table, ForeignKey fk) {
        return "ALTER TABLE " + qualifiedName(table) +
                " ADD CONSTRAINT " + fk.getName() +
                " FOREIGN KEY (" + fk.getSourceColumn() + ")" +
                " REFERENCES " + fk.getTargetTable() + "(" + fk.getTargetColumn() + ")" +
                " ON DELETE " + fk.getOnDelete().name().replace("_", " ") +
                " ON UPDATE " + fk.getOnUpdate().name().replace("_", " ") + ";";
    }

    private String qualifiedName(Table table) {
        return (table.getSchema() != null && !table.getSchema().isEmpty()
                ? table.getSchema() + "." : "") + table.getName();
    }

    public String mapType(Column c) {
        String base = c.getDataType().toUpperCase();
        switch (dialect) {
            case POSTGRESQL:
                return mapPostgresType(base, c);
            case MYSQL:
                return mapMysqlType(base, c);
            default:
                return base;
        }
    }

    private String mapPostgresType(String base, Column c) {
        if (c.isAutoIncrement()) {
            if (base.equals("INT") || base.equals("INTEGER")) return "SERIAL";
            if (base.equals("BIGINT")) return "BIGSERIAL";
        }
        if (c.getLength() != null && (base.equals("VARCHAR") || base.equals("CHAR"))) {
            return base + "(" + c.getLength() + ")";
        }
        return base;
    }

    private String mapMysqlType(String base, Column c) {
        if (c.isAutoIncrement()) {
            if (base.equals("INT") || base.equals("INTEGER")) return "INT AUTO_INCREMENT";
            if (base.equals("BIGINT")) return "BIGINT AUTO_INCREMENT";
        }
        if (c.getLength() != null && (base.equals("VARCHAR") || base.equals("CHAR"))) {
            return base + "(" + c.getLength() + ")";
        }
        if (base.equals("BOOLEAN")) return "TINYINT(1)";
        return base;
    }
}