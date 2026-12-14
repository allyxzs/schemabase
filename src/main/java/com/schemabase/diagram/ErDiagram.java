package com.schemabase.diagram;

import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.ForeignKey;
import com.schemabase.model.Table;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Gera um diagrama ER textual (Mermaid) a partir de um esquema.
 * A relação sai da tabela referenciada para a que referencia
 * ({@code USERS ||--o{ POSTS}: um usuário tem muitos posts), com
 * cardinalidade opcional quando a chave estrangeira aceita NULL e
 * um-para-um quando a coluna é única ou chave primária.
 */
public class ErDiagram {

    private final DatabaseSchema schema;

    public ErDiagram(DatabaseSchema schema) {
        this.schema = schema;
    }

    public String generateMermaid() {
        Map<Table, String> aliases = aliases();
        StringBuilder sb = new StringBuilder("erDiagram\n");
        for (Table table : schema.getTables()) {
            sb.append("    ").append(aliases.get(table)).append(" {\n");
            for (Column col : table.getColumns()) {
                sb.append("        ").append(mermaidType(col)).append(' ')
                        .append(sanitize(col.getName()).toLowerCase(Locale.ROOT));
                String key = keyMarker(table, col);
                if (key != null) sb.append(' ').append(key);
                if (!col.isNullable()) sb.append(" \"NOT NULL\"");
                sb.append('\n');
            }
            sb.append("    }\n");
        }
        boolean anyRelation = schema.getTables().stream().anyMatch(t -> !t.getForeignKeys().isEmpty());
        if (anyRelation) sb.append('\n');
        for (Table table : schema.getTables()) {
            for (ForeignKey fk : table.getForeignKeys()) {
                Table target = fk.getTargetTable() == null ? null
                        : schema.findTable(fk.getTargetSchema(), fk.getTargetTable());
                String targetAlias = target != null ? aliases.get(target)
                        : sanitize(fk.getTargetTable() == null ? "desconhecida" : fk.getTargetTable())
                                .toUpperCase(Locale.ROOT);
                Column source = fk.getSourceColumn() == null ? null : table.findColumn(fk.getSourceColumn());
                boolean optional = source != null && source.isNullable();
                boolean oneToOne = source != null
                        && ((table.getPrimaryKey() != null && table.getPrimaryKey().getColumns().size() == 1
                                && table.getPrimaryKey().getColumns().get(0).equalsIgnoreCase(source.getName()))
                        || table.getUniqueConstraints().stream().anyMatch(uc -> uc.getColumns().size() == 1
                                && uc.getColumns().get(0).equalsIgnoreCase(source.getName())));
                String left = optional ? "|o" : "||";
                String right = oneToOne ? "||" : "o{";
                sb.append("    ").append(targetAlias).append(' ').append(left).append("--").append(right)
                        .append(' ').append(aliases.get(table))
                        .append(" : \"").append(fk.getName().replace("\"", "'")).append("\"\n");
            }
        }
        return sb.toString();
    }

    private Map<Table, String> aliases() {
        Map<Table, String> aliases = new HashMap<>();
        Map<String, Integer> counts = new HashMap<>();
        for (Table table : schema.getTables()) {
            String base = sanitize(table.getName()).toUpperCase(Locale.ROOT);
            int count = counts.merge(base, 1, Integer::sum);
            aliases.put(table, count == 1 ? base : base + "_" + count);
        }
        return aliases;
    }

    private String keyMarker(Table table, Column col) {
        if (table.isPrimaryKeyColumn(col.getName())) return "PK";
        boolean fk = table.getForeignKeys().stream()
                .anyMatch(f -> f.getSourceColumn() != null && f.getSourceColumn().equalsIgnoreCase(col.getName()));
        if (fk) return "FK";
        boolean uk = table.getUniqueConstraints().stream().anyMatch(uc -> uc.getColumns().size() == 1
                && uc.getColumns().get(0).equalsIgnoreCase(col.getName()));
        return uk ? "UK" : null;
    }

    private String mermaidType(Column col) {
        return col.getDataType().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
    }

    private String sanitize(String name) {
        String clean = name.replaceAll("[^A-Za-z0-9_]", "_");
        if (clean.isEmpty() || Character.isDigit(clean.charAt(0))) clean = "t_" + clean;
        return clean;
    }
}
