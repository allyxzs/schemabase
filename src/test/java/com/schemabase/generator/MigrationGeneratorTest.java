package com.schemabase.generator;

import com.schemabase.cli.DemoSchema;
import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.Table;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MigrationGeneratorTest {

    private final MigrationGenerator pg = new MigrationGenerator(SqlGenerator.Dialect.POSTGRESQL);
    private final MigrationGenerator my = new MigrationGenerator(SqlGenerator.Dialect.MYSQL);

    @Test
    void createdTablesBringTheirForeignKeys() {
        String sql = pg.generateMigration(new DatabaseSchema("vazio"), DemoSchema.create());
        assertTrue(sql.contains("ADD CONSTRAINT \"livros_autor_fk\""), sql);
        assertTrue(sql.contains("ADD CONSTRAINT \"itens_pedido_fk\""), sql);
        assertTrue(sql.indexOf("CREATE TABLE \"public\".\"pedido_itens\"")
                < sql.indexOf("ADD CONSTRAINT \"itens_pedido_fk\""), sql);
    }

    @Test
    void mysqlDropHasNoCascade() {
        String sql = my.generateMigration(DemoSchema.create(), new DatabaseSchema("vazio"));
        assertTrue(sql.contains("DROP TABLE IF EXISTS `public`.`autores`;"), sql);
        assertFalse(sql.contains("CASCADE;"), sql);
    }

    @Test
    void addedColumnKeepsNotNullAndDefault() {
        DatabaseSchema from = DemoSchema.createBefore();
        DatabaseSchema to = DemoSchema.create();
        String sql = pg.generateMigration(from, to);
        assertTrue(sql.contains("ADD COLUMN \"estoque\" INTEGER NOT NULL DEFAULT 0;"), sql);
        assertTrue(sql.contains("ADD COLUMN \"ativo\" BOOLEAN NOT NULL DEFAULT true;"), sql);
    }

    @Test
    void alteredColumnEmitsAlterStatements() {
        String sql = pg.generateMigration(DemoSchema.createBefore(), DemoSchema.create());
        assertTrue(sql.contains("ALTER COLUMN \"titulo\" TYPE VARCHAR(200);"), sql);
        String mysql = my.generateMigration(DemoSchema.createBefore(), DemoSchema.create());
        assertTrue(mysql.contains("MODIFY COLUMN `titulo` VARCHAR(200) NOT NULL;"), mysql);
    }

    @Test
    void destructiveChangesAreListedUpFront() {
        var destructive = pg.destructiveChanges(DemoSchema.createBefore(), DemoSchema.create());
        assertTrue(destructive.stream().anyMatch(s -> s.contains("catalogo_legado")), destructive.toString());
        assertTrue(pg.hasDestructiveChanges(DemoSchema.createBefore(), DemoSchema.create()));
        String sql = pg.generateMigration(DemoSchema.createBefore(), DemoSchema.create());
        assertTrue(sql.indexOf("ATENÇÃO") < sql.indexOf("DROP TABLE"), sql);
    }

    @Test
    void narrowingAndNotNullAreFlagged() {
        DatabaseSchema from = DemoSchema.create();
        DatabaseSchema to = DemoSchema.create();
        to.findTable("livros").findColumn("titulo").setLength(10);
        to.findTable("autores").findColumn("nascimento").setNullable(false);
        var destructive = pg.destructiveChanges(from, to);
        assertTrue(destructive.stream().anyMatch(s -> s.contains("Encurtar")), destructive.toString());
        assertTrue(destructive.stream().anyMatch(s -> s.contains("NOT NULL")), destructive.toString());
    }

    @Test
    void noChangesProducesFriendlyScript() {
        String sql = pg.generateMigration(DemoSchema.create(), DemoSchema.create());
        assertTrue(sql.contains("Sem alterações"), sql);
    }

    @Test
    void migrationIsDeterministic() {
        assertTrue(pg.generateMigration(DemoSchema.createBefore(), DemoSchema.create())
                .equals(pg.generateMigration(DemoSchema.createBefore(), DemoSchema.create())));
    }

    @Test
    void foreignKeyToDroppedTableIsDroppedFirst() {
        DatabaseSchema from = DemoSchema.create();
        DatabaseSchema to = DemoSchema.create();
        to.removeTable(to.findTable("autores"));
        Table livros = to.findTable("livros");
        livros.removeForeignKey(livros.getForeignKeys().get(0));
        String sql = pg.generateMigration(from, to);
        assertTrue(sql.indexOf("DROP CONSTRAINT \"livros_autor_fk\"")
                < sql.indexOf("DROP TABLE IF EXISTS \"public\".\"autores\""), sql);
    }

    @Test
    void notNullWithoutDefaultWarns() {
        DatabaseSchema from = new DatabaseSchema("a");
        Table t = new Table("t");
        t.addColumn(new Column("id", "INTEGER", false));
        from.addTable(t);
        DatabaseSchema to = from.copy();
        to.findTable("t").addColumn(new Column("idade", "INTEGER", false));
        String sql = pg.generateMigration(from, to);
        assertTrue(sql.contains("NOT NULL sem DEFAULT"), sql);
    }
}
