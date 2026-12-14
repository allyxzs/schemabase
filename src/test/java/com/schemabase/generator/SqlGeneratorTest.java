package com.schemabase.generator;

import com.schemabase.cli.DemoSchema;
import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.ForeignKey;
import com.schemabase.model.PrimaryKey;
import com.schemabase.model.Table;
import com.schemabase.model.UniqueConstraint;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SqlGeneratorTest {

    private final SqlGenerator pg = new SqlGenerator(SqlGenerator.Dialect.POSTGRESQL);
    private final SqlGenerator my = new SqlGenerator(SqlGenerator.Dialect.MYSQL);

    private Table users() {
        Table t = new Table("users");
        Column id = new Column("id", "INTEGER", false);
        id.setAutoIncrement(true);
        t.addColumn(id);
        Column email = new Column("email", "VARCHAR", false);
        email.setLength(255);
        t.addColumn(email);
        Column price = new Column("price", "DECIMAL");
        price.setPrecision(10);
        price.setScale(2);
        t.addColumn(price);
        t.addPrimaryKey(new PrimaryKey("users_pkey", List.of("id")));
        return t;
    }

    @Test
    void defaultWithCommaIsNotCorrupted() {
        Table t = new Table("cfg");
        Column c = new Column("tags", "VARCHAR");
        c.setLength(50);
        c.setDefaultValue("'a,b'");
        t.addColumn(c);
        assertTrue(pg.generateCreateTable(t).contains("DEFAULT 'a,b'"));
    }

    @Test
    void columnsAreSeparatedWithoutPrimaryKey() {
        Table t = new Table("logs");
        t.addColumn(new Column("a", "INTEGER"));
        t.addColumn(new Column("b", "INTEGER"));
        String sql = pg.generateCreateTable(t);
        assertTrue(sql.contains("\"a\" INTEGER,\n    \"b\" INTEGER"), sql);
    }

    @Test
    void emptyTableAndDoublePrimaryKeyAreRefused() {
        assertThrows(IllegalStateException.class, () -> pg.generateCreateTable(new Table("vazia")));
        Table t = users();
        t.addPrimaryKey(new PrimaryKey("outra", List.of("email")));
        assertThrows(IllegalStateException.class, () -> pg.generateCreateTable(t));
    }

    @Test
    void identifiersAreQuotedPerDialect() {
        Table t = new Table("order");
        t.addColumn(new Column("select", "VARCHAR"));
        assertTrue(pg.generateCreateTable(t).contains("\"public\".\"order\""));
        String mysql = my.generateCreateTable(t);
        assertTrue(mysql.contains("`public`.`order`"), mysql);
        assertTrue(mysql.contains("`select` VARCHAR(255)"), mysql);
    }

    @Test
    void typesCarryLengthAndPrecision() {
        String sql = pg.generateCreateTable(users());
        assertTrue(sql.contains("\"id\" SERIAL NOT NULL"), sql);
        assertTrue(sql.contains("\"email\" VARCHAR(255) NOT NULL"), sql);
        assertTrue(sql.contains("\"price\" DECIMAL(10,2)"), sql);
        assertTrue(sql.contains("CONSTRAINT \"users_pkey\" PRIMARY KEY (\"id\")"), sql);
    }

    @Test
    void mysqlTypeMapping() {
        Table t = new Table("t");
        Column id = new Column("id", "BIGINT", false);
        id.setAutoIncrement(true);
        t.addColumn(id);
        t.addColumn(new Column("uid", "UUID", false));
        t.addColumn(new Column("ativo", "BOOLEAN", false));
        t.addColumn(new Column("dados", "BLOB"));
        String sql = my.generateCreateTable(t);
        assertTrue(sql.contains("`id` BIGINT AUTO_INCREMENT"), sql);
        assertTrue(sql.contains("`uid` CHAR(36)"), sql);
        assertTrue(sql.contains("`ativo` TINYINT(1)"), sql);
        assertTrue(sql.contains("`dados` BLOB"), sql);
        assertTrue(pg.generateCreateTable(t).contains("\"dados\" BYTEA"));
    }

    @Test
    void uniqueConstraintKeepsItsName() {
        Table t = users();
        t.addUniqueConstraint(new UniqueConstraint("uq_email", List.of("email")));
        assertTrue(pg.generateCreateTable(t).contains("CONSTRAINT \"uq_email\" UNIQUE (\"email\")"));
    }

    @Test
    void foreignKeyIsSchemaQualifiedAndSetDefaultRefusedOnMysql() {
        Table posts = new Table("posts");
        posts.addColumn(new Column("user_id", "INTEGER", false));
        ForeignKey fk = new ForeignKey("posts_user_fk");
        fk.setSourceColumn("user_id");
        fk.setTargetTable("users");
        fk.setTargetColumn("id");
        fk.setOnDelete(ForeignKey.OnDeleteAction.CASCADE);
        String sql = pg.generateForeignKey(posts, fk);
        assertTrue(sql.contains("REFERENCES \"public\".\"users\" (\"id\") ON DELETE CASCADE"), sql);
        fk.setOnDelete(ForeignKey.OnDeleteAction.SET_DEFAULT);
        assertThrows(IllegalStateException.class, () -> my.generateForeignKey(posts, fk));
    }

    @Test
    void createSchemaEmitsIndexesAndForeignKeysAfterTables() {
        String sql = pg.generateCreateSchema(DemoSchema.create());
        int create = sql.indexOf("CREATE TABLE \"public\".\"pedido_itens\"");
        int index = sql.indexOf("CREATE INDEX \"ix_livros_titulo\"");
        int fk = sql.indexOf("ADD CONSTRAINT \"livros_autor_fk\"");
        assertTrue(create >= 0 && index > create && fk > index, sql);
        assertFalse(sql.contains("CASCADE;"));
    }

    @Test
    void unknownOrUnsafeTypeIsRefused() {
        Column c = new Column("x", "VARCHAR(10); DROP TABLE users");
        assertThrows(IllegalArgumentException.class, () -> pg.mapType(c));
        Column auto = new Column("y", "TEXT");
        auto.setAutoIncrement(true);
        assertThrows(IllegalArgumentException.class, () -> pg.mapType(auto));
    }

    @Test
    void emptySchemaIsAComment() {
        assertEquals("-- Esquema sem tabelas.\n", pg.generateCreateSchema(new DatabaseSchema("vazio")));
    }
}
