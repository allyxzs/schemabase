package com.schemabase.comparator;

import com.schemabase.cli.DemoSchema;
import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.Table;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchemaComparatorTest {

    private final SchemaComparator comparator = new SchemaComparator();

    @Test
    void identicalSchemasHaveNoChanges() {
        assertFalse(comparator.compare(DemoSchema.create(), DemoSchema.create()).hasChanges());
    }

    @Test
    void alteredColumnIsDetected() {
        DatabaseSchema from = DemoSchema.create();
        DatabaseSchema to = DemoSchema.create();
        Column titulo = to.findTable("livros").findColumn("titulo");
        titulo.setLength(80);
        titulo.setNullable(true);
        SchemaDiff diff = comparator.compare(from, to);
        assertEquals(1, diff.getAlteredTables().size());
        var altered = diff.getAlteredTables().get(0).getAlteredColumns();
        assertEquals(1, altered.size());
        assertTrue(altered.get(0).changes().contains(TableDiff.ColumnChange.LENGTH));
        assertTrue(altered.get(0).changes().contains(TableDiff.ColumnChange.NULLABLE));
    }

    @Test
    void tableIdentityIncludesSchema() {
        DatabaseSchema from = new DatabaseSchema("a");
        Table t1 = new Table("users", "public");
        t1.addColumn(new Column("id", "INTEGER"));
        from.addTable(t1);
        DatabaseSchema to = new DatabaseSchema("b");
        Table t2 = new Table("users", "audit");
        t2.addColumn(new Column("id", "INTEGER"));
        to.addTable(t2);
        SchemaDiff diff = comparator.compare(from, to);
        assertEquals(1, diff.getCreatedTables().size());
        assertEquals(1, diff.getDroppedTables().size());
    }

    @Test
    void foreignKeyAndIndexChangesAreDetected() {
        DatabaseSchema from = DemoSchema.create();
        DatabaseSchema to = DemoSchema.create();
        Table livros = to.findTable("livros");
        livros.removeForeignKey(livros.getForeignKeys().get(0));
        livros.removeIndex(livros.getIndexes().get(0));
        SchemaDiff diff = comparator.compare(from, to);
        var tableDiff = diff.getAlteredTables().get(0);
        assertEquals(1, tableDiff.getDroppedForeignKeys().size());
        assertEquals(1, tableDiff.getDroppedIndexes().size());
    }

    @Test
    void summaryIsReadable() {
        var summary = comparator.compare(DemoSchema.createBefore(), DemoSchema.create()).summary();
        assertTrue(summary.stream().anyMatch(s -> s.contains("Remover tabela public.catalogo_legado")), summary.toString());
        assertTrue(summary.stream().anyMatch(s -> s.contains("Adicionar coluna public.livros.estoque")), summary.toString());
        assertTrue(summary.stream().anyMatch(s -> s.contains("Alterar coluna public.livros.titulo")), summary.toString());
    }
}
