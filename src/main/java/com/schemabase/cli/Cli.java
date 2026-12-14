package com.schemabase.cli;

import com.schemabase.diagram.ErDiagram;
import com.schemabase.diagram.HtmlDiagram;
import com.schemabase.generator.MigrationGenerator;
import com.schemabase.generator.SqlGenerator;
import com.schemabase.io.DdlImporter;
import com.schemabase.io.SchemaJson;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.validation.SchemaValidator;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Interface de linha de comando do SchemaBase (sem abrir a janela):
 * demo, import, ddl, migrate, er, html e validate sobre arquivos
 * .sql (DDL) ou .json (projeto salvo).
 */
public class Cli {

    public static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length == 0) {
            usage(out);
            return 0;
        }
        try {
            List<String> rest = new ArrayList<>(List.of(args).subList(1, args.length));
            SqlGenerator.Dialect dialect = extractDialect(rest);
            Path output = extractOutput(rest);
            switch (args[0]) {
                case "demo" -> {
                    DatabaseSchema schema = DemoSchema.create();
                    out.println("SchemaBase — demonstração: " + schema.getName());
                    out.println(schema.getTables().size() + " tabelas, " + schema.columnCount()
                            + " colunas, " + schema.foreignKeyCount() + " chaves estrangeiras.");
                    out.println();
                    out.print(new SqlGenerator(dialect).generateCreateSchema(schema));
                    out.println();
                    out.println("-- Migração da versão anterior para a atual:");
                    out.print(new MigrationGenerator(dialect)
                            .generateMigration(DemoSchema.createBefore(), schema));
                    if (output != null) {
                        Files.writeString(output, new HtmlDiagram(schema, dialect).generate(),
                                StandardCharsets.UTF_8);
                        out.println();
                        out.println("Planta HTML escrita em " + output);
                    }
                    return 0;
                }
                case "ddl" -> {
                    DatabaseSchema schema = loadOne(rest, err);
                    if (schema == null) return 2;
                    return emit(out, output, new SqlGenerator(dialect).generateCreateSchema(schema));
                }
                case "er" -> {
                    DatabaseSchema schema = loadOne(rest, err);
                    if (schema == null) return 2;
                    return emit(out, output, new ErDiagram(schema).generateMermaid());
                }
                case "html" -> {
                    DatabaseSchema schema = loadOne(rest, err);
                    if (schema == null) return 2;
                    return emit(out, output, new HtmlDiagram(schema, dialect).generate());
                }
                case "validate" -> {
                    DatabaseSchema schema = loadOne(rest, err);
                    if (schema == null) return 2;
                    List<SchemaValidator.Issue> issues = new SchemaValidator().validate(schema);
                    if (issues.isEmpty()) {
                        out.println("Esquema coerente: nenhum problema encontrado.");
                        return 0;
                    }
                    issues.forEach(issue -> out.println(issue.toString()));
                    return issues.stream().anyMatch(i -> i.severity() == SchemaValidator.Severity.ERROR) ? 1 : 0;
                }
                case "migrate" -> {
                    if (rest.size() < 2) {
                        err.println("Uso: migrate <origem.sql|.json> <destino.sql|.json> [--dialect mysql] [--out arquivo]");
                        return 2;
                    }
                    DatabaseSchema from = load(Path.of(rest.get(0)), err);
                    DatabaseSchema to = load(Path.of(rest.get(1)), err);
                    if (from == null || to == null) return 2;
                    return emit(out, output, new MigrationGenerator(dialect).generateMigration(from, to));
                }
                case "import" -> {
                    if (rest.isEmpty()) {
                        err.println("Uso: import <arquivo.sql> [--out projeto.json]");
                        return 2;
                    }
                    Path path = Path.of(rest.get(0));
                    DdlImporter.Result result = new DdlImporter()
                            .importDdl(baseName(path), Files.readString(path, StandardCharsets.UTF_8));
                    result.warnings().forEach(w -> err.println("Aviso: " + w));
                    out.println("Importadas " + result.schema().getTables().size() + " tabelas, "
                            + result.schema().columnCount() + " colunas e "
                            + result.schema().foreignKeyCount() + " chaves estrangeiras.");
                    if (output != null) {
                        new SchemaJson().save(result.schema(), output);
                        out.println("Projeto salvo em " + output);
                    }
                    return 0;
                }
                case "--help", "-h", "help" -> {
                    usage(out);
                    return 0;
                }
                default -> {
                    err.println("Comando desconhecido: " + args[0]);
                    usage(err);
                    return 2;
                }
            }
        } catch (IOException e) {
            err.println("Erro de arquivo: " + e.getMessage());
            return 1;
        } catch (IllegalArgumentException | IllegalStateException e) {
            err.println("Erro: " + e.getMessage());
            return 1;
        }
    }

    private static int emit(PrintStream out, Path output, String content) throws IOException {
        if (output != null) {
            Files.writeString(output, content, StandardCharsets.UTF_8);
            out.println("Escrito em " + output);
        } else {
            out.print(content);
            if (!content.endsWith("\n")) out.println();
        }
        return 0;
    }

    private static DatabaseSchema loadOne(List<String> rest, PrintStream err) throws IOException {
        if (rest.isEmpty()) {
            err.println("Informe o arquivo de entrada (.sql ou .json).");
            return null;
        }
        return load(Path.of(rest.get(0)), err);
    }

    private static DatabaseSchema load(Path path, PrintStream err) throws IOException {
        String name = path.getFileName().toString().toLowerCase();
        if (name.endsWith(".json")) {
            return new SchemaJson().load(path);
        }
        if (name.endsWith(".sql")) {
            DdlImporter.Result result = new DdlImporter()
                    .importDdl(baseName(path), Files.readString(path, StandardCharsets.UTF_8));
            result.warnings().forEach(w -> err.println("Aviso: " + w));
            return result.schema();
        }
        err.println("Formato não reconhecido (use .sql ou .json): " + path);
        return null;
    }

    private static String baseName(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static SqlGenerator.Dialect extractDialect(List<String> rest) {
        for (int i = 0; i < rest.size() - 1; i++) {
            if (rest.get(i).equals("--dialect")) {
                String value = rest.get(i + 1).toLowerCase();
                rest.subList(i, i + 2).clear();
                if (value.startsWith("my")) return SqlGenerator.Dialect.MYSQL;
                if (value.startsWith("post") || value.equals("pg")) return SqlGenerator.Dialect.POSTGRESQL;
                throw new IllegalArgumentException("Dialeto desconhecido: " + value + " (use postgresql ou mysql).");
            }
        }
        return SqlGenerator.Dialect.POSTGRESQL;
    }

    private static Path extractOutput(List<String> rest) {
        for (int i = 0; i < rest.size() - 1; i++) {
            if (rest.get(i).equals("--out")) {
                Path path = Path.of(rest.get(i + 1));
                rest.subList(i, i + 2).clear();
                return path;
            }
        }
        return null;
    }

    private static void usage(PrintStream out) {
        out.println("""
                SchemaBase — projete, compare, migre e documente bancos de dados.

                Uso (sem argumentos abre a janela JavaFX):
                  demo [--dialect postgresql|mysql] [--out planta.html]
                  ddl <arquivo.sql|.json> [--dialect ...] [--out arquivo]
                  er <arquivo.sql|.json> [--out arquivo]
                  html <arquivo.sql|.json> [--dialect ...] [--out planta.html]
                  validate <arquivo.sql|.json>
                  migrate <origem> <destino> [--dialect ...] [--out arquivo]
                  import <arquivo.sql> [--out projeto.json]
                """);
    }
}
