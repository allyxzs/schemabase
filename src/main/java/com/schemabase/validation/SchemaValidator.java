package com.schemabase.validation;

import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.ForeignKey;
import com.schemabase.model.Table;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Confere a coerência de um esquema antes de gerar SQL: duplicidades,
 * referências quebradas e combinações que o banco recusaria.
 */
public class SchemaValidator {

    public enum Severity { ERROR, WARNING }

    public record Issue(Severity severity, String code, String message) {
        @Override
        public String toString() {
            return (severity == Severity.ERROR ? "[ERRO] " : "[AVISO] ") + message;
        }
    }

    private static final Set<String> INTEGER_TYPES = Set.of("INT", "INTEGER", "BIGINT", "SMALLINT", "TINYINT");
    private static final Set<String> LENGTH_TYPES = Set.of("VARCHAR", "CHAR", "NVARCHAR", "NCHAR", "BINARY", "VARBINARY");
    private static final Set<String> PRECISION_TYPES = Set.of("DECIMAL", "NUMERIC");

    public List<Issue> validate(DatabaseSchema schema) {
        List<Issue> issues = new ArrayList<>();
        Map<String, Table> seenTables = new HashMap<>();
        for (Table table : schema.getTables()) {
            String key = (table.getSchema() == null ? "" : table.getSchema().toLowerCase(Locale.ROOT))
                    + "." + table.getName().toLowerCase(Locale.ROOT);
            if (seenTables.putIfAbsent(key, table) != null) {
                issues.add(error("tabela-duplicada",
                        "Tabela duplicada: " + table.qualifiedName() + " aparece mais de uma vez."));
            }
        }
        for (Table table : schema.getTables()) {
            validateTable(schema, table, issues);
        }
        return issues;
    }

    public boolean hasErrors(DatabaseSchema schema) {
        return validate(schema).stream().anyMatch(i -> i.severity() == Severity.ERROR);
    }

    private void validateTable(DatabaseSchema schema, Table table, List<Issue> issues) {
        String q = table.qualifiedName();
        if (table.getColumns().isEmpty()) {
            issues.add(error("tabela-vazia", "A tabela " + q + " não tem colunas; o banco recusaria o CREATE TABLE."));
        }
        Set<String> seenColumns = new HashSet<>();
        int autoIncrementCount = 0;
        for (Column col : table.getColumns()) {
            if (!seenColumns.add(col.getName().toLowerCase(Locale.ROOT))) {
                issues.add(error("coluna-duplicada", "Coluna duplicada em " + q + ": " + col.getName() + "."));
            }
            if (col.isAutoIncrement()) {
                autoIncrementCount++;
                if (!INTEGER_TYPES.contains(col.getDataType())) {
                    issues.add(error("autoincremento-tipo",
                            "A coluna " + q + "." + col.getName() + " é auto-incremental, mas o tipo "
                                    + col.getDataType() + " não é inteiro."));
                }
            }
            if (col.getLength() != null && !LENGTH_TYPES.contains(col.getDataType())) {
                issues.add(warning("comprimento-ignorado",
                        "O comprimento de " + q + "." + col.getName() + " (" + col.getLength()
                                + ") é ignorado para o tipo " + col.getDataType() + "."));
            }
            if (col.getDataType().equals("VARCHAR") && col.getLength() == null) {
                issues.add(warning("varchar-sem-comprimento",
                        "A coluna " + q + "." + col.getName()
                                + " é VARCHAR sem comprimento; o MySQL exige um (será usado 255)."));
            }
            if ((col.getPrecision() != null || col.getScale() != null) && !PRECISION_TYPES.contains(col.getDataType())) {
                issues.add(warning("precisao-ignorada",
                        "Precisão/escala de " + q + "." + col.getName() + " são ignoradas para o tipo "
                                + col.getDataType() + "."));
            }
            if (col.getScale() != null && col.getPrecision() == null) {
                issues.add(warning("escala-sem-precisao",
                        "A coluna " + q + "." + col.getName() + " tem escala sem precisão; a escala será ignorada."));
            }
        }
        if (autoIncrementCount > 1) {
            issues.add(error("autoincremento-duplo",
                    "A tabela " + q + " tem " + autoIncrementCount
                            + " colunas auto-incrementais; o MySQL permite apenas uma."));
        }

        if (table.getPrimaryKeys().size() > 1) {
            issues.add(error("pk-dupla",
                    "A tabela " + q + " tem " + table.getPrimaryKeys().size()
                            + " chaves primárias; o banco permite apenas uma."));
        }
        table.getPrimaryKeys().forEach(pk -> {
            if (pk.getColumns().isEmpty()) {
                issues.add(error("pk-vazia", "A chave primária de " + q + " não tem colunas."));
            }
            checkColumnsExist(table, pk.getColumns(), "chave primária", issues);
        });
        table.getUniqueConstraints().forEach(uc -> {
            if (uc.getColumns().isEmpty()) {
                issues.add(error("unique-vazia", "Uma restrição UNIQUE de " + q + " não tem colunas."));
            }
            checkColumnsExist(table, uc.getColumns(), "restrição UNIQUE", issues);
        });
        table.getIndexes().forEach(ix -> {
            if (ix.getColumns().isEmpty()) {
                issues.add(error("indice-vazio", "O índice " + ix.getName() + " de " + q + " não tem colunas."));
            }
            checkColumnsExist(table, ix.getColumns(), "índice " + ix.getName(), issues);
        });

        Set<String> fkNames = new HashSet<>();
        for (ForeignKey fk : table.getForeignKeys()) {
            if (!fkNames.add(fk.getName().toLowerCase(Locale.ROOT))) {
                issues.add(error("fk-duplicada", "Chave estrangeira duplicada em " + q + ": " + fk.getName() + "."));
            }
            Column source = fk.getSourceColumn() == null ? null : table.findColumn(fk.getSourceColumn());
            if (source == null) {
                issues.add(error("fk-origem",
                        "A chave estrangeira " + fk.getName() + " usa a coluna " + fk.getSourceColumn()
                                + ", que não existe em " + q + "."));
                continue;
            }
            Table target = fk.getTargetTable() == null ? null
                    : schema.findTable(fk.getTargetSchema(), fk.getTargetTable());
            if (target == null) {
                issues.add(error("fk-destino",
                        "A chave estrangeira " + fk.getName() + " aponta para a tabela "
                                + fk.getTargetTable() + ", que não está no esquema."));
                continue;
            }
            Column targetColumn = fk.getTargetColumn() == null ? null : target.findColumn(fk.getTargetColumn());
            if (targetColumn == null) {
                issues.add(error("fk-coluna-destino",
                        "A chave estrangeira " + fk.getName() + " aponta para " + target.qualifiedName()
                                + "." + fk.getTargetColumn() + ", que não existe."));
                continue;
            }
            if (!sameFamily(source.getDataType(), targetColumn.getDataType())) {
                issues.add(warning("fk-tipo",
                        "A chave estrangeira " + fk.getName() + " liga " + q + "." + source.getName()
                                + " (" + source.getDataType() + ") a " + target.qualifiedName() + "."
                                + targetColumn.getName() + " (" + targetColumn.getDataType()
                                + "); tipos diferentes podem ser recusados pelo banco."));
            }
            if (!target.isPrimaryKeyColumn(targetColumn.getName())
                    && target.getUniqueConstraints().stream()
                            .noneMatch(uc -> uc.getColumns().size() == 1
                                    && uc.getColumns().get(0).equalsIgnoreCase(targetColumn.getName()))) {
                issues.add(warning("fk-sem-unique",
                        "A coluna de destino " + target.qualifiedName() + "." + targetColumn.getName()
                                + " não é chave primária nem única; o banco pode recusar a chave estrangeira "
                                + fk.getName() + "."));
            }
            if (fk.getOnDelete() == ForeignKey.OnDeleteAction.SET_NULL && !source.isNullable()) {
                issues.add(error("fk-set-null",
                        "A chave estrangeira " + fk.getName() + " usa ON DELETE SET NULL, mas a coluna "
                                + q + "." + source.getName() + " é NOT NULL."));
            }
            if (fk.getOnUpdate() == ForeignKey.OnUpdateAction.SET_NULL && !source.isNullable()) {
                issues.add(error("fk-set-null",
                        "A chave estrangeira " + fk.getName() + " usa ON UPDATE SET NULL, mas a coluna "
                                + q + "." + source.getName() + " é NOT NULL."));
            }
        }
    }

    private void checkColumnsExist(Table table, List<String> columns, String owner, List<Issue> issues) {
        Set<String> seen = new HashSet<>();
        for (String column : columns) {
            if (!seen.add(column.toLowerCase(Locale.ROOT))) {
                issues.add(error("coluna-repetida",
                        "A coluna " + column + " aparece repetida na " + owner + " de " + table.qualifiedName() + "."));
            }
            if (table.findColumn(column) == null) {
                issues.add(error("coluna-inexistente",
                        "A " + owner + " de " + table.qualifiedName() + " usa a coluna " + column
                                + ", que não existe na tabela."));
            }
        }
    }

    private boolean sameFamily(String a, String b) {
        if (a.equals(b)) return true;
        Set<String> ints = Set.of("INT", "INTEGER", "BIGINT", "SMALLINT", "SERIAL", "BIGSERIAL");
        if (ints.contains(a) && ints.contains(b)) return true;
        Set<String> texts = Set.of("VARCHAR", "CHAR", "TEXT", "UUID");
        return texts.contains(a) && texts.contains(b);
    }

    private Issue error(String code, String message) { return new Issue(Severity.ERROR, code, message); }
    private Issue warning(String code, String message) { return new Issue(Severity.WARNING, code, message); }
}
