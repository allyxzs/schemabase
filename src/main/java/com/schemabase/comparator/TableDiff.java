package com.schemabase.comparator;

import com.schemabase.model.Column;

import java.util.ArrayList;
import java.util.List;

/**
 * Representa as diferenças entre duas versões de uma tabela.
 */
public class TableDiff {

    private final String tableName;
    private final List<Column> addedColumns = new ArrayList<>();
    private final List<Column> droppedColumns = new ArrayList<>();
    private final List<Column> alteredColumns = new ArrayList<>();

    public TableDiff(String tableName) {
        this.tableName = tableName;
    }

    public String getTableName() {
        return tableName;
    }

    public List<Column> getAddedColumns() {
        return addedColumns;
    }

    public List<Column> getDroppedColumns() {
        return droppedColumns;
    }

    public List<Column> getAlteredColumns() {
        return alteredColumns;
    }

    public boolean hasChanges() {
        return !addedColumns.isEmpty() || !droppedColumns.isEmpty() || !alteredColumns.isEmpty();
    }
}