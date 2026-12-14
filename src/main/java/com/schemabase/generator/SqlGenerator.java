package com.schemabase.generator;

import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.ForeignKey;
import com.schemabase.model.Index;
import com.schemabase.model.Table;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Gera SQL DDL a partir de um esquema de banco de dados (PostgreSQL e MySQL).
 * Identificadores são sempre citados, então palavras reservadas, espaços e
 * maiúsculas nos nomes não quebram o script. O valor DEFAULT é emitido como
 * foi escrito (é SQL do autor do esquema, ex.: {@code 'ativo'} ou {@code 0}).
 */
public class SqlGenerator {

    public enum Dialect { POSTGRESQL, MYSQL }

    private static final Pattern SAFE_TYPE = Pattern.compile("[A-Z][A-Z0-9_ ]*");

    private final Dialect dialect;

    public SqlGenerator(Dialect dialect) {
        this.dialect = dialect == null ? Dialect.POSTGRESQL : dialect;
    }

    public Dialect getDialect() { return dialect; }

    /** CREATE TABLE de todas as tabelas, depois índices e chaves estrangeiras. */
    public String generateCreateSchema(DatabaseSchema schema) {
        List<String> statements = new ArrayList<>();
        for (Table table : schema.getTables()) {
            statements.add(generateCreateTable(table));
        }
        for (Table table : schema.getTables()) {
            for (Index index : table.getIndexes()) {
                statements.add(generateCreateIndex(table, index));
            }
        }
        for (Table table : schema.getTables()) {
            for (ForeignKey fk : table.getForeignKeys()) {
                statements.add(generateForeignKey(table, fk));
            }
        }
        return statements.isEmpty() ? "-- Esquema sem tabelas.\n"
                : String.join("\n\n", statements) + "\n";
    }

    public String generateCreateTable(Table table) {
        if (table.getColumns().isEmpty()) {
            throw new IllegalStateException(
                    "A tabela " + table.qualifiedName() + " não tem colunas; o banco recusaria o CREATE TABLE.");
        }
        if (table.getPrimaryKeys().size() > 1) {
            throw new IllegalStateException(
                    "A tabela " + table.qualifiedName() + " tem " + table.getPrimaryKeys().size()
                            + " chaves primárias; o banco permite apenas uma.");
        }
        List<String> lines = new ArrayList<>();
        for (Column column : table.getColumns()) {
            lines.add("    " + columnDefinition(column));
        }
        if (table.getPrimaryKey() != null && !table.getPrimaryKey().getColumns().isEmpty()) {
            String name = table.getPrimaryKey().getName();
            lines.add("    " + (name != null ? "CONSTRAINT " + quote(name) + " " : "")
                    + "PRIMARY KEY (" + quoteAll(table.getPrimaryKey().getColumns()) + ")");
        }
        for (var uc : table.getUniqueConstraints()) {
            if (uc.getColumns().isEmpty()) continue;
            lines.add("    " + (uc.getName() != null ? "CONSTRAINT " + quote(uc.getName()) + " " : "")
                    + "UNIQUE (" + quoteAll(uc.getColumns()) + ")");
        }
        return "CREATE TABLE " + qualified(table.getSchema(), table.getName()) + " (\n"
                + String.join(",\n", lines) + "\n);";
    }

    public String generateCreateIndex(Table table, Index index) {
        return "CREATE " + (index.isUnique() ? "UNIQUE " : "") + "INDEX " + quote(index.getName())
                + " ON " + qualified(table.getSchema(), table.getName())
                + " (" + quoteAll(index.getColumns()) + ");";
    }

    public String generateForeignKey(Table table, ForeignKey fk) {
        if (fk.getSourceColumn() == null || fk.getTargetTable() == null || fk.getTargetColumn() == null) {
            throw new IllegalStateException(
                    "A chave estrangeira " + fk.getName() + " está incompleta (origem ou destino ausente).");
        }
        if (dialect == Dialect.MYSQL
                && (fk.getOnDelete() == ForeignKey.OnDeleteAction.SET_DEFAULT
                || fk.getOnUpdate() == ForeignKey.OnUpdateAction.SET_DEFAULT)) {
            throw new IllegalStateException(
                    "O MySQL não aceita SET DEFAULT em chave estrangeira (" + fk.getName() + ").");
        }
        String targetSchema = fk.getTargetSchema() != null ? fk.getTargetSchema() : table.getSchema();
        return "ALTER TABLE " + qualified(table.getSchema(), table.getName())
                + " ADD CONSTRAINT " + quote(fk.getName())
                + " FOREIGN KEY (" + quote(fk.getSourceColumn()) + ")"
                + " REFERENCES " + qualified(targetSchema, fk.getTargetTable())
                + " (" + quote(fk.getTargetColumn()) + ")"
                + " ON DELETE " + fk.getOnDelete().name().replace('_', ' ')
                + " ON UPDATE " + fk.getOnUpdate().name().replace('_', ' ') + ";";
    }

    /** Definição completa de uma coluna: nome citado, tipo, NOT NULL e DEFAULT. */
    public String columnDefinition(Column column) {
        StringBuilder sb = new StringBuilder(quote(column.getName())).append(' ').append(mapType(column));
        if (!column.isNullable()) sb.append(" NOT NULL");
        if (column.getDefaultValue() != null) sb.append(" DEFAULT ").append(column.getDefaultValue());
        return sb.toString();
    }

    public String qualified(String schema, String name) {
        return (schema != null && !schema.isBlank() ? quote(schema) + "." : "") + quote(name);
    }

    public String quote(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("Identificador vazio não pode ser citado em SQL.");
        }
        String clean = identifier.trim();
        if (dialect == Dialect.MYSQL) {
            return "`" + clean.replace("`", "``") + "`";
        }
        return "\"" + clean.replace("\"", "\"\"") + "\"";
    }

    private String quoteAll(List<String> identifiers) {
        List<String> quoted = new ArrayList<>();
        identifiers.forEach(id -> quoted.add(quote(id)));
        return String.join(", ", quoted);
    }

    /** Mapeia o tipo do modelo para o tipo do dialeto, com comprimento/precisão. */
    public String mapType(Column column) {
        String base = column.getDataType().toUpperCase(Locale.ROOT).trim().replaceAll("\\s+", " ");
        if (!SAFE_TYPE.matcher(base).matches()) {
            throw new IllegalArgumentException("Tipo de coluna não reconhecido: " + column.getDataType());
        }
        boolean pg = dialect == Dialect.POSTGRESQL;
        if (column.isAutoIncrement() && !base.equals("INT") && !base.equals("INTEGER")
                && !base.equals("BIGINT") && !base.equals("SMALLINT")
                && !base.equals("SERIAL") && !base.equals("BIGSERIAL")) {
            throw new IllegalArgumentException(
                    "A coluna " + column.getName() + " é auto-incremental, mas o tipo "
                            + base + " não é inteiro.");
        }
        switch (base) {
            case "INT":
            case "INTEGER":
                if (column.isAutoIncrement()) return pg ? "SERIAL" : "INT AUTO_INCREMENT";
                return pg ? "INTEGER" : "INT";
            case "BIGINT":
                if (column.isAutoIncrement()) return pg ? "BIGSERIAL" : "BIGINT AUTO_INCREMENT";
                return "BIGINT";
            case "SMALLINT":
                if (column.isAutoIncrement()) return pg ? "SMALLSERIAL" : "SMALLINT AUTO_INCREMENT";
                return "SMALLINT";
            case "SERIAL":
                return pg ? "SERIAL" : "INT AUTO_INCREMENT";
            case "BIGSERIAL":
                return pg ? "BIGSERIAL" : "BIGINT AUTO_INCREMENT";
            case "VARCHAR":
            case "NVARCHAR":
                return "VARCHAR(" + (column.getLength() != null ? column.getLength() : 255) + ")";
            case "CHAR":
            case "NCHAR":
                return "CHAR(" + (column.getLength() != null ? column.getLength() : 1) + ")";
            case "DECIMAL":
            case "NUMERIC":
                if (column.getPrecision() != null) {
                    return base + "(" + column.getPrecision()
                            + (column.getScale() != null ? "," + column.getScale() : "") + ")";
                }
                return base;
            case "BOOLEAN":
            case "BOOL":
                return pg ? "BOOLEAN" : "TINYINT(1)";
            case "UUID":
                return pg ? "UUID" : "CHAR(36)";
            case "BLOB":
                return pg ? "BYTEA" : "BLOB";
            case "BYTEA":
                return pg ? "BYTEA" : "BLOB";
            case "JSONB":
                return pg ? "JSONB" : "JSON";
            case "DOUBLE":
            case "DOUBLE PRECISION":
                return pg ? "DOUBLE PRECISION" : "DOUBLE";
            case "FLOAT":
                return pg ? "REAL" : "FLOAT";
            case "DATETIME":
                return pg ? "TIMESTAMP" : "DATETIME";
            case "TIMESTAMP":
            case "DATE":
            case "TIME":
            case "TEXT":
            case "JSON":
                return base;
            default:
                if (column.isAutoIncrement()) {
                    throw new IllegalArgumentException(
                            "A coluna " + column.getName() + " é auto-incremental, mas o tipo "
                                    + base + " não é inteiro.");
                }
                return base;
        }
    }
}
