package com.schemabase.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Representa uma tabela do esquema de banco de dados.
 */
public class Table {

    private String name;
    private String schema;
    private final List<Column> columns;
    private final List<PrimaryKey> primaryKeys;
    private final List<ForeignKey> foreignKeys;
    private final List<UniqueConstraint> uniqueConstraints;

    public Table(String name) {
        this.name = name;
        this.schema = "public";
        this.columns = new ArrayList<>();
        this.primaryKeys = new ArrayList<>();
        this.foreignKeys = new ArrayList<>();
        this.uniqueConstraints = new ArrayList<>();
    }

    public Table(String name, String schema) {
        this.name = name;
        this.schema = schema;
        this.columns = new ArrayList<>();
        this.primaryKeys = new ArrayList<>();
        this.foreignKeys = new ArrayList<>();
        this.uniqueConstraints = new ArrayList<>();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSchema() {
        return schema;
    }

    public void setSchema(String schema) {
        this.schema = schema;
    }

    public List<Column> getColumns() {
        return columns;
    }

    public void addColumn(Column column) {
        columns.add(column);
    }

    public void removeColumn(Column column) {
        columns.remove(column);
    }

    public List<PrimaryKey> getPrimaryKeys() {
        return primaryKeys;
    }

    public void addPrimaryKey(PrimaryKey primaryKey) {
        primaryKeys.add(primaryKey);
    }

    public List<ForeignKey> getForeignKeys() {
        return foreignKeys;
    }

    public void addForeignKey(ForeignKey foreignKey) {
        foreignKeys.add(foreignKey);
    }

    public void removeForeignKey(ForeignKey foreignKey) {
        foreignKeys.remove(foreignKey);
    }

    public List<UniqueConstraint> getUniqueConstraints() {
        return uniqueConstraints;
    }

    public void addUniqueConstraint(UniqueConstraint uniqueConstraint) {
        uniqueConstraints.add(uniqueConstraint);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Table table = (Table) o;
        return Objects.equals(name, table.name) && Objects.equals(schema, table.schema);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, schema);
    }

    @Override
    public String toString() {
        return schema != null && !schema.isEmpty() ? schema + "." + name : name;
    }
}