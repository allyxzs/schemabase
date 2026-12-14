package com.schemabase.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Representa uma tabela do esquema de banco de dados. */
public class Table {

    private String name;
    private String schema;
    private final List<Column> columns = new ArrayList<>();
    private final List<PrimaryKey> primaryKeys = new ArrayList<>();
    private final List<ForeignKey> foreignKeys = new ArrayList<>();
    private final List<UniqueConstraint> uniqueConstraints = new ArrayList<>();
    private final List<Index> indexes = new ArrayList<>();

    public Table(String name) {
        this(name, "public");
    }

    public Table(String name, String schema) {
        this.name = Column.requireText(name, "nome da tabela");
        this.schema = (schema == null || schema.isBlank()) ? null : schema.trim();
    }

    public Table copy() {
        Table t = new Table(name, schema);
        columns.forEach(c -> t.columns.add(c.copy()));
        primaryKeys.forEach(pk -> t.primaryKeys.add(pk.copy()));
        foreignKeys.forEach(fk -> t.foreignKeys.add(fk.copy()));
        uniqueConstraints.forEach(uc -> t.uniqueConstraints.add(uc.copy()));
        indexes.forEach(ix -> t.indexes.add(ix.copy()));
        return t;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = Column.requireText(name, "nome da tabela"); }
    public String getSchema() { return schema; }
    public void setSchema(String schema) { this.schema = (schema == null || schema.isBlank()) ? null : schema.trim(); }

    /** Identidade qualificada "schema.nome" (ou só o nome, sem schema). */
    public String qualifiedName() {
        return schema != null ? schema + "." + name : name;
    }

    public List<Column> getColumns() { return Collections.unmodifiableList(columns); }
    public void addColumn(Column column) { columns.add(Objects.requireNonNull(column, "coluna")); }
    public boolean removeColumn(Column column) { return columns.remove(column); }
    public boolean removeColumn(String columnName) {
        return columns.removeIf(c -> c.getName().equalsIgnoreCase(columnName));
    }
    public Column findColumn(String columnName) {
        if (columnName == null) return null;
        for (Column c : columns) {
            if (c.getName().equals(columnName)) return c;
        }
        for (Column c : columns) {
            if (c.getName().equalsIgnoreCase(columnName)) return c;
        }
        return null;
    }

    public List<PrimaryKey> getPrimaryKeys() { return Collections.unmodifiableList(primaryKeys); }
    public void addPrimaryKey(PrimaryKey primaryKey) { primaryKeys.add(Objects.requireNonNull(primaryKey, "chave primária")); }
    public boolean removePrimaryKey(PrimaryKey primaryKey) { return primaryKeys.remove(primaryKey); }
    /** A chave primária única da tabela, ou null se não houver (ou houver mais de uma inválida). */
    public PrimaryKey getPrimaryKey() { return primaryKeys.size() == 1 ? primaryKeys.get(0) : null; }
    public boolean isPrimaryKeyColumn(String columnName) {
        return primaryKeys.stream().anyMatch(pk -> pk.getColumns().stream()
                .anyMatch(c -> c.equalsIgnoreCase(columnName)));
    }

    public List<ForeignKey> getForeignKeys() { return Collections.unmodifiableList(foreignKeys); }
    public void addForeignKey(ForeignKey foreignKey) { foreignKeys.add(Objects.requireNonNull(foreignKey, "chave estrangeira")); }
    public boolean removeForeignKey(ForeignKey foreignKey) { return foreignKeys.remove(foreignKey); }

    public List<UniqueConstraint> getUniqueConstraints() { return Collections.unmodifiableList(uniqueConstraints); }
    public void addUniqueConstraint(UniqueConstraint uc) { uniqueConstraints.add(Objects.requireNonNull(uc, "restrição única")); }
    public boolean removeUniqueConstraint(UniqueConstraint uc) { return uniqueConstraints.remove(uc); }

    public List<Index> getIndexes() { return Collections.unmodifiableList(indexes); }
    public void addIndex(Index index) { indexes.add(Objects.requireNonNull(index, "índice")); }
    public boolean removeIndex(Index index) { return indexes.remove(index); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Table other = (Table) o;
        return name.equals(other.name) && Objects.equals(schema, other.schema)
                && columns.equals(other.columns) && primaryKeys.equals(other.primaryKeys)
                && foreignKeys.equals(other.foreignKeys)
                && uniqueConstraints.equals(other.uniqueConstraints)
                && indexes.equals(other.indexes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, schema, columns, primaryKeys, foreignKeys, uniqueConstraints, indexes);
    }

    @Override
    public String toString() { return qualifiedName(); }
}
