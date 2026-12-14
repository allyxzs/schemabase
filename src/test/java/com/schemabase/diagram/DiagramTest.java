package com.schemabase.diagram;

import com.schemabase.cli.DemoSchema;
import com.schemabase.generator.SqlGenerator;
import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.Table;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiagramTest {

    @Test
    void mermaidRelationPointsFromReferencedToReferencing() {
        String mermaid = new ErDiagram(DemoSchema.create()).generateMermaid();
        assertTrue(mermaid.contains("AUTORES ||--o{ LIVROS"), mermaid);
        assertTrue(mermaid.contains("PEDIDOS ||--o{ PEDIDO_ITENS"), mermaid);
        assertFalse(mermaid.contains("NOT NULL\n"), mermaid);
        assertTrue(mermaid.contains("integer id PK"), mermaid);
        assertTrue(mermaid.contains("integer autor_id FK"), mermaid);
    }

    @Test
    void mermaidSanitizesNames() {
        DatabaseSchema schema = new DatabaseSchema("x");
        Table t = new Table("minha tabela-1");
        t.addColumn(new Column("coluna com espaço", "DOUBLE PRECISION"));
        schema.addTable(t);
        String mermaid = new ErDiagram(schema).generateMermaid();
        assertTrue(mermaid.contains("MINHA_TABELA_1 {"), mermaid);
        assertTrue(mermaid.contains("double_precision coluna_com_espa_o"), mermaid);
    }

    @Test
    void htmlIsSelfContainedAndEscaped() {
        DatabaseSchema schema = DemoSchema.create();
        schema.setName("Livraria <script>alert(1)</script>");
        String html = new HtmlDiagram(schema, SqlGenerator.Dialect.POSTGRESQL).generate();
        assertTrue(html.contains("<!DOCTYPE html>"));
        assertFalse(html.contains("<script>alert(1)</script>"));
        assertTrue(html.contains("&lt;script&gt;"));
        assertFalse(html.contains("http://"));
        assertFalse(html.contains("https://"));
        assertTrue(html.contains("livros_autor_fk"));
        assertTrue(html.contains("CREATE TABLE"));
        assertTrue(html.contains("Nenhum problema encontrado"));
    }

    @Test
    void htmlShowsValidationProblems() {
        DatabaseSchema schema = new DatabaseSchema("quebrado");
        schema.addTable(new Table("vazia"));
        String html = new HtmlDiagram(schema, SqlGenerator.Dialect.MYSQL).generate();
        assertTrue(html.contains("[ERRO]"), html);
        assertTrue(html.contains("SQL não gerado"), html);
    }
}
