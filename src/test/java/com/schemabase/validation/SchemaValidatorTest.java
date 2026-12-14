package com.schemabase.validation;

import com.schemabase.cli.DemoSchema;
import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.ForeignKey;
import com.schemabase.model.PrimaryKey;
import com.schemabase.model.Table;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchemaValidatorTest {

    private final SchemaValidator validator = new SchemaValidator();

    @Test
    void demoSchemaIsClean() {
        assertTrue(validator.validate(DemoSchema.create()).isEmpty(),
                validator.validate(DemoSchema.create()).toString());
    }

    @Test
    void catchesDuplicatesAndEmptyTables() {
        DatabaseSchema schema = new DatabaseSchema("x");
        Table t = new Table("t");
        t.addColumn(new Column("a", "INTEGER"));
        t.addColumn(new Column("A", "TEXT"));
        schema.addTable(t);
        schema.addTable(new Table("t"));
        schema.addTable(new Table("vazia"));
        var issues = validator.validate(schema);
        assertTrue(issues.stream().anyMatch(i -> i.code().equals("coluna-duplicada")), issues.toString());
        assertTrue(issues.stream().anyMatch(i -> i.code().equals("tabela-duplicada")), issues.toString());
        assertTrue(issues.stream().anyMatch(i -> i.code().equals("tabela-vazia")), issues.toString());
        assertTrue(validator.hasErrors(schema));
    }

    @Test
    void catchesBrokenForeignKeys() {
        DatabaseSchema schema = new DatabaseSchema("x");
        Table t = new Table("posts");
        t.addColumn(new Column("user_id", "INTEGER", false));
        ForeignKey fk = new ForeignKey("fk1");
        fk.setSourceColumn("user_id");
        fk.setTargetTable("fantasma");
        fk.setTargetColumn("id");
        fk.setOnDelete(ForeignKey.OnDeleteAction.SET_NULL);
        t.addForeignKey(fk);
        schema.addTable(t);
        var issues = validator.validate(schema);
        assertTrue(issues.stream().anyMatch(i -> i.code().equals("fk-destino")), issues.toString());
    }

    @Test
    void catchesSetNullOnNotNull() {
        DatabaseSchema schema = DemoSchema.create();
        Table livros = schema.findTable("livros");
        livros.getForeignKeys().get(0).setOnDelete(ForeignKey.OnDeleteAction.SET_NULL);
        var issues = validator.validate(schema);
        assertTrue(issues.stream().anyMatch(i -> i.code().equals("fk-set-null")), issues.toString());
    }

    @Test
    void warnsAboutVarcharWithoutLength() {
        DatabaseSchema schema = new DatabaseSchema("x");
        Table t = new Table("t");
        t.addColumn(new Column("nome", "VARCHAR"));
        schema.addTable(t);
        var issues = validator.validate(schema);
        assertTrue(issues.stream().anyMatch(i -> i.code().equals("varchar-sem-comprimento")), issues.toString());
        assertFalse(validator.hasErrors(schema));
    }

    @Test
    void catchesPrimaryKeyProblems() {
        DatabaseSchema schema = new DatabaseSchema("x");
        Table t = new Table("t");
        t.addColumn(new Column("id", "INTEGER"));
        t.addPrimaryKey(new PrimaryKey("pk1", List.of("fantasma")));
        t.addPrimaryKey(new PrimaryKey("pk2", List.of("id")));
        schema.addTable(t);
        var issues = validator.validate(schema);
        assertTrue(issues.stream().anyMatch(i -> i.code().equals("pk-dupla")), issues.toString());
        assertTrue(issues.stream().anyMatch(i -> i.code().equals("coluna-inexistente")), issues.toString());
    }
}
