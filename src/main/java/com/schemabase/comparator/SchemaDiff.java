package com.schemabase.comparator;

import com.schemabase.model.Table;

import java.util.ArrayList;
import java.util.List;

/**
 * Representa as diferenças entre dois esquemas.
 */
public class SchemaDiff {

    private final List<Table> createdTables = new ArrayList<>();
    private final List<Table> droppedTables = new ArrayList<>();
    private final List<TableDiff> alteredTables = new ArrayList<>();

    public List<Table> getCreatedTables() {
        return createdTables;
    }

    public List<Table> getDroppedTables() {
        return droppedTables;
    }

    public List<TableDiff> getAlteredTables() {
        return alteredTables;
    }

    public boolean hasChanges() {
        return !createdTables.isEmpty() || !droppedTables.isEmpty() || !alteredTables.isEmpty();
    }
}