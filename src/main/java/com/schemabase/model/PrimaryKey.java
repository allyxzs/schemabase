package com.schemabase.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Representa uma chave primária composta por uma ou mais colunas. */
public class PrimaryKey {

    private String name;
    private final List<String> columns;

    public PrimaryKey(String name) {
        this(name, List.of());
    }

    public PrimaryKey(String name, List<String> columns) {
        this.name = (name == null || name.isBlank()) ? null : name.trim();
        this.columns = new ArrayList<>();
        if (columns != null) columns.forEach(this::addColumn);
    }

    public PrimaryKey copy() { return new PrimaryKey(name, columns); }
    public String getName() { return name; }
    public void setName(String name) { this.name = (name == null || name.isBlank()) ? null : name.trim(); }
    public List<String> getColumns() { return Collections.unmodifiableList(columns); }
    public void addColumn(String column) { columns.add(Column.requireText(column, "coluna da chave primária")); }
    public boolean removeColumn(String column) { return columns.remove(column); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PrimaryKey other = (PrimaryKey) o;
        return Objects.equals(name, other.name) && columns.equals(other.columns);
    }

    @Override
    public int hashCode() { return Objects.hash(name, columns); }
    @Override
    public String toString() { return "PRIMARY KEY (" + String.join(", ", columns) + ")"; }
}
