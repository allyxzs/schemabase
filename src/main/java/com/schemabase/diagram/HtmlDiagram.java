package com.schemabase.diagram;

import com.schemabase.generator.SqlGenerator;
import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.ForeignKey;
import com.schemabase.model.Table;
import com.schemabase.validation.SchemaValidator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Exporta o esquema como uma página HTML única e autossuficiente
 * (sem fontes nem scripts externos): a "planta de obra" do banco,
 * com as tabelas desenhadas sobre papel quadriculado azul, as ligações
 * das chaves estrangeiras, o SQL gerado, o Mermaid e a validação.
 */
public class HtmlDiagram {

    private static final int BOX_W = 300;
    private static final int GAP_X = 90;
    private static final int GAP_Y = 56;
    private static final int HEADER_H = 44;
    private static final int ROW_H = 27;
    private static final int PAD = 28;

    private final DatabaseSchema schema;
    private final SqlGenerator.Dialect dialect;

    public HtmlDiagram(DatabaseSchema schema, SqlGenerator.Dialect dialect) {
        this.schema = schema;
        this.dialect = dialect == null ? SqlGenerator.Dialect.POSTGRESQL : dialect;
    }

    private record Pos(int x, int y, int h) { }

    public String generate() {
        List<Table> tables = schema.getTables();
        int cols = tables.isEmpty() ? 1 : Math.min(3, (int) Math.ceil(Math.sqrt(tables.size())));
        Map<Table, Pos> positions = new HashMap<>();
        int[] rowY = new int[(tables.size() + cols - 1) / cols];
        int y = PAD;
        for (int r = 0; r < rowY.length; r++) {
            rowY[r] = y;
            int maxH = 0;
            for (int c = 0; c < cols && r * cols + c < tables.size(); c++) {
                maxH = Math.max(maxH, boxHeight(tables.get(r * cols + c)));
            }
            y += maxH + GAP_Y;
        }
        for (int i = 0; i < tables.size(); i++) {
            int r = i / cols;
            int c = i % cols;
            positions.put(tables.get(i),
                    new Pos(PAD + c * (BOX_W + GAP_X), rowY[r], boxHeight(tables.get(i))));
        }
        int boardW = PAD * 2 + cols * BOX_W + (cols - 1) * GAP_X;
        int boardH = Math.max(y - GAP_Y + PAD, 220);

        String sql;
        try {
            sql = new SqlGenerator(dialect).generateCreateSchema(schema);
        } catch (RuntimeException e) {
            sql = "-- SQL não gerado: " + e.getMessage() + "\n";
        }
        List<SchemaValidator.Issue> issues = new SchemaValidator().validate(schema);
        long errors = issues.stream().filter(i -> i.severity() == SchemaValidator.Severity.ERROR).count();

        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html>\n<html lang=\"pt-BR\">\n<head>\n<meta charset=\"utf-8\">\n");
        sb.append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n");
        sb.append("<title>SchemaBase — planta de ").append(esc(schema.getName())).append("</title>\n");
        sb.append("<style>").append(css()).append("</style>\n</head>\n<body>\n");
        sb.append("<header class=\"topo\">\n");
        sb.append("<div class=\"selo\" aria-hidden=\"true\">SB</div>\n<div>\n");
        sb.append("<p class=\"rotulo\">SchemaBase · planta do banco de dados</p>\n");
        sb.append("<h1>").append(esc(schema.getName())).append("</h1>\n");
        sb.append("<p class=\"resumo\">").append(tables.size()).append(" tabelas · ")
                .append(schema.columnCount()).append(" colunas · ")
                .append(schema.foreignKeyCount()).append(" chaves estrangeiras · dialeto ")
                .append(dialect == SqlGenerator.Dialect.POSTGRESQL ? "PostgreSQL" : "MySQL")
                .append("</p>\n</div>\n");
        sb.append("<label class=\"busca\">Buscar tabela ou coluna "
                + "<input id=\"busca\" type=\"search\" placeholder=\"ex.: email\" autocomplete=\"off\"></label>\n");
        sb.append("</header>\n");

        sb.append("<main>\n<section aria-label=\"Diagrama de tabelas\">\n");
        sb.append("<div class=\"prancha\" style=\"width:").append(boardW).append("px;height:")
                .append(boardH).append("px\">\n");
        sb.append("<svg class=\"ligacoes\" width=\"").append(boardW).append("\" height=\"")
                .append(boardH).append("\" aria-hidden=\"true\">\n");
        sb.append(lines(positions));
        sb.append("</svg>\n");
        for (Table table : tables) {
            Pos p = positions.get(table);
            sb.append("<article class=\"tabela\" data-busca=\"")
                    .append(esc((table.qualifiedName() + " " + columnNames(table)).toLowerCase()))
                    .append("\" style=\"left:").append(p.x()).append("px;top:").append(p.y())
                    .append("px;width:").append(BOX_W).append("px\">\n");
            sb.append("<h2><span class=\"schema\">").append(esc(table.getSchema() == null ? "" : table.getSchema() + "."))
                    .append("</span>").append(esc(table.getName())).append("</h2>\n<ul>\n");
            for (Column col : table.getColumns()) {
                sb.append("<li><span class=\"col\">").append(esc(col.getName())).append("</span>")
                        .append("<span class=\"tipo\">").append(esc(typeLabel(col))).append("</span>");
                if (table.isPrimaryKeyColumn(col.getName())) sb.append("<span class=\"tag pk\">PK</span>");
                if (isForeignKey(table, col)) sb.append("<span class=\"tag fk\">FK</span>");
                if (!col.isNullable()) sb.append("<span class=\"tag nn\">NOT NULL</span>");
                sb.append("</li>\n");
            }
            sb.append("</ul>\n</article>\n");
        }
        if (tables.isEmpty()) {
            sb.append("<p class=\"vazio\">Esquema sem tabelas.</p>\n");
        }
        sb.append("</div>\n</section>\n");

        sb.append("<section class=\"painel\" id=\"sql\"><h2>SQL gerado</h2><pre>")
                .append(esc(sql)).append("</pre></section>\n");
        sb.append("<section class=\"painel\" id=\"mermaid\"><h2>Diagrama Mermaid</h2><pre>")
                .append(esc(new ErDiagram(schema).generateMermaid())).append("</pre></section>\n");
        sb.append("<section class=\"painel\" id=\"validacao\"><h2>Validação</h2>\n");
        if (issues.isEmpty()) {
            sb.append("<p class=\"ok\">Nenhum problema encontrado: o esquema está coerente.</p>\n");
        } else {
            sb.append("<p>").append(errors).append(" erro(s) e ")
                    .append(issues.size() - errors).append(" aviso(s).</p><ul class=\"problemas\">\n");
            for (SchemaValidator.Issue issue : issues) {
                sb.append("<li class=\"")
                        .append(issue.severity() == SchemaValidator.Severity.ERROR ? "erro" : "aviso")
                        .append("\">").append(esc(issue.toString())).append("</li>\n");
            }
            sb.append("</ul>\n");
        }
        sb.append("</section>\n</main>\n");
        sb.append("<footer>Gerado pelo SchemaBase · página autossuficiente, sem recursos externos.</footer>\n");
        sb.append("<script>\n")
                .append("const busca=document.getElementById('busca');\n")
                .append("busca.addEventListener('input',()=>{const q=busca.value.trim().toLowerCase();")
                .append("document.querySelectorAll('.tabela').forEach(el=>{")
                .append("el.classList.toggle('apagada',q!==''&&!el.dataset.busca.includes(q));")
                .append("el.classList.toggle('destaque',q!==''&&el.dataset.busca.includes(q));});});\n")
                .append("</script>\n</body>\n</html>\n");
        return sb.toString();
    }

    private String lines(Map<Table, Pos> positions) {
        StringBuilder sb = new StringBuilder();
        for (Table table : schema.getTables()) {
            Pos from = positions.get(table);
            for (ForeignKey fk : table.getForeignKeys()) {
                Table target = fk.getTargetTable() == null ? null
                        : schema.findTable(fk.getTargetSchema(), fk.getTargetTable());
                if (target == null || target == table) continue;
                Pos to = positions.get(target);
                int x1;
                int y1;
                int x2;
                int y2;
                int labelX;
                int labelY;
                String path;
                if (from.y() == to.y()) {
                    // Mesma fileira: liga pelas laterais.
                    y1 = from.y() + from.h() / 2;
                    y2 = to.y() + to.h() / 2;
                    if (to.x() > from.x()) {
                        x1 = from.x() + BOX_W;
                        x2 = to.x();
                    } else {
                        x1 = from.x();
                        x2 = to.x() + BOX_W;
                    }
                    int mid = (x1 + x2) / 2;
                    path = "M" + x1 + " " + y1 + " C" + mid + " " + y1 + " " + mid + " " + y2
                            + " " + x2 + " " + y2;
                    labelX = mid;
                    labelY = (y1 + y2) / 2 - 6;
                } else {
                    // Fileiras diferentes: sai por cima/baixo e entra por baixo/cima.
                    boolean targetBelow = to.y() > from.y();
                    x1 = from.x() + BOX_W / 2;
                    y1 = targetBelow ? from.y() + from.h() : from.y();
                    x2 = to.x() + BOX_W / 2;
                    y2 = targetBelow ? to.y() : to.y() + to.h();
                    int midY = (y1 + y2) / 2;
                    path = "M" + x1 + " " + y1 + " C" + x1 + " " + midY + " " + x2 + " " + midY
                            + " " + x2 + " " + y2;
                    labelX = (x1 + x2) / 2;
                    labelY = midY - 6;
                }
                sb.append("<path d=\"").append(path)
                        .append("\" fill=\"none\" stroke=\"#f5b942\" stroke-width=\"2\" stroke-dasharray=\"6 4\"/>\n");
                sb.append("<circle cx=\"").append(x2).append("\" cy=\"").append(y2)
                        .append("\" r=\"4\" fill=\"#f5b942\"/>\n");
                sb.append("<text x=\"").append(labelX).append("\" y=\"").append(labelY)
                        .append("\" fill=\"#dceeff\" font-size=\"11\" text-anchor=\"middle\">")
                        .append(esc(fk.getName())).append("</text>\n");
            }
        }
        return sb.toString();
    }

    private int boxHeight(Table table) {
        return HEADER_H + Math.max(1, table.getColumns().size()) * ROW_H + 12;
    }

    private boolean isForeignKey(Table table, Column col) {
        return table.getForeignKeys().stream().anyMatch(fk -> fk.getSourceColumn() != null
                && fk.getSourceColumn().equalsIgnoreCase(col.getName()));
    }

    private String columnNames(Table table) {
        List<String> names = new ArrayList<>();
        table.getColumns().forEach(c -> names.add(c.getName()));
        return String.join(" ", names);
    }

    private String typeLabel(Column col) {
        StringBuilder sb = new StringBuilder(col.getDataType().toLowerCase());
        if (col.getLength() != null) sb.append('(').append(col.getLength()).append(')');
        else if (col.getPrecision() != null) {
            sb.append('(').append(col.getPrecision());
            if (col.getScale() != null) sb.append(',').append(col.getScale());
            sb.append(')');
        }
        if (col.isAutoIncrement()) sb.append(" ⤴");
        return sb.toString();
    }

    private String esc(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private String css() {
        return """
                *{box-sizing:border-box}
                body{margin:0;font-family:Georgia,'Times New Roman',serif;background:#071d33;color:#eaf4ff}
                .topo{display:flex;gap:18px;align-items:center;flex-wrap:wrap;padding:26px 34px 18px;
                  border-bottom:2px solid rgba(220,238,255,.35)}
                .selo{width:58px;height:58px;border:2px solid #f5b942;border-radius:50%;display:grid;
                  place-items:center;font-weight:bold;letter-spacing:1px;color:#f5b942;font-size:20px}
                .rotulo{margin:0;text-transform:uppercase;letter-spacing:2.5px;font-size:11px;color:#9fc6e8;
                  font-family:Verdana,Geneva,sans-serif}
                h1{margin:4px 0;font-size:34px;font-weight:normal}
                .resumo{margin:0;color:#c7def2;font-family:Verdana,Geneva,sans-serif;font-size:13px}
                .busca{margin-left:auto;font-family:Verdana,Geneva,sans-serif;font-size:12px;color:#9fc6e8;
                  display:flex;flex-direction:column;gap:6px}
                .busca input{background:#0b2a4a;border:1px solid #9fc6e8;color:#eaf4ff;border-radius:4px;
                  padding:9px 12px;font-size:14px;min-width:230px}
                .busca input:focus{outline:2px solid #f5b942;outline-offset:2px}
                main{padding:24px 34px 10px;overflow-x:auto}
                .prancha{position:relative;margin:0 auto;border:1px solid rgba(220,238,255,.4);
                  background:
                    linear-gradient(rgba(159,198,232,.13) 1px,transparent 1px),
                    linear-gradient(90deg,rgba(159,198,232,.13) 1px,transparent 1px),
                    linear-gradient(rgba(159,198,232,.22) 1px,transparent 1px),
                    linear-gradient(90deg,rgba(159,198,232,.22) 1px,transparent 1px),
                    #0b2a4a;
                  background-size:24px 24px,24px 24px,120px 120px,120px 120px}
                .ligacoes{position:absolute;inset:0}
                .tabela{position:absolute;background:rgba(7,29,51,.92);border:1.5px solid #dceeff;
                  border-radius:6px;box-shadow:5px 5px 0 rgba(0,0,0,.35);transition:opacity .2s}
                .tabela.apagada{opacity:.25}
                .tabela.destaque{border-color:#f5b942;box-shadow:0 0 0 2px #f5b942,5px 5px 0 rgba(0,0,0,.35)}
                .tabela h2{margin:0;padding:10px 14px;font-size:18px;border-bottom:1px dashed rgba(220,238,255,.5);
                  font-family:'Courier New',monospace}
                .tabela h2 .schema{color:#9fc6e8;font-size:13px}
                .tabela ul{list-style:none;margin:0;padding:6px 14px 10px}
                .tabela li{display:flex;gap:7px;align-items:baseline;padding:3px 0;flex-wrap:nowrap;white-space:nowrap;
                  font-family:'Courier New',monospace;font-size:13.5px}
                .tabela .col{color:#fff}
                .tabela .tipo{color:#9fc6e8;margin-left:auto}
                .tag{font-family:Verdana,Geneva,sans-serif;font-size:9.5px;letter-spacing:.6px;
                  border:1px solid #9fc6e8;border-radius:3px;padding:1px 4px;color:#dceeff}
                .tag.pk{border-color:#f5b942;color:#f5b942}
                .tag.fk{border-color:#7ee2b8;color:#7ee2b8}
                .tag.nn{opacity:.75}
                .vazio{padding:40px;text-align:center;color:#9fc6e8}
                .painel{max-width:1180px;margin:26px auto;background:#0b2a4a;border:1px solid rgba(220,238,255,.35);
                  border-radius:6px;padding:18px 22px}
                .painel h2{margin:0 0 12px;font-size:20px;font-weight:normal;color:#f5b942}
                .painel pre{margin:0;overflow-x:auto;font-family:'Courier New',monospace;font-size:13px;
                  line-height:1.55;color:#eaf4ff}
                .ok{color:#7ee2b8}
                .problemas{margin:8px 0 0;padding-left:20px;line-height:1.6}
                .problemas .erro{color:#ffb3a7}
                .problemas .aviso{color:#ffe1a8}
                footer{padding:16px 34px 30px;color:#9fc6e8;font-family:Verdana,Geneva,sans-serif;font-size:12px}
                @media (max-width:720px){main{padding:16px 12px}.topo{padding:20px 16px 14px}h1{font-size:26px}}
                """;
    }
}
