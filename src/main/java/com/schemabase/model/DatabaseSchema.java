package com.schemabase.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Representa um esquema completo de banco de dados contendo múltiplas tabelas.
 */
public class DatabaseSchema {

    private String name;
    private final List<Table> tables;

    public DatabaseSchema(String name) {
        this.name = name;
        this.tables = new ArrayList<>();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<Table> getTables() {
        return tables;
    }

    public void addTable(Table table) {
        tables.add(table);
    }

    public void removeTable(Table table) {
        tables.remove(table);
    }

    public Table findTable(String name) {
        for (Table t : tables) {
            if (t.getName().equals(name)) {
                return t;
            }
        }
        return null;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DatabaseSchema that = (DatabaseSchema) o;
        return Objects.equals(name, that.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name);
    }
}