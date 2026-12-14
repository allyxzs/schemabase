package com.schemabase.version;

import com.schemabase.model.ChangeEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/** Gerencia o histórico de alterações do esquema de banco de dados. */
public class VersionHistory {

    private final List<ChangeEvent> events = new ArrayList<>();

    public void addEvent(ChangeEvent event) {
        events.add(Objects.requireNonNull(event, "evento"));
    }

    public List<ChangeEvent> getEvents() { return Collections.unmodifiableList(events); }
    public void clear() { events.clear(); }
    public int size() { return events.size(); }
}
