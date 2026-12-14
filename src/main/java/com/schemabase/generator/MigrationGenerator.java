package com.schemabase.generator;

import com.schemabase.comparator.SchemaComparator;
import com.schemabase.comparator.SchemaDiff;
import com.schemabase.comparator.TableDiff;
import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.Table;

import java.util.ArrayList;
import java.util.List;

/**
 * Gera scripts de migração comparando dois esquemas (origem e destino).
 * A ordem é segura para aplicar: remove chaves estrangeiras, remove tabelas,
 * cria tabelas novas, altera colunas e restrições e só então adiciona as
 * chaves estrangeiras (inclusive as das tabelas recém-criadas). O cabeçalho
 * não leva carimbo de tempo: o mesmo par de esquemas gera o mesmo script.
 */
public class MigrationGenerator {

    private final SchemaComparator comparator = new SchemaComparator();
    private final SqlGenerator generator;
    private final SqlGenerator.Dialect dialect;

    public MigrationGenerator(SqlGenerator.Dialect dialect) {
        this.dialect = dialect == null ? SqlGenerator.Dialect.POSTGRESQL : dialect;
        this.generator = new SqlGenerator(this.dialect);
    }

    public String generateMigration(DatabaseSchema from, DatabaseSchema to) {
        SchemaDiff diff = comparator.compare(from, to);
        StringBuilder sb = new StringBuilder();
        sb.append("-- Migração gerada pelo SchemaBase (")
                .append(dialect == SqlGenerator.Dialect.POSTGRESQL ? "PostgreSQL" : "MySQL").append(")\n");
        sb.append("-- De: ").append(oneLine(from.getName())).append('\n');
        sb.append("-- Para: ").append(oneLine(to.getName())).append("\n\n");

        if (!diff.hasChanges()) {
            sb.append("-- Sem alterações: os esquemas são equivalentes.\n");
            return sb.toString();
        }

        List<String> destructive = destructiveChanges(from, to);
        if (!destructive.isEmpty()) {
            sb.append("-- ATENÇÃO: alterações destrutivas ou arriscadas:\n");
            destructive.forEach(d -> sb.append("--   * ").append(d).append('\n'));
            sb.append('\n');
        }

        // 1) Chaves estrangeiras removidas/alteradas saem antes de qualquer DROP.
        for (TableDiff change : diff.getAlteredTables()) {
            for (var fk : change.getDroppedForeignKeys()) {
                sb.append("ALTER TABLE ").append(qualified(change.getBefore()))
                        .append(dialect == SqlGenerator.Dialect.MYSQL ? " DROP FOREIGN KEY " : " DROP CONSTRAINT ")
                        .append(generator.quote(fk.getName())).append(";\n");
            }
        }
        // FKs de tabelas que sobrevivem apontando para tabelas removidas.
        for (Table table : from.getTables()) {
            if (diff.getDroppedTables().contains(table)) continue;
            boolean survives = to.findTable(table.getSchema(), table.getName()) != null;
            if (!survives) continue;
            for (var fk : table.getForeignKeys()) {
                boolean targetDropped = diff.getDroppedTables().stream()
                        .anyMatch(t -> t.getName().equalsIgnoreCase(fk.getTargetTable()));
                boolean alreadyDropped = diff.getAlteredTables().stream()
                        .filter(d -> d.getBefore() == table)
                        .anyMatch(d -> d.getDroppedForeignKeys().stream()
                                .anyMatch(f -> f.getName().equalsIgnoreCase(fk.getName())));
                if (targetDropped && !alreadyDropped) {
                    sb.append("-- A tabela de destino será removida; a chave estrangeira sai antes.\n");
                    sb.append("ALTER TABLE ").append(qualified(table))
                            .append(dialect == SqlGenerator.Dialect.MYSQL ? " DROP FOREIGN KEY " : " DROP CONSTRAINT ")
                            .append(generator.quote(fk.getName())).append(";\n");
                }
            }
        }

        // 2) Tabelas removidas (sem CASCADE: nada some além do que foi pedido).
        for (Table table : diff.getDroppedTables()) {
            sb.append("-- DROP TABLE (destrutivo!)\n");
            sb.append("DROP TABLE IF EXISTS ").append(qualified(table)).append(";\n\n");
        }

        // 3) Tabelas novas (as FKs delas entram no passo 5).
        for (Table table : diff.getCreatedTables()) {
            sb.append("-- CREATE TABLE ").append(oneLine(table.qualifiedName())).append('\n');
            sb.append(generator.generateCreateTable(table)).append("\n\n");
            for (var index : table.getIndexes()) {
                sb.append(generator.generateCreateIndex(table, index)).append('\n');
            }
            if (!table.getIndexes().isEmpty()) sb.append('\n');
        }

        // 4) Alterações em tabelas existentes.
        for (TableDiff change : diff.getAlteredTables()) {
            Table after = change.getAfter();
            String q = qualified(after);
            sb.append("-- ALTER TABLE ").append(oneLine(after.qualifiedName())).append('\n');
            for (Column col : change.getAddedColumns()) {
                if (!col.isNullable() && col.getDefaultValue() == null) {
                    sb.append("-- Aviso: coluna NOT NULL sem DEFAULT falha se a tabela já tiver linhas.\n");
                }
                sb.append("ALTER TABLE ").append(q).append(" ADD COLUMN ")
                        .append(generator.columnDefinition(col)).append(";\n");
            }
            for (TableDiff.AlteredColumn altered : change.getAlteredColumns()) {
                sb.append(alterColumn(q, altered));
            }
            if (change.getDroppedPrimaryKey() != null) {
                if (dialect == SqlGenerator.Dialect.MYSQL) {
                    sb.append("ALTER TABLE ").append(q).append(" DROP PRIMARY KEY;\n");
                } else {
                    String name = change.getDroppedPrimaryKey().getName();
                    sb.append("ALTER TABLE ").append(q).append(" DROP CONSTRAINT ")
                            .append(generator.quote(name != null ? name : after.getName() + "_pkey")).append(";\n");
                }
            }
            if (change.getAddedPrimaryKey() != null) {
                String name = change.getAddedPrimaryKey().getName();
                sb.append("ALTER TABLE ").append(q).append(" ADD ")
                        .append(name != null ? "CONSTRAINT " + generator.quote(name) + " " : "")
                        .append("PRIMARY KEY (")
                        .append(String.join(", ", change.getAddedPrimaryKey().getColumns().stream()
                                .map(generator::quote).toList()))
                        .append(");\n");
            }
            for (var uc : change.getDroppedUniqueConstraints()) {
                String name = uc.getName() != null ? uc.getName()
                        : after.getName() + "_" + String.join("_", uc.getColumns()) + "_key";
                if (dialect == SqlGenerator.Dialect.MYSQL) {
                    sb.append("ALTER TABLE ").append(q).append(" DROP INDEX ")
                            .append(generator.quote(name)).append(";\n");
                } else {
                    sb.append("ALTER TABLE ").append(q).append(" DROP CONSTRAINT ")
                            .append(generator.quote(name)).append(";\n");
                }
            }
            for (var uc : change.getAddedUniqueConstraints()) {
                sb.append("ALTER TABLE ").append(q).append(" ADD ")
                        .append(uc.getName() != null ? "CONSTRAINT " + generator.quote(uc.getName()) + " " : "")
                        .append("UNIQUE (")
                        .append(String.join(", ", uc.getColumns().stream().map(generator::quote).toList()))
                        .append(");\n");
            }
            for (var ix : change.getDroppedIndexes()) {
                if (dialect == SqlGenerator.Dialect.MYSQL) {
                    sb.append("ALTER TABLE ").append(q).append(" DROP INDEX ")
                            .append(generator.quote(ix.getName())).append(";\n");
                } else {
                    sb.append("DROP INDEX IF EXISTS ")
                            .append(generator.qualified(after.getSchema(), ix.getName())).append(";\n");
                }
            }
            for (var ix : change.getAddedIndexes()) {
                sb.append(generator.generateCreateIndex(after, ix)).append('\n');
            }
            for (Column col : change.getDroppedColumns()) {
                sb.append("-- DROP COLUMN (destrutivo!)\n");
                sb.append("ALTER TABLE ").append(q).append(" DROP COLUMN ")
                        .append(generator.quote(col.getName())).append(";\n");
            }
            sb.append('\n');
        }

        // 5) Chaves estrangeiras novas: das tabelas criadas e das alteradas.
        for (Table table : diff.getCreatedTables()) {
            for (var fk : table.getForeignKeys()) {
                sb.append(generator.generateForeignKey(table, fk)).append('\n');
            }
        }
        for (TableDiff change : diff.getAlteredTables()) {
            for (var fk : change.getAddedForeignKeys()) {
                sb.append(generator.generateForeignKey(change.getAfter(), fk)).append('\n');
            }
        }

        return sb.toString();
    }

    private String alterColumn(String qualifiedTable, TableDiff.AlteredColumn altered) {
        Column after = altered.after();
        StringBuilder sb = new StringBuilder();
        sb.append("-- Coluna alterada: ").append(oneLine(altered.describe())).append('\n');
        if (dialect == SqlGenerator.Dialect.MYSQL) {
            sb.append("ALTER TABLE ").append(qualifiedTable).append(" MODIFY COLUMN ")
                    .append(generator.columnDefinition(after)).append(";\n");
            return sb.toString();
        }
        boolean typeChanged = altered.changes().contains(TableDiff.ColumnChange.TYPE)
                || altered.changes().contains(TableDiff.ColumnChange.LENGTH)
                || altered.changes().contains(TableDiff.ColumnChange.PRECISION)
                || altered.changes().contains(TableDiff.ColumnChange.SCALE)
                || altered.changes().contains(TableDiff.ColumnChange.AUTO_INCREMENT);
        if (typeChanged) {
            sb.append("ALTER TABLE ").append(qualifiedTable).append(" ALTER COLUMN ")
                    .append(generator.quote(after.getName())).append(" TYPE ")
                    .append(generator.mapType(after)).append(";\n");
        }
        if (altered.changes().contains(TableDiff.ColumnChange.NULLABLE)) {
            sb.append("ALTER TABLE ").append(qualifiedTable).append(" ALTER COLUMN ")
                    .append(generator.quote(after.getName()))
                    .append(after.isNullable() ? " DROP NOT NULL;\n" : " SET NOT NULL;\n");
        }
        if (altered.changes().contains(TableDiff.ColumnChange.DEFAULT)) {
            sb.append("ALTER TABLE ").append(qualifiedTable).append(" ALTER COLUMN ")
                    .append(generator.quote(after.getName()));
            if (after.getDefaultValue() != null) {
                sb.append(" SET DEFAULT ").append(after.getDefaultValue()).append(";\n");
            } else {
                sb.append(" DROP DEFAULT;\n");
            }
        }
        return sb.toString();
    }

    /** Lista legível das alterações destrutivas/arriscadas da migração. */
    public List<String> destructiveChanges(DatabaseSchema from, DatabaseSchema to) {
        SchemaDiff diff = comparator.compare(from, to);
        List<String> result = new ArrayList<>();
        diff.getDroppedTables().forEach(t ->
                result.add("Remover a tabela " + t.qualifiedName() + " apaga todos os dados dela."));
        for (TableDiff change : diff.getAlteredTables()) {
            String q = change.getAfter().qualifiedName();
            change.getDroppedColumns().forEach(c ->
                    result.add("Remover a coluna " + q + "." + c.getName() + " apaga os dados dela."));
            for (TableDiff.AlteredColumn altered : change.getAlteredColumns()) {
                Column before = altered.before();
                Column after = altered.after();
                if (!before.getDataType().equalsIgnoreCase(after.getDataType())) {
                    result.add("Mudar o tipo de " + q + "." + after.getName() + " de "
                            + before.getDataType() + " para " + after.getDataType()
                            + " pode falhar ou truncar valores existentes.");
                }
                if (before.getLength() != null && after.getLength() != null
                        && after.getLength() < before.getLength()) {
                    result.add("Encurtar " + q + "." + after.getName() + " de " + before.getLength()
                            + " para " + after.getLength() + " caracteres pode truncar valores existentes.");
                }
                if (before.getPrecision() != null && after.getPrecision() != null
                        && after.getPrecision() < before.getPrecision()) {
                    result.add("Reduzir a precisão de " + q + "." + after.getName() + " de "
                            + before.getPrecision() + " para " + after.getPrecision()
                            + " pode arredondar ou recusar valores existentes.");
                }
                if (before.isNullable() && !after.isNullable()) {
                    result.add("Tornar " + q + "." + after.getName()
                            + " NOT NULL falha se já houver valores NULL.");
                }
            }
            for (Column col : change.getAddedColumns()) {
                if (!col.isNullable() && col.getDefaultValue() == null) {
                    result.add("Adicionar " + q + "." + col.getName()
                            + " como NOT NULL sem DEFAULT falha se a tabela já tiver linhas.");
                }
            }
        }
        return result;
    }

    public boolean hasDestructiveChanges(DatabaseSchema from, DatabaseSchema to) {
        return !destructiveChanges(from, to).isEmpty();
    }

    private String qualified(Table table) {
        return generator.qualified(table.getSchema(), table.getName());
    }

    private String oneLine(String value) {
        return value == null ? "" : value.replaceAll("[\\r\\n]+", " ");
    }
}
