package com.schemabase.diagram;

import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.ForeignKey;
import com.schemabase.model.Table;

import java.util.ArrayList;
import java.util.List;

/**
 * Gera um diagrama ER textual (Mermaid) a partir de um esquema de banco de dados.
 */
public class ErDiagram {

    private final DatabaseSchema schema;

    public ErDiagram(DatabaseSchema schema) {
        this.schema = schema;
    }

    public String generateMermaid() {
        StringBuilder sb = new StringBuilder();
        sb.append("erDiagram\n");

        for (Table table : schema.getTables()) {
            String alias = table.getName().toUpperCase();
            sb.append("    ").append(alias).append(" {\n");
            for (Column col : table.getColumns()) {
                sb.append("        ").append(col.getDataType()).append(" ")
                        .append(col.getName());
                if (!col.isNullable()) {
                    sb.append(" NOT NULL");
                }
                sb.append("\n");
            }
            sb.append("    }\n");
        }

        sb.append("\n");

        for (Table table : schema.getTables()) {
            String alias = table.getName().toUpperCase();
            for (ForeignKey fk : table.getForeignKeys()) {
                String targetAlias = fk.getTargetTable().toUpperCase();
                sb.append("    ").append(alias).append(" ||--o{ ")
                        .append(targetAlias).append(" : \"").append(fk.getName()).append("\"\n");
            }
        }

        return sb.toString();
    }
}