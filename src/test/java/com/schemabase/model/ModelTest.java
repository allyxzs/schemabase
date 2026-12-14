package com.schemabase.model;

import com.schemabase.version.VersionManager;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ModelTest {

    @Test
    void blankNamesAndTypesAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Table("  "));
        assertThrows(IllegalArgumentException.class, () -> new Column("x", null));
        assertThrows(IllegalArgumentException.class, () -> new DatabaseSchema(""));
    }

    @Test
    void invalidLengthPrecisionScaleAreRefused() {
        Column c = new Column("preco", "DECIMAL");
        assertThrows(IllegalArgumentException.class, () -> c.setLength(0));
        c.setPrecision(5);
        assertThrows(IllegalArgumentException.class, () -> c.setScale(9));
        assertThrows(IllegalArgumentException.class, () -> c.setScale(-1));
    }

    @Test
    void listsAreUnmodifiableFromOutside() {
        Table t = new Table("t");
        assertThrows(UnsupportedOperationException.class,
                () -> t.getColumns().add(new Column("a", "INTEGER")));
        DatabaseSchema schema = new DatabaseSchema("x");
        assertThrows(UnsupportedOperationException.class, () -> schema.getTables().add(t));
    }

    @Test
    void removeColumnByEqualInstanceWorks() {
        Table t = new Table("t");
        t.addColumn(new Column("email", "VARCHAR", false));
        assertTrue(t.removeColumn(new Column("email", "VARCHAR", false)));
        assertEquals(0, t.getColumns().size());
    }

    @Test
    void copyIsIndependent() {
        DatabaseSchema schema = new DatabaseSchema("x");
        Table t = new Table("t");
        t.addColumn(new Column("id", "INTEGER"));
        schema.addTable(t);
        DatabaseSchema copy = schema.copy();
        copy.findTable("t").addColumn(new Column("nome", "TEXT"));
        assertEquals(1, schema.findTable("t").getColumns().size());
        assertFalse(schema.equals(copy));
    }

    @Test
    void historyExportUsesSchemaNameAndUser() {
        VersionManager manager = new VersionManager("Livraria");
        manager.recordChange(ChangeEvent.Type.CREATE_TABLE, "livros", "criada\ncom quebra", "allyson");
        String export = manager.exportHistory();
        assertTrue(export.contains("Esquema: Livraria"), export);
        assertTrue(export.contains("allyson"), export);
        assertFalse(export.contains("criada\ncom quebra"), export);
    }

    @Test
    void primaryKeyColumnsAreCopied() {
        List<String> columns = new java.util.ArrayList<>(List.of("id"));
        PrimaryKey pk = new PrimaryKey("pk", columns);
        columns.add("outra");
        assertEquals(1, pk.getColumns().size());
    }
}
