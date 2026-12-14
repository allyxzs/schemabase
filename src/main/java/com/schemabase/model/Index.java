package com.schemabase.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Representa um índice (único ou não) sobre uma ou mais colunas. */
public class Index {

    private String name;
    private final List<String> columns;
    private boolean unique;

    public Index(String name, List<String> columns, boolean unique) {
        this.name = Column.requireText(name, "nome do índice");
        this.columns = new ArrayList<>();
        if (columns != null) columns.forEach(this::addColumn);
        this.unique = unique;
    }

    public Index copy() { return new Index(name, columns, unique); }
    public String getName() { return name; }
    public void setName(String name) { this.name = Column.requireText(name, "nome do índice"); }
    public List<String> getColumns() { return Collections.unmodifiableList(columns); }
    public void addColumn(String column) { columns.add(Column.requireText(column, "coluna do índice")); }
    public boolean isUnique() { return unique; }
    public void setUnique(boolean unique) { this.unique = unique; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Index other = (Index) o;
        return unique == other.unique && name.equals(other.name) && columns.equals(other.columns);
    }

    @Override
    public int hashCode() { return Objects.hash(name, columns, unique); }
    @Override
    public String toString() {
        return (unique ? "UNIQUE INDEX " : "INDEX ") + name + " (" + String.join(", ", columns) + ")";
    }
}
