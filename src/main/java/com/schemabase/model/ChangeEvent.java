package com.schemabase.model;

import java.time.LocalDateTime;

/**
 * Representa um evento de alteração no esquema, usado para histórico e versionamento.
 */
public class ChangeEvent {

    public enum Type {
        CREATE_TABLE, ALTER_TABLE, DROP_TABLE,
        ADD_COLUMN, ALTER_COLUMN, DROP_COLUMN,
        ADD_FK, DROP_FK, ADD_INDEX, DROP_INDEX
    }

    private final Type type;
    private final String tableName;
    private final String description;
    private final LocalDateTime timestamp;
    private final String user;

    public ChangeEvent(Type type, String tableName, String description, String user) {
        this.type = type;
        this.tableName = tableName;
        this.description = description;
        this.timestamp = LocalDateTime.now();
        this.user = user;
    }

    public Type getType() {
        return type;
    }

    public String getTableName() {
        return tableName;
    }

    public String getDescription() {
        return description;
    }

    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    public String getUser() {
        return user;
    }

    @Override
    public String toString() {
        return timestamp + " | " + user + " | " + type + " | " + tableName + " | " + description;
    }
}