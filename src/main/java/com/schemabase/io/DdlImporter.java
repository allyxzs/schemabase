package com.schemabase.io;

import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.ForeignKey;
import com.schemabase.model.Index;
import com.schemabase.model.PrimaryKey;
import com.schemabase.model.Table;
import com.schemabase.model.UniqueConstraint;
import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.alter.Alter;
import net.sf.jsqlparser.statement.alter.AlterExpression;
import net.sf.jsqlparser.statement.create.index.CreateIndex;
import net.sf.jsqlparser.statement.create.table.ColumnDefinition;
import net.sf.jsqlparser.statement.create.table.CreateTable;
import net.sf.jsqlparser.statement.create.table.ForeignKeyIndex;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Importa DDL (CREATE TABLE, CREATE INDEX e ALTER TABLE ADD) para o modelo
 * do SchemaBase, usando o JSQLParser. Comandos fora desse conjunto são
 * ignorados com aviso, nunca em silêncio.
 */
public class DdlImporter {

    public record Result(DatabaseSchema schema, List<String> warnings) { }

    private static final Pattern TYPE_ARGS = Pattern.compile("^([A-Z][A-Z0-9_ ]*?)\\s*\\(\\s*(\\d+)\\s*(?:,\\s*(\\d+)\\s*)?\\)$");

    public Result importDdl(String schemaName, String sql) {
        DatabaseSchema schema = new DatabaseSchema(
                schemaName == null || schemaName.isBlank() ? "Importado" : schemaName);
        List<String> warnings = new ArrayList<>();
        if (sql == null || sql.isBlank()) {
            warnings.add("Nenhum SQL para importar.");
            return new Result(schema, warnings);
        }
        List<Statement> statements;
        // Executor próprio: o padrão do JSQLParser deixa threads vivas e a JVM não encerra.
        java.util.concurrent.ExecutorService executor =
                java.util.concurrent.Executors.newSingleThreadExecutor();
        try {
            statements = CCJSqlParserUtil.parseStatements(sql, executor, null).getStatements();
        } catch (JSQLParserException e) {
            throw new IllegalArgumentException("Não foi possível analisar o SQL: " + firstLine(e.getMessage()), e);
        } finally {
            executor.shutdownNow();
        }
        for (Statement statement : statements) {
            if (statement instanceof CreateTable create) {
                importCreateTable(schema, create, warnings);
            } else if (statement instanceof CreateIndex createIndex) {
                importCreateIndex(schema, createIndex, warnings);
            } else if (statement instanceof Alter alter) {
                importAlter(schema, alter, warnings);
            } else {
                warnings.add("Comando ignorado (não é CREATE TABLE/INDEX nem ALTER TABLE): "
                        + abbreviate(statement.toString()));
            }
        }
        return new Result(schema, warnings);
    }

    private void importCreateTable(DatabaseSchema schema, CreateTable create, List<String> warnings) {
        String tableName = unquote(create.getTable().getUnquotedName());
        String tableSchema = create.getTable().getUnquotedSchemaName();
        Table table = new Table(tableName, tableSchema == null ? "public" : unquote(tableSchema));
        if (create.getColumnDefinitions() == null) {
            warnings.add("CREATE TABLE " + tableName + " sem definição de colunas foi ignorado.");
            return;
        }
        for (ColumnDefinition definition : create.getColumnDefinitions()) {
            Column column = convertColumn(table, definition, warnings);
            if (column != null) table.addColumn(column);
        }
        if (create.getIndexes() != null) {
            for (net.sf.jsqlparser.statement.create.table.Index index : create.getIndexes()) {
                importTableConstraint(table, index, warnings);
            }
        }
        Table existing = schema.findTable(table.getSchema(), table.getName());
        if (existing != null) {
            warnings.add("Tabela " + table.qualifiedName() + " já existia; a nova definição substituiu a anterior.");
            schema.removeTable(existing);
        }
        schema.addTable(table);
    }

    private Column convertColumn(Table table, ColumnDefinition definition, List<String> warnings) {
        String name = unquote(definition.getColumnName());
        String rawType = definition.getColDataType() == null ? "TEXT"
                : definition.getColDataType().getDataType().toUpperCase(Locale.ROOT).trim();
        Column column = new Column(name, "TEXT");
        Matcher matcher = TYPE_ARGS.matcher(rawType);
        String base = rawType;
        Integer first = null;
        Integer second = null;
        if (matcher.matches()) {
            base = matcher.group(1).trim();
            first = Integer.parseInt(matcher.group(2));
            second = matcher.group(3) == null ? null : Integer.parseInt(matcher.group(3));
        }
        switch (base) {
            case "SERIAL" -> { column.setDataType("INTEGER"); column.setAutoIncrement(true); }
            case "BIGSERIAL" -> { column.setDataType("BIGINT"); column.setAutoIncrement(true); }
            case "SMALLSERIAL" -> { column.setDataType("SMALLINT"); column.setAutoIncrement(true); }
            case "INT" -> column.setDataType("INTEGER");
            case "BOOL" -> column.setDataType("BOOLEAN");
            case "VARCHAR", "CHAR", "NVARCHAR", "NCHAR" -> {
                column.setDataType(base.startsWith("N") ? base.substring(1) : base);
                if (first != null) column.setLength(first);
            }
            case "DECIMAL", "NUMERIC" -> {
                column.setDataType(base);
                if (first != null) column.setPrecision(first);
                if (second != null) column.setScale(second);
            }
            case "TINYINT" -> {
                if (first != null && first == 1) column.setDataType("BOOLEAN");
                else column.setDataType("SMALLINT");
            }
            default -> column.setDataType(base);
        }

        List<String> specs = definition.getColumnSpecs() == null ? List.of() : definition.getColumnSpecs();
        List<String> upper = specs.stream().map(s -> s.toUpperCase(Locale.ROOT)).toList();
        for (int i = 0; i < upper.size(); i++) {
            String spec = upper.get(i);
            switch (spec) {
                case "NOT" -> {
                    if (i + 1 < upper.size() && upper.get(i + 1).equals("NULL")) column.setNullable(false);
                }
                case "NULL" -> {
                    if (i == 0 || !upper.get(i - 1).equals("NOT")) column.setNullable(true);
                }
                case "PRIMARY" -> {
                    column.setNullable(false);
                    addPrimaryKeyColumn(table, name);
                }
                case "UNIQUE" -> table.addUniqueConstraint(
                        new UniqueConstraint(table.getName() + "_" + name + "_key", List.of(name)));
                case "AUTO_INCREMENT", "AUTOINCREMENT" -> column.setAutoIncrement(true);
                case "DEFAULT" -> {
                    if (i + 1 < specs.size()) {
                        String value = specs.get(i + 1);
                        if (i + 2 < specs.size() && specs.get(i + 2).equals("()")) value += "()";
                        column.setDefaultValue(value);
                    }
                }
                case "REFERENCES" -> warnings.add("Referência embutida na coluna " + table.getName() + "." + name
                        + " não foi importada; declare a chave estrangeira como CONSTRAINT.");
                default -> { }
            }
        }
        return column;
    }

    private void addPrimaryKeyColumn(Table table, String column) {
        PrimaryKey pk = table.getPrimaryKey();
        if (pk == null) {
            pk = new PrimaryKey(table.getName() + "_pkey");
            table.addPrimaryKey(pk);
        }
        if (pk.getColumns().stream().noneMatch(c -> c.equalsIgnoreCase(column))) {
            pk.addColumn(column);
        }
    }

    private void importTableConstraint(Table table, net.sf.jsqlparser.statement.create.table.Index index,
                                       List<String> warnings) {
        String type = index.getType() == null ? "" : index.getType().toUpperCase(Locale.ROOT);
        List<String> columns = index.getColumnsNames() == null ? List.of()
                : index.getColumnsNames().stream().map(this::unquote).toList();
        if (index instanceof ForeignKeyIndex fkIndex) {
            table.addForeignKey(convertForeignKey(table, fkIndex, columns, warnings));
        } else if (type.contains("PRIMARY")) {
            PrimaryKey pk = new PrimaryKey(index.getName() == null ? table.getName() + "_pkey" : unquote(index.getName()));
            columns.forEach(pk::addColumn);
            table.getPrimaryKeys().forEach(table::removePrimaryKey);
            table.addPrimaryKey(pk);
            columns.forEach(c -> {
                Column column = table.findColumn(c);
                if (column != null) column.setNullable(false);
            });
        } else if (type.contains("UNIQUE")) {
            table.addUniqueConstraint(new UniqueConstraint(
                    index.getName() == null ? null : unquote(index.getName()), columns));
        } else if (type.contains("INDEX") || type.contains("KEY")) {
            String name = index.getName() == null
                    ? "ix_" + table.getName() + "_" + String.join("_", columns)
                    : unquote(index.getName());
            table.addIndex(new Index(name, columns, false));
        } else if (!type.isBlank()) {
            warnings.add("Restrição " + type + " em " + table.getName() + " não foi importada.");
        }
    }

    private ForeignKey convertForeignKey(Table table, ForeignKeyIndex fkIndex, List<String> columns,
                                         List<String> warnings) {
        String name = fkIndex.getName() == null
                ? table.getName() + "_" + (columns.isEmpty() ? "fk" : columns.get(0)) + "_fk"
                : unquote(fkIndex.getName());
        if (columns.size() > 1) {
            warnings.add("Chave estrangeira composta " + name + " importada só pela primeira coluna ("
                    + columns.get(0) + "); o modelo atual guarda uma coluna por chave.");
        }
        ForeignKey fk = new ForeignKey(name);
        fk.setSourceTable(table.getName());
        fk.setSourceColumn(columns.isEmpty() ? null : columns.get(0));
        if (fkIndex.getTable() != null) {
            fk.setTargetSchema(fkIndex.getTable().getUnquotedSchemaName());
            fk.setTargetTable(unquote(fkIndex.getTable().getUnquotedName()));
        }
        if (fkIndex.getReferencedColumnNames() != null && !fkIndex.getReferencedColumnNames().isEmpty()) {
            fk.setTargetColumn(unquote(fkIndex.getReferencedColumnNames().get(0)));
        }
        fk.setOnDelete(deleteAction(fkIndex.getOnDeleteReferenceOption()));
        fk.setOnUpdate(updateAction(fkIndex.getOnUpdateReferenceOption()));
        return fk;
    }

    private void importCreateIndex(DatabaseSchema schema, CreateIndex createIndex, List<String> warnings) {
        String tableName = unquote(createIndex.getTable().getUnquotedName());
        Table table = schema.findTable(createIndex.getTable().getUnquotedSchemaName(), tableName);
        if (table == null) {
            warnings.add("Índice para a tabela " + tableName + " ignorado: a tabela não foi importada antes.");
            return;
        }
        var index = createIndex.getIndex();
        List<String> columns = index.getColumnsNames() == null ? List.of()
                : index.getColumnsNames().stream().map(this::unquote).toList();
        boolean unique = index.getType() != null && index.getType().toUpperCase(Locale.ROOT).contains("UNIQUE");
        String name = index.getName() == null
                ? "ix_" + table.getName() + "_" + String.join("_", columns)
                : unquote(index.getName());
        table.addIndex(new Index(name, columns, unique));
    }

    private void importAlter(DatabaseSchema schema, Alter alter, List<String> warnings) {
        String tableName = unquote(alter.getTable().getUnquotedName());
        Table table = schema.findTable(alter.getTable().getUnquotedSchemaName(), tableName);
        if (table == null) {
            warnings.add("ALTER TABLE " + tableName + " ignorado: a tabela não foi importada antes.");
            return;
        }
        for (AlterExpression expression : alter.getAlterExpressions()) {
            boolean handled = false;
            if (expression.getIndex() instanceof ForeignKeyIndex fkIndex) {
                List<String> columns = fkIndex.getColumnsNames() == null ? List.of()
                        : fkIndex.getColumnsNames().stream().map(this::unquote).toList();
                table.addForeignKey(convertForeignKey(table, fkIndex, columns, warnings));
                handled = true;
            } else if (expression.getColDataTypeList() != null && !expression.getColDataTypeList().isEmpty()) {
                for (ColumnDefinition definition : expression.getColDataTypeList()) {
                    Column column = convertColumn(table, definition, warnings);
                    if (column != null && table.findColumn(column.getName()) == null) {
                        table.addColumn(column);
                    }
                }
                handled = true;
            }
            if (!handled) {
                warnings.add("ALTER TABLE " + tableName + " não importado: " + abbreviate(expression.toString()));
            }
        }
    }

    private ForeignKey.OnDeleteAction deleteAction(String option) {
        if (option == null) return ForeignKey.OnDeleteAction.NO_ACTION;
        return switch (option.toUpperCase(Locale.ROOT).trim()) {
            case "CASCADE" -> ForeignKey.OnDeleteAction.CASCADE;
            case "SET NULL" -> ForeignKey.OnDeleteAction.SET_NULL;
            case "RESTRICT" -> ForeignKey.OnDeleteAction.RESTRICT;
            case "SET DEFAULT" -> ForeignKey.OnDeleteAction.SET_DEFAULT;
            default -> ForeignKey.OnDeleteAction.NO_ACTION;
        };
    }

    private ForeignKey.OnUpdateAction updateAction(String option) {
        if (option == null) return ForeignKey.OnUpdateAction.NO_ACTION;
        return switch (option.toUpperCase(Locale.ROOT).trim()) {
            case "CASCADE" -> ForeignKey.OnUpdateAction.CASCADE;
            case "SET NULL" -> ForeignKey.OnUpdateAction.SET_NULL;
            case "RESTRICT" -> ForeignKey.OnUpdateAction.RESTRICT;
            case "SET DEFAULT" -> ForeignKey.OnUpdateAction.SET_DEFAULT;
            default -> ForeignKey.OnUpdateAction.NO_ACTION;
        };
    }

    private String unquote(String identifier) {
        if (identifier == null) return null;
        String clean = identifier.trim();
        if (clean.length() >= 2
                && ((clean.startsWith("\"") && clean.endsWith("\""))
                || (clean.startsWith("`") && clean.endsWith("`"))
                || (clean.startsWith("[") && clean.endsWith("]")))) {
            clean = clean.substring(1, clean.length() - 1)
                    .replace("\"\"", "\"").replace("``", "`");
        }
        return clean;
    }

    private String firstLine(String message) {
        if (message == null) return "erro de sintaxe";
        String line = message.lines().findFirst().orElse(message);
        return line.length() > 200 ? line.substring(0, 200) + "…" : line;
    }

    private String abbreviate(String text) {
        String oneLine = text.replaceAll("\\s+", " ").trim();
        return oneLine.length() > 90 ? oneLine.substring(0, 90) + "…" : oneLine;
    }
}
