package com.schemabase.version;

import com.schemabase.model.ChangeEvent;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Controla versões do esquema, registrando eventos de alteração. */
public class VersionManager {

    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final VersionHistory history = new VersionHistory();
    private String schemaName = "SchemaBase";

    public VersionManager() { }

    public VersionManager(String schemaName) {
        setSchemaName(schemaName);
    }

    public void setSchemaName(String schemaName) {
        this.schemaName = (schemaName == null || schemaName.isBlank()) ? "SchemaBase" : schemaName.trim();
    }

    public String getSchemaName() { return schemaName; }

    public void recordChange(ChangeEvent.Type type, String tableName, String description, String user) {
        history.addEvent(new ChangeEvent(type, tableName, description, user));
    }

    public VersionHistory getHistory() { return history; }

    public String exportHistory() {
        StringBuilder sb = new StringBuilder();
        sb.append("Esquema: ").append(schemaName.replaceAll("[\\r\\n]+", " ")).append('\n');
        sb.append("Gerado em: ").append(LocalDateTime.now().format(FORMAT)).append("\n\n");
        if (history.size() == 0) {
            sb.append("Nenhuma alteração registrada.\n");
        }
        for (ChangeEvent e : history.getEvents()) {
            sb.append("- ").append(e.getTimestamp().format(FORMAT))
                    .append(" | ").append(e.getUser())
                    .append(" | ").append(e.getType())
                    .append(" | ").append(e.getTableName())
                    .append(" | ").append(e.getDescription().replaceAll("[\\r\\n]+", " "))
                    .append('\n');
        }
        return sb.toString();
    }
}
