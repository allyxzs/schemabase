package com.schemabase.comparator;

import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.ForeignKey;
import com.schemabase.model.Index;
import com.schemabase.model.PrimaryKey;
import com.schemabase.model.Table;
import com.schemabase.model.UniqueConstraint;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Compara dois esquemas e detecta diferenças de tabelas, colunas (criadas,
 * removidas e alteradas), chaves primárias/estrangeiras, restrições únicas
 * e índices. A identidade de uma tabela é schema + nome (sem distinguir
 * caixa); renomear uma tabela ou coluna aparece como remoção + criação.
 */
public class SchemaComparator {

    public SchemaDiff compare(DatabaseSchema from, DatabaseSchema to) {
        Objects.requireNonNull(from, "esquema de origem");
        Objects.requireNonNull(to, "esquema de destino");
        SchemaDiff diff = new SchemaDiff();
        Map<String, Table> fromTables = index(from);
        Map<String, Table> toTables = index(to);

        for (Map.Entry<String, Table> entry : toTables.entrySet()) {
            if (!fromTables.containsKey(entry.getKey())) {
                diff.addCreated(entry.getValue());
            }
        }
        for (Map.Entry<String, Table> entry : fromTables.entrySet()) {
            Table target = toTables.get(entry.getKey());
            if (target == null) {
                diff.addDropped(entry.getValue());
            } else {
                TableDiff tableDiff = compareTables(entry.getValue(), target);
                if (tableDiff.hasChanges()) {
                    diff.addAltered(tableDiff);
                }
            }
        }
        return diff;
    }

    private Map<String, Table> index(DatabaseSchema schema) {
        Map<String, Table> map = new LinkedHashMap<>();
        for (Table table : schema.getTables()) {
            String key = (table.getSchema() == null ? "" : table.getSchema().toLowerCase(Locale.ROOT))
                    + "." + table.getName().toLowerCase(Locale.ROOT);
            map.putIfAbsent(key, table);
        }
        return map;
    }

    private TableDiff compareTables(Table oldTable, Table newTable) {
        TableDiff diff = new TableDiff(oldTable, newTable);

        for (Column newCol : newTable.getColumns()) {
            Column oldCol = oldTable.findColumn(newCol.getName());
            if (oldCol == null) {
                diff.addColumn(newCol);
            } else {
                List<TableDiff.ColumnChange> changes = columnChanges(oldCol, newCol);
                if (!changes.isEmpty()) {
                    diff.alterColumn(new TableDiff.AlteredColumn(oldCol, newCol, changes));
                }
            }
        }
        for (Column oldCol : oldTable.getColumns()) {
            if (newTable.findColumn(oldCol.getName()) == null) {
                diff.dropColumn(oldCol);
            }
        }

        PrimaryKey oldPk = oldTable.getPrimaryKey();
        PrimaryKey newPk = newTable.getPrimaryKey();
        if (!samePrimaryKey(oldPk, newPk)) {
            if (oldPk != null) diff.setDroppedPrimaryKey(oldPk);
            if (newPk != null) diff.setAddedPrimaryKey(newPk);
        }

        for (UniqueConstraint uc : newTable.getUniqueConstraints()) {
            if (oldTable.getUniqueConstraints().stream().noneMatch(o -> sameUnique(o, uc))) diff.addUnique(uc);
        }
        for (UniqueConstraint uc : oldTable.getUniqueConstraints()) {
            if (newTable.getUniqueConstraints().stream().noneMatch(n -> sameUnique(n, uc))) diff.dropUnique(uc);
        }
        for (ForeignKey fk : newTable.getForeignKeys()) {
            if (oldTable.getForeignKeys().stream().noneMatch(o -> sameForeignKey(o, fk))) diff.addForeignKey(fk);
        }
        for (ForeignKey fk : oldTable.getForeignKeys()) {
            if (newTable.getForeignKeys().stream().noneMatch(n -> sameForeignKey(n, fk))) diff.dropForeignKey(fk);
        }
        for (Index ix : newTable.getIndexes()) {
            if (oldTable.getIndexes().stream().noneMatch(o -> sameIndex(o, ix))) diff.addIndex(ix);
        }
        for (Index ix : oldTable.getIndexes()) {
            if (newTable.getIndexes().stream().noneMatch(n -> sameIndex(n, ix))) diff.dropIndex(ix);
        }
        return diff;
    }

    private List<TableDiff.ColumnChange> columnChanges(Column before, Column after) {
        List<TableDiff.ColumnChange> changes = new ArrayList<>();
        if (!before.getDataType().equalsIgnoreCase(after.getDataType())) changes.add(TableDiff.ColumnChange.TYPE);
        if (before.isNullable() != after.isNullable()) changes.add(TableDiff.ColumnChange.NULLABLE);
        if (!Objects.equals(before.getDefaultValue(), after.getDefaultValue())) changes.add(TableDiff.ColumnChange.DEFAULT);
        if (!Objects.equals(before.getLength(), after.getLength())) changes.add(TableDiff.ColumnChange.LENGTH);
        if (!Objects.equals(before.getPrecision(), after.getPrecision())) changes.add(TableDiff.ColumnChange.PRECISION);
        if (!Objects.equals(before.getScale(), after.getScale())) changes.add(TableDiff.ColumnChange.SCALE);
        if (before.isAutoIncrement() != after.isAutoIncrement()) changes.add(TableDiff.ColumnChange.AUTO_INCREMENT);
        return changes;
    }

    private boolean samePrimaryKey(PrimaryKey a, PrimaryKey b) {
        if (a == null || b == null) return a == b;
        return lower(a.getColumns()).equals(lower(b.getColumns()));
    }

    private boolean sameUnique(UniqueConstraint a, UniqueConstraint b) {
        return lower(a.getColumns()).equals(lower(b.getColumns()));
    }

    private boolean sameForeignKey(ForeignKey a, ForeignKey b) {
        return a.getName().equalsIgnoreCase(b.getName())
                && eq(a.getSourceColumn(), b.getSourceColumn())
                && eq(a.getTargetTable(), b.getTargetTable())
                && eq(a.getTargetColumn(), b.getTargetColumn())
                && a.getOnDelete() == b.getOnDelete()
                && a.getOnUpdate() == b.getOnUpdate();
    }

    private boolean sameIndex(Index a, Index b) {
        return a.getName().equalsIgnoreCase(b.getName())
                && a.isUnique() == b.isUnique()
                && lower(a.getColumns()).equals(lower(b.getColumns()));
    }

    private List<String> lower(List<String> values) {
        return values.stream().map(v -> v.toLowerCase(Locale.ROOT)).toList();
    }

    private boolean eq(String a, String b) {
        return a == null ? b == null : b != null && a.equalsIgnoreCase(b);
    }
}
