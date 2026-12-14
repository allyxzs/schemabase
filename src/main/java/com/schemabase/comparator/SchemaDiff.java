package com.schemabase.comparator;

import com.schemabase.model.Table;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Representa as diferenças entre dois esquemas. */
public class SchemaDiff {

    private final List<Table> createdTables = new ArrayList<>();
    private final List<Table> droppedTables = new ArrayList<>();
    private final List<TableDiff> alteredTables = new ArrayList<>();

    public List<Table> getCreatedTables() { return Collections.unmodifiableList(createdTables); }
    public List<Table> getDroppedTables() { return Collections.unmodifiableList(droppedTables); }
    public List<TableDiff> getAlteredTables() { return Collections.unmodifiableList(alteredTables); }

    void addCreated(Table t) { createdTables.add(t); }
    void addDropped(Table t) { droppedTables.add(t); }
    void addAltered(TableDiff d) { alteredTables.add(d); }

    public boolean hasChanges() {
        return !createdTables.isEmpty() || !droppedTables.isEmpty() || !alteredTables.isEmpty();
    }

    /** Resumo em pt-BR, uma linha por alteração. */
    public List<String> summary() {
        List<String> lines = new ArrayList<>();
        createdTables.forEach(t -> lines.add("Criar tabela " + t.qualifiedName()));
        droppedTables.forEach(t -> lines.add("Remover tabela " + t.qualifiedName() + " (destrutivo)"));
        for (TableDiff diff : alteredTables) {
            String q = diff.getAfter().qualifiedName();
            diff.getAddedColumns().forEach(c -> lines.add("Adicionar coluna " + q + "." + c.getName()));
            diff.getDroppedColumns().forEach(c -> lines.add("Remover coluna " + q + "." + c.getName() + " (destrutivo)"));
            diff.getAlteredColumns().forEach(c -> lines.add("Alterar coluna " + q + "." + c.describe()));
            if (diff.getDroppedPrimaryKey() != null) lines.add("Remover chave primária de " + q);
            if (diff.getAddedPrimaryKey() != null) lines.add("Adicionar chave primária em " + q);
            diff.getAddedUniqueConstraints().forEach(uc -> lines.add("Adicionar UNIQUE " + uc + " em " + q));
            diff.getDroppedUniqueConstraints().forEach(uc -> lines.add("Remover UNIQUE " + uc + " de " + q));
            diff.getAddedForeignKeys().forEach(fk -> lines.add("Adicionar chave estrangeira " + fk.getName() + " em " + q));
            diff.getDroppedForeignKeys().forEach(fk -> lines.add("Remover chave estrangeira " + fk.getName() + " de " + q));
            diff.getAddedIndexes().forEach(ix -> lines.add("Criar índice " + ix.getName() + " em " + q));
            diff.getDroppedIndexes().forEach(ix -> lines.add("Remover índice " + ix.getName() + " de " + q));
        }
        return lines;
    }
}
