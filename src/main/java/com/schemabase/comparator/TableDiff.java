package com.schemabase.comparator;

import com.schemabase.model.Column;
import com.schemabase.model.ForeignKey;
import com.schemabase.model.Index;
import com.schemabase.model.PrimaryKey;
import com.schemabase.model.Table;
import com.schemabase.model.UniqueConstraint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Representa as diferenças entre duas versões de uma tabela. */
public class TableDiff {

    public enum ColumnChange { TYPE, NULLABLE, DEFAULT, LENGTH, PRECISION, SCALE, AUTO_INCREMENT }

    /** Uma coluna presente nos dois esquemas, mas com definição diferente. */
    public record AlteredColumn(Column before, Column after, List<ColumnChange> changes) {
        public String describe() {
            List<String> parts = new ArrayList<>();
            for (ColumnChange change : changes) {
                switch (change) {
                    case TYPE -> parts.add("tipo " + before.getDataType() + " → " + after.getDataType());
                    case NULLABLE -> parts.add(after.isNullable() ? "passa a aceitar NULL" : "passa a ser NOT NULL");
                    case DEFAULT -> parts.add("default " + before.getDefaultValue() + " → " + after.getDefaultValue());
                    case LENGTH -> parts.add("comprimento " + before.getLength() + " → " + after.getLength());
                    case PRECISION -> parts.add("precisão " + before.getPrecision() + " → " + after.getPrecision());
                    case SCALE -> parts.add("escala " + before.getScale() + " → " + after.getScale());
                    case AUTO_INCREMENT -> parts.add(after.isAutoIncrement()
                            ? "passa a ser auto-incremental" : "deixa de ser auto-incremental");
                }
            }
            return after.getName() + " (" + String.join(", ", parts) + ")";
        }
    }

    private final Table before;
    private final Table after;
    private final List<Column> addedColumns = new ArrayList<>();
    private final List<Column> droppedColumns = new ArrayList<>();
    private final List<AlteredColumn> alteredColumns = new ArrayList<>();
    private PrimaryKey droppedPrimaryKey;
    private PrimaryKey addedPrimaryKey;
    private final List<UniqueConstraint> addedUniqueConstraints = new ArrayList<>();
    private final List<UniqueConstraint> droppedUniqueConstraints = new ArrayList<>();
    private final List<ForeignKey> addedForeignKeys = new ArrayList<>();
    private final List<ForeignKey> droppedForeignKeys = new ArrayList<>();
    private final List<Index> addedIndexes = new ArrayList<>();
    private final List<Index> droppedIndexes = new ArrayList<>();

    public TableDiff(Table before, Table after) {
        this.before = before;
        this.after = after;
    }

    /** Compatibilidade: diff só com o nome (tabelas sintéticas vazias). */
    public TableDiff(String tableName) {
        this(new Table(tableName), new Table(tableName));
    }

    public String getTableName() { return after.getName(); }
    public Table getBefore() { return before; }
    public Table getAfter() { return after; }
    public List<Column> getAddedColumns() { return Collections.unmodifiableList(addedColumns); }
    public List<Column> getDroppedColumns() { return Collections.unmodifiableList(droppedColumns); }
    public List<AlteredColumn> getAlteredColumns() { return Collections.unmodifiableList(alteredColumns); }
    public PrimaryKey getDroppedPrimaryKey() { return droppedPrimaryKey; }
    public PrimaryKey getAddedPrimaryKey() { return addedPrimaryKey; }
    public List<UniqueConstraint> getAddedUniqueConstraints() { return Collections.unmodifiableList(addedUniqueConstraints); }
    public List<UniqueConstraint> getDroppedUniqueConstraints() { return Collections.unmodifiableList(droppedUniqueConstraints); }
    public List<ForeignKey> getAddedForeignKeys() { return Collections.unmodifiableList(addedForeignKeys); }
    public List<ForeignKey> getDroppedForeignKeys() { return Collections.unmodifiableList(droppedForeignKeys); }
    public List<Index> getAddedIndexes() { return Collections.unmodifiableList(addedIndexes); }
    public List<Index> getDroppedIndexes() { return Collections.unmodifiableList(droppedIndexes); }

    void addColumn(Column c) { addedColumns.add(c); }
    void dropColumn(Column c) { droppedColumns.add(c); }
    void alterColumn(AlteredColumn c) { alteredColumns.add(c); }
    void setDroppedPrimaryKey(PrimaryKey pk) { droppedPrimaryKey = pk; }
    void setAddedPrimaryKey(PrimaryKey pk) { addedPrimaryKey = pk; }
    void addUnique(UniqueConstraint uc) { addedUniqueConstraints.add(uc); }
    void dropUnique(UniqueConstraint uc) { droppedUniqueConstraints.add(uc); }
    void addForeignKey(ForeignKey fk) { addedForeignKeys.add(fk); }
    void dropForeignKey(ForeignKey fk) { droppedForeignKeys.add(fk); }
    void addIndex(Index ix) { addedIndexes.add(ix); }
    void dropIndex(Index ix) { droppedIndexes.add(ix); }

    public boolean hasChanges() {
        return !addedColumns.isEmpty() || !droppedColumns.isEmpty() || !alteredColumns.isEmpty()
                || droppedPrimaryKey != null || addedPrimaryKey != null
                || !addedUniqueConstraints.isEmpty() || !droppedUniqueConstraints.isEmpty()
                || !addedForeignKeys.isEmpty() || !droppedForeignKeys.isEmpty()
                || !addedIndexes.isEmpty() || !droppedIndexes.isEmpty();
    }
}
