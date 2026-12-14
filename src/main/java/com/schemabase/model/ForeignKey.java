package com.schemabase.model;

import java.util.Objects;

/** Representa uma chave estrangeira de uma coluna para outra tabela. */
public class ForeignKey {

    private String name;
    private String sourceTable;
    private String sourceColumn;
    private String targetSchema;
    private String targetTable;
    private String targetColumn;
    private OnDeleteAction onDelete = OnDeleteAction.NO_ACTION;
    private OnUpdateAction onUpdate = OnUpdateAction.NO_ACTION;

    public ForeignKey(String name) {
        this.name = Column.requireText(name, "nome da chave estrangeira");
    }

    public ForeignKey copy() {
        ForeignKey fk = new ForeignKey(name);
        fk.sourceTable = sourceTable;
        fk.sourceColumn = sourceColumn;
        fk.targetSchema = targetSchema;
        fk.targetTable = targetTable;
        fk.targetColumn = targetColumn;
        fk.onDelete = onDelete;
        fk.onUpdate = onUpdate;
        return fk;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = Column.requireText(name, "nome da chave estrangeira"); }
    public String getSourceTable() { return sourceTable; }
    public void setSourceTable(String sourceTable) { this.sourceTable = trimOrNull(sourceTable); }
    public String getSourceColumn() { return sourceColumn; }
    public void setSourceColumn(String sourceColumn) { this.sourceColumn = trimOrNull(sourceColumn); }
    public String getTargetSchema() { return targetSchema; }
    public void setTargetSchema(String targetSchema) { this.targetSchema = trimOrNull(targetSchema); }
    public String getTargetTable() { return targetTable; }
    public void setTargetTable(String targetTable) { this.targetTable = trimOrNull(targetTable); }
    public String getTargetColumn() { return targetColumn; }
    public void setTargetColumn(String targetColumn) { this.targetColumn = trimOrNull(targetColumn); }
    public OnDeleteAction getOnDelete() { return onDelete; }
    public void setOnDelete(OnDeleteAction onDelete) { this.onDelete = onDelete == null ? OnDeleteAction.NO_ACTION : onDelete; }
    public OnUpdateAction getOnUpdate() { return onUpdate; }
    public void setOnUpdate(OnUpdateAction onUpdate) { this.onUpdate = onUpdate == null ? OnUpdateAction.NO_ACTION : onUpdate; }

    private static String trimOrNull(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    public enum OnDeleteAction { NO_ACTION, CASCADE, SET_NULL, RESTRICT, SET_DEFAULT }
    public enum OnUpdateAction { NO_ACTION, CASCADE, SET_NULL, RESTRICT, SET_DEFAULT }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ForeignKey other = (ForeignKey) o;
        return name.equals(other.name)
                && Objects.equals(sourceTable, other.sourceTable)
                && Objects.equals(sourceColumn, other.sourceColumn)
                && Objects.equals(targetSchema, other.targetSchema)
                && Objects.equals(targetTable, other.targetTable)
                && Objects.equals(targetColumn, other.targetColumn)
                && onDelete == other.onDelete && onUpdate == other.onUpdate;
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, sourceTable, sourceColumn, targetSchema, targetTable, targetColumn, onDelete, onUpdate);
    }

    @Override
    public String toString() {
        return name + ": " + sourceTable + "." + sourceColumn + " -> " + targetTable + "." + targetColumn;
    }
}
