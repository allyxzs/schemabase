package com.schemabase.version;

import com.schemabase.model.ChangeEvent;
import com.schemabase.model.DatabaseSchema;

import java.time.LocalDateTime;

/**
 * Controla versões do esquema, registrando eventos de alteração.
 */
public class VersionManager {

    private final VersionHistory history;

    public VersionManager() {
        this.history = new VersionHistory();
    }

    public void recordChange(ChangeEvent.Type type, String tableName,
                             String description, String user) {
        ChangeEvent event = new ChangeEvent(type, tableName, description, user);
        history.addEvent(event);
    }

    public VersionHistory getHistory() {
        return history;
    }

    public String exportHistory() {
        StringBuilder sb = new StringBuilder();
        sb.append("Esquema: ").append("SchemaBase").append("\n");
        sb.append("Gerado em: ").append(LocalDateTime.now()).append("\n\n");
        for (ChangeEvent e : history.getEvents()) {
            sb.append("- ").append(e.getTimestamp()).append(" | ")
                    .append(e.getType()).append(" | ").append(e.getTableName())
                    .append(" | ").append(e.getDescription()).append("\n");
        }
        return sb.toString();
    }
}