package com.schemabase.io;

import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.ForeignKey;
import com.schemabase.model.Index;
import com.schemabase.model.PrimaryKey;
import com.schemabase.model.Table;
import com.schemabase.model.UniqueConstraint;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Salva e carrega um projeto SchemaBase em JSON (formato próprio,
 * versionado e legível). Sem dependências externas.
 */
public class SchemaJson {

    public static final int FORMAT_VERSION = 1;

    public String write(DatabaseSchema schema) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"format\": \"schemabase\",\n  \"version\": ").append(FORMAT_VERSION).append(",\n");
        sb.append("  \"name\": ").append(str(schema.getName())).append(",\n  \"tables\": [");
        List<Table> tables = schema.getTables();
        for (int i = 0; i < tables.size(); i++) {
            Table t = tables.get(i);
            sb.append(i == 0 ? "\n" : ",\n");
            sb.append("    {\n      \"name\": ").append(str(t.getName()));
            if (t.getSchema() != null) sb.append(",\n      \"schema\": ").append(str(t.getSchema()));
            sb.append(",\n      \"columns\": [");
            for (int j = 0; j < t.getColumns().size(); j++) {
                Column c = t.getColumns().get(j);
                sb.append(j == 0 ? "\n" : ",\n");
                sb.append("        {\"name\": ").append(str(c.getName()))
                        .append(", \"type\": ").append(str(c.getDataType()))
                        .append(", \"nullable\": ").append(c.isNullable());
                if (c.getLength() != null) sb.append(", \"length\": ").append(c.getLength());
                if (c.getPrecision() != null) sb.append(", \"precision\": ").append(c.getPrecision());
                if (c.getScale() != null) sb.append(", \"scale\": ").append(c.getScale());
                if (c.getDefaultValue() != null) sb.append(", \"default\": ").append(str(c.getDefaultValue()));
                if (c.isAutoIncrement()) sb.append(", \"autoIncrement\": true");
                sb.append('}');
            }
            sb.append(t.getColumns().isEmpty() ? "]" : "\n      ]");
            if (t.getPrimaryKey() != null) {
                sb.append(",\n      \"primaryKey\": {\"name\": ").append(str(t.getPrimaryKey().getName()))
                        .append(", \"columns\": ").append(strArray(t.getPrimaryKey().getColumns())).append('}');
            }
            if (!t.getUniqueConstraints().isEmpty()) {
                sb.append(",\n      \"uniqueConstraints\": [");
                for (int j = 0; j < t.getUniqueConstraints().size(); j++) {
                    UniqueConstraint uc = t.getUniqueConstraints().get(j);
                    sb.append(j == 0 ? "" : ", ");
                    sb.append("{\"name\": ").append(str(uc.getName()))
                            .append(", \"columns\": ").append(strArray(uc.getColumns())).append('}');
                }
                sb.append(']');
            }
            if (!t.getIndexes().isEmpty()) {
                sb.append(",\n      \"indexes\": [");
                for (int j = 0; j < t.getIndexes().size(); j++) {
                    Index ix = t.getIndexes().get(j);
                    sb.append(j == 0 ? "" : ", ");
                    sb.append("{\"name\": ").append(str(ix.getName()))
                            .append(", \"columns\": ").append(strArray(ix.getColumns()))
                            .append(", \"unique\": ").append(ix.isUnique()).append('}');
                }
                sb.append(']');
            }
            if (!t.getForeignKeys().isEmpty()) {
                sb.append(",\n      \"foreignKeys\": [");
                for (int j = 0; j < t.getForeignKeys().size(); j++) {
                    ForeignKey fk = t.getForeignKeys().get(j);
                    sb.append(j == 0 ? "\n" : ",\n");
                    sb.append("        {\"name\": ").append(str(fk.getName()))
                            .append(", \"sourceColumn\": ").append(str(fk.getSourceColumn()))
                            .append(", \"targetSchema\": ").append(str(fk.getTargetSchema()))
                            .append(", \"targetTable\": ").append(str(fk.getTargetTable()))
                            .append(", \"targetColumn\": ").append(str(fk.getTargetColumn()))
                            .append(", \"onDelete\": ").append(str(fk.getOnDelete().name()))
                            .append(", \"onUpdate\": ").append(str(fk.getOnUpdate().name()))
                            .append('}');
                }
                sb.append("\n      ]");
            }
            sb.append("\n    }");
        }
        sb.append(tables.isEmpty() ? "]\n}\n" : "\n  ]\n}\n");
        return sb.toString();
    }

    public void save(DatabaseSchema schema, Path path) throws IOException {
        Files.writeString(path, write(schema), StandardCharsets.UTF_8);
    }

    public DatabaseSchema load(Path path) throws IOException {
        return read(Files.readString(path, StandardCharsets.UTF_8));
    }

    @SuppressWarnings("unchecked")
    public DatabaseSchema read(String json) {
        Object parsed = new Parser(json).parse();
        if (!(parsed instanceof Map)) {
            throw new IllegalArgumentException("Arquivo de projeto inválido: esperado um objeto JSON.");
        }
        Map<String, Object> root = (Map<String, Object>) parsed;
        if (!"schemabase".equals(root.get("format"))) {
            throw new IllegalArgumentException("Arquivo de projeto inválido: campo \"format\" não é \"schemabase\".");
        }
        DatabaseSchema schema = new DatabaseSchema(text(root, "name", "Sem nome"));
        for (Object item : list(root, "tables")) {
            Map<String, Object> tm = (Map<String, Object>) item;
            Table table = new Table(text(tm, "name", null), text(tm, "schema", null));
            for (Object cItem : list(tm, "columns")) {
                Map<String, Object> cm = (Map<String, Object>) cItem;
                Column column = new Column(text(cm, "name", null), text(cm, "type", null),
                        bool(cm, "nullable", true));
                column.setLength(integer(cm, "length"));
                column.setPrecision(integer(cm, "precision"));
                column.setScale(integer(cm, "scale"));
                column.setDefaultValue(text(cm, "default", null));
                column.setAutoIncrement(bool(cm, "autoIncrement", false));
                table.addColumn(column);
            }
            Object pk = tm.get("primaryKey");
            if (pk instanceof Map) {
                Map<String, Object> pkm = (Map<String, Object>) pk;
                table.addPrimaryKey(new PrimaryKey(text(pkm, "name", null), texts(pkm, "columns")));
            }
            for (Object uItem : list(tm, "uniqueConstraints")) {
                Map<String, Object> um = (Map<String, Object>) uItem;
                table.addUniqueConstraint(new UniqueConstraint(text(um, "name", null), texts(um, "columns")));
            }
            for (Object iItem : list(tm, "indexes")) {
                Map<String, Object> im = (Map<String, Object>) iItem;
                table.addIndex(new Index(text(im, "name", null), texts(im, "columns"), bool(im, "unique", false)));
            }
            for (Object fItem : list(tm, "foreignKeys")) {
                Map<String, Object> fm = (Map<String, Object>) fItem;
                ForeignKey fk = new ForeignKey(text(fm, "name", null));
                fk.setSourceTable(table.getName());
                fk.setSourceColumn(text(fm, "sourceColumn", null));
                fk.setTargetSchema(text(fm, "targetSchema", null));
                fk.setTargetTable(text(fm, "targetTable", null));
                fk.setTargetColumn(text(fm, "targetColumn", null));
                fk.setOnDelete(action(ForeignKey.OnDeleteAction.class, text(fm, "onDelete", null),
                        ForeignKey.OnDeleteAction.NO_ACTION));
                fk.setOnUpdate(action(ForeignKey.OnUpdateAction.class, text(fm, "onUpdate", null),
                        ForeignKey.OnUpdateAction.NO_ACTION));
                table.addForeignKey(fk);
            }
            schema.addTable(table);
        }
        return schema;
    }

    private <E extends Enum<E>> E action(Class<E> type, String value, E fallback) {
        if (value == null) return fallback;
        try {
            return Enum.valueOf(type, value.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }

    private String text(Map<String, Object> map, String key, String fallback) {
        Object value = map.get(key);
        return value instanceof String s ? s : fallback;
    }

    private boolean bool(Map<String, Object> map, String key, boolean fallback) {
        Object value = map.get(key);
        return value instanceof Boolean b ? b : fallback;
    }

    private Integer integer(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value instanceof Number n ? n.intValue() : null;
    }

    @SuppressWarnings("unchecked")
    private List<Object> list(Map<String, Object> map, String key) {
        Object value = map.get(key);
        return value instanceof List ? (List<Object>) value : List.of();
    }

    private List<String> texts(Map<String, Object> map, String key) {
        List<String> result = new ArrayList<>();
        for (Object item : list(map, key)) {
            if (item instanceof String s) result.add(s);
        }
        return result;
    }

    private String str(String value) {
        if (value == null) return "null";
        StringBuilder sb = new StringBuilder("\"");
        for (char ch : value.toCharArray()) {
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (ch < 0x20) sb.append(String.format("\\u%04x", (int) ch));
                    else sb.append(ch);
                }
            }
        }
        return sb.append('"').toString();
    }

    private String strArray(List<String> values) {
        List<String> parts = new ArrayList<>();
        values.forEach(v -> parts.add(str(v)));
        return "[" + String.join(", ", parts) + "]";
    }

    /** Analisador JSON mínimo (objetos, listas, textos, números, booleanos, null). */
    private static final class Parser {
        private final String text;
        private int pos;

        Parser(String text) { this.text = text == null ? "" : text; }

        Object parse() {
            Object value = value();
            skip();
            if (pos < text.length()) {
                throw new IllegalArgumentException("JSON inválido: conteúdo extra na posição " + pos + ".");
            }
            return value;
        }

        private Object value() {
            skip();
            if (pos >= text.length()) throw new IllegalArgumentException("JSON inválido: fim inesperado.");
            char ch = text.charAt(pos);
            return switch (ch) {
                case '{' -> object();
                case '[' -> array();
                case '"' -> string();
                case 't' -> literal("true", Boolean.TRUE);
                case 'f' -> literal("false", Boolean.FALSE);
                case 'n' -> literal("null", null);
                default -> number();
            };
        }

        private Map<String, Object> object() {
            Map<String, Object> map = new LinkedHashMap<>();
            pos++;
            skip();
            if (peek('}')) { pos++; return map; }
            while (true) {
                skip();
                String key = string();
                skip();
                expect(':');
                map.put(key, value());
                skip();
                if (peek(',')) { pos++; continue; }
                expect('}');
                return map;
            }
        }

        private List<Object> array() {
            List<Object> list = new ArrayList<>();
            pos++;
            skip();
            if (peek(']')) { pos++; return list; }
            while (true) {
                list.add(value());
                skip();
                if (peek(',')) { pos++; continue; }
                expect(']');
                return list;
            }
        }

        private String string() {
            expect('"');
            StringBuilder sb = new StringBuilder();
            while (pos < text.length()) {
                char ch = text.charAt(pos++);
                if (ch == '"') return sb.toString();
                if (ch == '\\' && pos < text.length()) {
                    char esc = text.charAt(pos++);
                    switch (esc) {
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'u' -> {
                            if (pos + 4 <= text.length()) {
                                sb.append((char) Integer.parseInt(text.substring(pos, pos + 4), 16));
                                pos += 4;
                            }
                        }
                        default -> sb.append(esc);
                    }
                } else {
                    sb.append(ch);
                }
            }
            throw new IllegalArgumentException("JSON inválido: texto sem fechamento.");
        }

        private Object literal(String word, Object value) {
            if (!text.startsWith(word, pos)) {
                throw new IllegalArgumentException("JSON inválido na posição " + pos + ".");
            }
            pos += word.length();
            return value;
        }

        private Number number() {
            int start = pos;
            while (pos < text.length() && "-+0123456789.eE".indexOf(text.charAt(pos)) >= 0) pos++;
            if (start == pos) throw new IllegalArgumentException("JSON inválido na posição " + pos + ".");
            String raw = text.substring(start, pos);
            try {
                return raw.contains(".") || raw.contains("e") || raw.contains("E")
                        ? Double.parseDouble(raw) : Long.parseLong(raw);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Número inválido no JSON: " + raw);
            }
        }

        private void skip() {
            while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++;
        }

        private boolean peek(char ch) {
            return pos < text.length() && text.charAt(pos) == ch;
        }

        private void expect(char ch) {
            if (!peek(ch)) throw new IllegalArgumentException(
                    "JSON inválido: esperado '" + ch + "' na posição " + pos + ".");
            pos++;
        }
    }
}
