package com.schemabase.model;

/**
 * Representa uma chave estrangeira entre duas tabelas.
 */
public class ForeignKey {

    private String name;
    private String sourceTable;
    private String sourceColumn;
    private String targetTable;
    private String targetColumn;
    private OnDeleteAction onDelete;
    private OnUpdateAction onUpdate;

    public ForeignKey(String name) {
        this.name = name;
        this.onDelete = OnDeleteAction.NO_ACTION;
        this.onUpdate = OnUpdateAction.NO_ACTION;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getSourceTable() {
        return sourceTable;
    }

    public void setSourceTable(String sourceTable) {
        this.sourceTable = sourceTable;
    }

    public String getSourceColumn() {
        return sourceColumn;
    }

    public void setSourceColumn(String sourceColumn) {
        this.sourceColumn = sourceColumn;
    }

    public String getTargetTable() {
        return targetTable;
    }

    public void setTargetTable(String targetTable) {
        this.targetTable = targetTable;
    }

    public String getTargetColumn() {
        return targetColumn;
    }

    public void setTargetColumn(String targetColumn) {
        this.targetColumn = targetColumn;
    }

    public OnDeleteAction getOnDelete() {
        return onDelete;
    }

    public void setOnDelete(OnDeleteAction onDelete) {
        this.onDelete = onDelete;
    }

    public OnUpdateAction getOnUpdate() {
        return onUpdate;
    }

    public void setOnUpdate(OnUpdateAction onUpdate) {
        this.onUpdate = onUpdate;
    }

    public enum OnDeleteAction {
        NO_ACTION, CASCADE, SET_NULL, RESTRICT, SET_DEFAULT
    }

    public enum OnUpdateAction {
        NO_ACTION, CASCADE, SET_NULL, RESTRICT, SET_DEFAULT
    }
}