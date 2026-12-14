package com.schemabase.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Representa um esquema completo de banco de dados contendo múltiplas tabelas. */
public class DatabaseSchema {

    private String name;
    private final List<Table> tables = new ArrayList<>();

    public DatabaseSchema(String name) {
        this.name = Column.requireText(name, "nome do esquema");
    }

    public DatabaseSchema copy() {
        DatabaseSchema s = new DatabaseSchema(name);
        tables.forEach(t -> s.tables.add(t.copy()));
        return s;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = Column.requireText(name, "nome do esquema"); }
    public List<Table> getTables() { return Collections.unmodifiableList(tables); }
    public void addTable(Table table) { tables.add(Objects.requireNonNull(table, "tabela")); }
    public boolean removeTable(Table table) { return tables.remove(table); }

    /** Busca por nome simples (primeira correspondência, sem distinguir caixa). */
    public Table findTable(String name) {
        if (name == null) return null;
        for (Table t : tables) {
            if (t.getName().equals(name)) return t;
        }
        for (Table t : tables) {
            if (t.getName().equalsIgnoreCase(name)) return t;
        }
        return null;
    }

    /** Busca por schema + nome (schema null casa com qualquer um). */
    public Table findTable(String schema, String name) {
        if (name == null) return null;
        for (Table t : tables) {
            if (t.getName().equalsIgnoreCase(name)
                    && (schema == null || schema.equalsIgnoreCase(t.getSchema()))) {
                return t;
            }
        }
        return null;
    }

    public int columnCount() {
        return tables.stream().mapToInt(t -> t.getColumns().size()).sum();
    }

    public int foreignKeyCount() {
        return tables.stream().mapToInt(t -> t.getForeignKeys().size()).sum();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DatabaseSchema other = (DatabaseSchema) o;
        return name.equals(other.name) && tables.equals(other.tables);
    }

    @Override
    public int hashCode() { return Objects.hash(name, tables); }
    @Override
    public String toString() { return name + " (" + tables.size() + " tabelas)"; }
}
