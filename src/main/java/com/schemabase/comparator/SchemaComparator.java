package com.schemabase.comparator;

import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.Table;

import java.util.ArrayList;
import java.util.List;

/**
 * Compara dois esquemas de banco de dados e detecta diferenças.
 */
public class SchemaComparator {

    public SchemaDiff compare(DatabaseSchema from, DatabaseSchema to) {
        SchemaDiff diff = new SchemaDiff();

        // Tabelas criadas
        for (Table table : to.getTables()) {
            if (from.findTable(table.getName()) == null) {
                diff.getCreatedTables().add(table);
            }
        }

        // Tabelas removidas
        for (Table table : from.getTables()) {
            if (to.findTable(table.getName()) == null) {
                diff.getDroppedTables().add(table);
            }
        }

        // Tabelas alteradas
        for (Table newTable : to.getTables()) {
            Table oldTable = from.findTable(newTable.getName());
            if (oldTable != null) {
                TableDiff tableDiff = compareTables(oldTable, newTable);
                if (tableDiff.hasChanges()) {
                    diff.getAlteredTables().add(tableDiff);
                }
            }
        }

        return diff;
    }

    private TableDiff compareTables(Table oldTable, Table newTable) {
        TableDiff diff = new TableDiff(newTable.getName());

        // Colunas adicionadas
        for (Column newCol : newTable.getColumns()) {
            boolean found = false;
            for (Column oldCol : oldTable.getColumns()) {
                if (oldCol.getName().equals(newCol.getName())) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                diff.getAddedColumns().add(newCol);
            }
        }

        // Colunas removidas
        for (Column oldCol : oldTable.getColumns()) {
            boolean found = false;
            for (Column newCol : newTable.getColumns()) {
                if (newCol.getName().equals(oldCol.getName())) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                diff.getDroppedColumns().add(oldCol);
            }
        }

        return diff;
    }
}