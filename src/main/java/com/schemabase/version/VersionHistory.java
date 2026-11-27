package com.schemabase.version;

import com.schemabase.model.ChangeEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Gerencia o histórico de alterações do esquema de banco de dados.
 */
public class VersionHistory {

    private final List<ChangeEvent> events = new ArrayList<>();

    public void addEvent(ChangeEvent event) {
        events.add(event);
    }

    public List<ChangeEvent> getEvents() {
        return events;
    }

    public void clear() {
        events.clear();
    }

    public int size() {
        return events.size();
    }
}