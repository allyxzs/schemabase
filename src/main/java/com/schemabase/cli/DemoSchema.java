package com.schemabase.cli;

import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.ForeignKey;
import com.schemabase.model.Index;
import com.schemabase.model.PrimaryKey;
import com.schemabase.model.Table;
import com.schemabase.model.UniqueConstraint;

import java.util.List;

/** Esquema de demonstração (uma livraria) usado pela CLI e pela tela inicial. */
public final class DemoSchema {

    private DemoSchema() { }

    public static DatabaseSchema create() {
        DatabaseSchema schema = new DatabaseSchema("Livraria");

        Table autores = new Table("autores");
        autores.addColumn(autoId());
        autores.addColumn(varchar("nome", 120, false));
        autores.addColumn(varchar("email", 255, false));
        autores.addColumn(new Column("nascimento", "DATE"));
        autores.addPrimaryKey(pk("autores_pkey", "id"));
        autores.addUniqueConstraint(new UniqueConstraint("uq_autores_email", List.of("email")));

        Table livros = new Table("livros");
        livros.addColumn(autoId());
        livros.addColumn(varchar("titulo", 200, false));
        livros.addColumn(varchar("isbn", 13, false));
        Column preco = new Column("preco", "DECIMAL", false);
        preco.setPrecision(10);
        preco.setScale(2);
        preco.setDefaultValue("0");
        livros.addColumn(preco);
        Column estoque = new Column("estoque", "INTEGER", false);
        estoque.setDefaultValue("0");
        livros.addColumn(estoque);
        livros.addColumn(new Column("autor_id", "INTEGER", false));
        livros.addPrimaryKey(pk("livros_pkey", "id"));
        livros.addUniqueConstraint(new UniqueConstraint("uq_livros_isbn", List.of("isbn")));
        livros.addIndex(new Index("ix_livros_titulo", List.of("titulo"), false));
        livros.addForeignKey(fk("livros_autor_fk", "livros", "autor_id", "autores",
                ForeignKey.OnDeleteAction.RESTRICT));

        Table clientes = new Table("clientes");
        clientes.addColumn(autoId());
        clientes.addColumn(varchar("nome", 120, false));
        clientes.addColumn(varchar("email", 255, false));
        Column ativo = new Column("ativo", "BOOLEAN", false);
        ativo.setDefaultValue("true");
        clientes.addColumn(ativo);
        clientes.addPrimaryKey(pk("clientes_pkey", "id"));
        clientes.addUniqueConstraint(new UniqueConstraint("uq_clientes_email", List.of("email")));

        Table pedidos = new Table("pedidos");
        pedidos.addColumn(autoId());
        pedidos.addColumn(new Column("cliente_id", "INTEGER", false));
        Column total = new Column("total", "DECIMAL", false);
        total.setPrecision(12);
        total.setScale(2);
        pedidos.addColumn(total);
        Column criado = new Column("criado_em", "TIMESTAMP", false);
        criado.setDefaultValue("now()");
        pedidos.addColumn(criado);
        pedidos.addPrimaryKey(pk("pedidos_pkey", "id"));
        pedidos.addIndex(new Index("ix_pedidos_cliente", List.of("cliente_id"), false));
        pedidos.addForeignKey(fk("pedidos_cliente_fk", "pedidos", "cliente_id", "clientes",
                ForeignKey.OnDeleteAction.CASCADE));

        Table itens = new Table("pedido_itens");
        itens.addColumn(new Column("pedido_id", "INTEGER", false));
        itens.addColumn(new Column("livro_id", "INTEGER", false));
        Column quantidade = new Column("quantidade", "INTEGER", false);
        quantidade.setDefaultValue("1");
        itens.addColumn(quantidade);
        PrimaryKey itensPk = new PrimaryKey("pedido_itens_pkey", List.of("pedido_id", "livro_id"));
        itens.addPrimaryKey(itensPk);
        itens.addForeignKey(fk("itens_pedido_fk", "pedido_itens", "pedido_id", "pedidos",
                ForeignKey.OnDeleteAction.CASCADE));
        itens.addForeignKey(fk("itens_livro_fk", "pedido_itens", "livro_id", "livros",
                ForeignKey.OnDeleteAction.RESTRICT));

        schema.addTable(autores);
        schema.addTable(livros);
        schema.addTable(clientes);
        schema.addTable(pedidos);
        schema.addTable(itens);
        return schema;
    }

    /** Versão "antes" da livraria, para demonstrar a migração. */
    public static DatabaseSchema createBefore() {
        DatabaseSchema schema = create();
        schema.setName("Livraria (antes)");
        Table livros = schema.findTable("livros");
        livros.removeColumn("estoque");
        Column titulo = livros.findColumn("titulo");
        titulo.setLength(80);
        Table clientes = schema.findTable("clientes");
        clientes.removeColumn("ativo");
        Table legado = new Table("catalogo_legado");
        legado.addColumn(autoId());
        legado.addColumn(varchar("descricao", 60, true));
        legado.addPrimaryKey(pk("catalogo_legado_pkey", "id"));
        schema.addTable(legado);
        return schema;
    }

    private static Column autoId() {
        Column id = new Column("id", "INTEGER", false);
        id.setAutoIncrement(true);
        return id;
    }

    private static Column varchar(String name, int length, boolean nullable) {
        Column column = new Column(name, "VARCHAR", nullable);
        column.setLength(length);
        return column;
    }

    private static PrimaryKey pk(String name, String column) {
        return new PrimaryKey(name, List.of(column));
    }

    private static ForeignKey fk(String name, String sourceTable, String sourceColumn,
                                 String targetTable, ForeignKey.OnDeleteAction onDelete) {
        ForeignKey fk = new ForeignKey(name);
        fk.setSourceTable(sourceTable);
        fk.setSourceColumn(sourceColumn);
        fk.setTargetTable(targetTable);
        fk.setTargetColumn("id");
        fk.setOnDelete(onDelete);
        return fk;
    }
}
