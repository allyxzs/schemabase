package com.schemabase.model;

import java.time.LocalDateTime;
import java.util.Objects;

/** Representa um evento de alteração no esquema, usado para histórico e versionamento. */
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
        this(type, tableName, description, user, LocalDateTime.now());
    }

    public ChangeEvent(Type type, String tableName, String description, String user, LocalDateTime timestamp) {
        this.type = Objects.requireNonNull(type, "tipo do evento");
        this.tableName = Column.requireText(tableName, "tabela do evento");
        this.description = description == null ? "" : description.trim();
        this.user = (user == null || user.isBlank()) ? "desconhecido" : user.trim();
        this.timestamp = timestamp == null ? LocalDateTime.now() : timestamp;
    }

    public Type getType() { return type; }
    public String getTableName() { return tableName; }
    public String getDescription() { return description; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public String getUser() { return user; }

    /** Texto em uma única linha (quebras de linha viram espaços, sem forjar registros). */
    @Override
    public String toString() {
        return timestamp + " | " + oneLine(user) + " | " + type + " | "
                + oneLine(tableName) + " | " + oneLine(description);
    }

    static String oneLine(String value) {
        return value == null ? "" : value.replaceAll("[\\r\\n]+", " ");
    }
}
