package com.schemabase.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Representa uma restrição de unicidade em uma ou mais colunas.
 */
public class UniqueConstraint {

    private String name;
    private final List<String> columns;

    public UniqueConstraint(String name) {
        this.name = name;
        this.columns = new ArrayList<>();
    }

    public UniqueConstraint(String name, List<String> columns) {
        this.name = name;
        this.columns = new ArrayList<>(columns);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<String> getColumns() {
        return columns;
    }

    public void addColumn(String column) {
        columns.add(column);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        UniqueConstraint that = (UniqueConstraint) o;
        return Objects.equals(name, that.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name);
    }
}