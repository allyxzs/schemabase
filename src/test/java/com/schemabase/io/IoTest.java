package com.schemabase.io;

import com.schemabase.cli.DemoSchema;
import com.schemabase.generator.SqlGenerator;
import com.schemabase.model.DatabaseSchema;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class IoTest {

    @Test
    void jsonRoundTripPreservesSchema() {
        DatabaseSchema original = DemoSchema.create();
        SchemaJson json = new SchemaJson();
        DatabaseSchema restored = json.read(json.write(original));
        assertEquals(original, restored);
        assertEquals(new SqlGenerator(SqlGenerator.Dialect.POSTGRESQL).generateCreateSchema(original),
                new SqlGenerator(SqlGenerator.Dialect.POSTGRESQL).generateCreateSchema(restored));
    }

    @Test
    void jsonRejectsForeignFiles() {
        assertThrows(IllegalArgumentException.class, () -> new SchemaJson().read("{}"));
        assertThrows(IllegalArgumentException.class, () -> new SchemaJson().read("não é json"));
        assertThrows(IllegalArgumentException.class, () -> new SchemaJson().read("{\"format\":\"schemabase\"} lixo"));
    }

    @Test
    void importsCreateTableWithConstraints() {
        String sql = """
                CREATE TABLE public.users (
                  id SERIAL PRIMARY KEY,
                  email VARCHAR(255) NOT NULL UNIQUE,
                  price DECIMAL(10,2) DEFAULT 0,
                  ativo BOOLEAN DEFAULT true,
                  criado TIMESTAMP DEFAULT now()
                );
                CREATE TABLE posts (
                  id BIGINT AUTO_INCREMENT,
                  user_id INTEGER NOT NULL,
                  titulo TEXT,
                  PRIMARY KEY (id),
                  CONSTRAINT uq_titulo UNIQUE (titulo),
                  CONSTRAINT posts_user_fk FOREIGN KEY (user_id)
                    REFERENCES public.users (id) ON DELETE CASCADE
                );
                CREATE UNIQUE INDEX ix_posts_titulo ON posts (titulo);
                ALTER TABLE users ADD COLUMN idade INTEGER DEFAULT 18;
                INSERT INTO users (email) VALUES ('a@b.c');
                """;
        DdlImporter.Result result = new DdlImporter().importDdl("blog", sql);
        DatabaseSchema schema = result.schema();
        assertEquals(2, schema.getTables().size());
        var users = schema.findTable("users");
        assertTrue(users.findColumn("id").isAutoIncrement());
        assertEquals("INTEGER", users.findColumn("id").getDataType());
        assertEquals(255, users.findColumn("email").getLength());
        assertFalse(users.findColumn("email").isNullable());
        assertEquals(10, users.findColumn("price").getPrecision());
        assertEquals(2, users.findColumn("price").getScale());
        assertEquals("now()", users.findColumn("criado").getDefaultValue());
        assertEquals(18, Integer.parseInt(users.findColumn("idade").getDefaultValue()));
        var posts = schema.findTable("posts");
        assertEquals(1, posts.getForeignKeys().size());
        assertEquals("users", posts.getForeignKeys().get(0).getTargetTable());
        assertEquals("public", posts.getForeignKeys().get(0).getTargetSchema());
        assertEquals(1, posts.getIndexes().size());
        assertTrue(posts.getIndexes().get(0).isUnique());
        assertTrue(result.warnings().stream().anyMatch(w -> w.contains("INSERT")), result.warnings().toString());
        // E o SQL regenerado é válido no formato do gerador.
        String regenerated = new SqlGenerator(SqlGenerator.Dialect.POSTGRESQL).generateCreateSchema(schema);
        assertTrue(regenerated.contains("REFERENCES \"public\".\"users\""), regenerated);
    }

    @Test
    void importReportsSyntaxErrors() {
        assertThrows(IllegalArgumentException.class,
                () -> new DdlImporter().importDdl("x", "CREATE TABLE x (id INTEGER,,);"));
    }

    @Test
    void generatedSqlReimportsCleanly() {
        String ddl = new SqlGenerator(SqlGenerator.Dialect.POSTGRESQL)
                .generateCreateSchema(DemoSchema.create());
        DdlImporter.Result result = new DdlImporter().importDdl("Livraria", ddl);
        assertEquals(5, result.schema().getTables().size());
        assertEquals(4, result.schema().foreignKeyCount());
        assertTrue(result.warnings().isEmpty(), result.warnings().toString());
    }
}
