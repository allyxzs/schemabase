package com.schemabase.ui;

import com.schemabase.cli.DemoSchema;
import com.schemabase.comparator.SchemaComparator;
import com.schemabase.diagram.ErDiagram;
import com.schemabase.diagram.HtmlDiagram;
import com.schemabase.generator.MigrationGenerator;
import com.schemabase.generator.SqlGenerator;
import com.schemabase.io.DdlImporter;
import com.schemabase.io.SchemaJson;
import com.schemabase.model.ChangeEvent;
import com.schemabase.model.Column;
import com.schemabase.model.DatabaseSchema;
import com.schemabase.model.PrimaryKey;
import com.schemabase.model.Table;
import com.schemabase.validation.SchemaValidator;
import com.schemabase.version.VersionManager;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputDialog;
import javafx.scene.control.TreeItem;
import javafx.scene.control.TreeView;
import javafx.stage.FileChooser;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/**
 * Controlador da janela principal do SchemaBase: árvore do esquema,
 * editor de tabelas e prévias de SQL, migração, diagrama, validação
 * e histórico — com salvar/abrir/importar/exportar de verdade.
 */
public class MainController {

    public static final String VERSION = "1.1.0";

    @FXML private TreeView<String> schemaTree;
    @FXML private TabPane editorTabs;
    @FXML private TabPane previewTabs;
    @FXML private TextArea sqlPreview;
    @FXML private TextArea erPreview;
    @FXML private TextArea historyPreview;
    @FXML private TextArea validationPreview;
    @FXML private Label statusLabel;
    @FXML private ComboBox<String> dialectBox;

    private DatabaseSchema schema;
    private DatabaseSchema baseline;
    private File currentFile;
    private final VersionManager versionManager = new VersionManager();

    @FXML
    public void initialize() {
        dialectBox.getItems().addAll("PostgreSQL", "MySQL");
        dialectBox.setValue("PostgreSQL");
        dialectBox.setOnAction(event -> refreshPreviews());
        schemaTree.getSelectionModel().selectedItemProperty().addListener((obs, old, item) -> {
            if (item != null && item.getParent() != null && item.getParent().getParent() == null) {
                openEditor(item.getValue().replace("▣  ", "").trim());
            }
        });
        loadSchema(DemoSchema.create(), "Esquema de demonstração carregado (Livraria)");
    }

    private SqlGenerator.Dialect dialect() {
        return "MySQL".equals(dialectBox.getValue())
                ? SqlGenerator.Dialect.MYSQL : SqlGenerator.Dialect.POSTGRESQL;
    }

    private void loadSchema(DatabaseSchema newSchema, String message) {
        schema = newSchema;
        baseline = newSchema.copy();
        versionManager.setSchemaName(schema.getName());
        versionManager.getHistory().clear();
        editorTabs.getTabs().clear();
        schema.getTables().forEach(table -> editorTabs.getTabs().add(editorTab(table)));
        refreshAll();
        status(message);
    }

    private Tab editorTab(Table table) {
        Tab tab = new Tab(table.getName(), new TableEditorView(table, this::refreshAll));
        tab.setUserData(table);
        return tab;
    }

    private void openEditor(String tableName) {
        for (Tab tab : editorTabs.getTabs()) {
            if (tab.getUserData() instanceof Table table && table.getName().equals(tableName)) {
                editorTabs.getSelectionModel().select(tab);
                return;
            }
        }
    }

    @FXML
    public void newSchema() {
        DatabaseSchema fresh = new DatabaseSchema("Novo Esquema");
        Table table = new Table("nova_tabela");
        Column id = new Column("id", "INTEGER", false);
        id.setAutoIncrement(true);
        table.addColumn(id);
        table.addPrimaryKey(new PrimaryKey("nova_tabela_pkey", List.of("id")));
        fresh.addTable(table);
        currentFile = null;
        loadSchema(fresh, "Novo esquema criado");
    }

    @FXML
    public void newTable() {
        TextInputDialog dialog = new TextInputDialog("nova_tabela");
        dialog.setTitle("Nova tabela");
        dialog.setHeaderText("Criar tabela");
        dialog.setContentText("Nome:");
        dialog.showAndWait().ifPresent(raw -> {
            String name = raw.trim();
            if (name.isEmpty()) {
                status("O nome da tabela não pode ser vazio.");
                return;
            }
            if (schema.findTable(name) != null) {
                status("Já existe uma tabela chamada " + name + ".");
                return;
            }
            Table table = new Table(name);
            Column id = new Column("id", "INTEGER", false);
            id.setAutoIncrement(true);
            table.addColumn(id);
            table.addPrimaryKey(new PrimaryKey(name + "_pkey", List.of("id")));
            schema.addTable(table);
            editorTabs.getTabs().add(editorTab(table));
            versionManager.recordChange(ChangeEvent.Type.CREATE_TABLE, name, "Tabela criada", "usuário");
            refreshAll();
            status("Tabela " + name + " criada");
        });
    }

    @FXML
    public void deleteTable() {
        TreeItem<String> item = schemaTree.getSelectionModel().getSelectedItem();
        if (item == null || item.getParent() == null || item.getParent().getParent() != null) {
            status("Selecione uma tabela na árvore para remover.");
            return;
        }
        String name = item.getValue().replace("▣  ", "").trim();
        Table table = schema.findTable(name);
        if (table == null) return;
        schema.removeTable(table);
        editorTabs.getTabs().removeIf(tab -> tab.getUserData() == table);
        versionManager.recordChange(ChangeEvent.Type.DROP_TABLE, name, "Tabela removida", "usuário");
        refreshAll();
        status("Tabela " + name + " removida");
    }

    @FXML
    public void openSchema() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Abrir projeto ou DDL");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Projeto SchemaBase ou DDL", "*.json", "*.sql"),
                new FileChooser.ExtensionFilter("Todos os arquivos", "*.*"));
        File file = chooser.showOpenDialog(schemaTree.getScene().getWindow());
        if (file == null) return;
        try {
            if (file.getName().toLowerCase().endsWith(".json")) {
                currentFile = file;
                loadSchema(new SchemaJson().load(file.toPath()), "Projeto aberto: " + file.getName());
            } else {
                DdlImporter.Result result = new DdlImporter().importDdl(
                        file.getName().replaceFirst("\\.sql$", ""),
                        Files.readString(file.toPath(), StandardCharsets.UTF_8));
                currentFile = null;
                loadSchema(result.schema(), "DDL importado: " + result.schema().getTables().size()
                        + " tabelas" + (result.warnings().isEmpty() ? ""
                        : " (" + result.warnings().size() + " avisos — veja a validação)"));
                if (!result.warnings().isEmpty()) {
                    validationPreview.setText(String.join("\n", result.warnings())
                            + "\n\n" + validationPreview.getText());
                }
            }
        } catch (IOException | RuntimeException e) {
            error("Não foi possível abrir", e.getMessage());
        }
    }

    @FXML
    public void saveSchema() {
        if (currentFile == null) {
            saveSchemaAs();
            return;
        }
        writeProject(currentFile);
    }

    @FXML
    public void saveSchemaAs() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Salvar projeto");
        chooser.setInitialFileName(schema.getName().replaceAll("[^A-Za-z0-9_-]+", "-") + ".json");
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Projeto SchemaBase (JSON)", "*.json"));
        File file = chooser.showSaveDialog(schemaTree.getScene().getWindow());
        if (file == null) return;
        currentFile = file;
        writeProject(file);
    }

    private void writeProject(File file) {
        try {
            new SchemaJson().save(schema, file.toPath());
            baseline = schema.copy();
            refreshPreviews();
            status("Projeto salvo em " + file.getName() + " (nova base para a migração)");
        } catch (IOException e) {
            error("Não foi possível salvar", e.getMessage());
        }
    }

    @FXML
    public void exportSql() {
        exportText("Exportar SQL", schema.getName() + ".sql",
                () -> new SqlGenerator(dialect()).generateCreateSchema(schema));
    }

    @FXML
    public void exportHtml() {
        exportText("Exportar planta HTML", schema.getName() + ".html",
                () -> new HtmlDiagram(schema, dialect()).generate());
    }

    @FXML
    public void generateMigration() {
        try {
            MigrationGenerator migration = new MigrationGenerator(dialect());
            sqlPreview.setText(migration.generateMigration(baseline, schema));
            previewTabs.getSelectionModel().select(0);
            List<String> summary = new SchemaComparator().compare(baseline, schema).summary();
            status(summary.isEmpty()
                    ? "Sem alterações desde a base (abrir/salvar define a base)."
                    : summary.size() + " alteração(ões) desde a base — migração gerada.");
        } catch (RuntimeException e) {
            error("Não foi possível gerar a migração", e.getMessage());
        }
    }

    @FXML
    public void showErDiagram() {
        refreshPreviews();
        previewTabs.getSelectionModel().select(1);
    }

    @FXML
    public void about() {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Sobre o SchemaBase");
        alert.setHeaderText("SchemaBase " + VERSION);
        alert.setContentText("Ambiente visual para projetar bancos de dados, "
                + "comparar esquemas, gerar migrações e documentar com diagramas ER.\n\n"
                + "PostgreSQL e MySQL · importação de DDL · planta HTML autossuficiente.");
        alert.showAndWait();
    }

    @FXML
    public void exit() {
        Platform.exit();
    }

    private interface TextSupplier { String get(); }

    private void exportText(String title, String initialName, TextSupplier supplier) {
        String content;
        try {
            content = supplier.get();
        } catch (RuntimeException e) {
            error(title, e.getMessage());
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        chooser.setInitialFileName(initialName.replaceAll("[^A-Za-z0-9_.-]+", "-"));
        File file = chooser.showSaveDialog(schemaTree.getScene().getWindow());
        if (file == null) return;
        try {
            Files.writeString(file.toPath(), content, StandardCharsets.UTF_8);
            status("Exportado para " + file.getName());
        } catch (IOException e) {
            error(title, e.getMessage());
        }
    }

    private void refreshAll() {
        // Abas acompanham renomeações e tabelas novas/removidas.
        editorTabs.getTabs().forEach(tab -> {
            if (tab.getUserData() instanceof Table table) tab.setText(table.getName());
        });
        refreshTree();
        refreshPreviews();
    }

    private void refreshTree() {
        TreeItem<String> root = new TreeItem<>(schema.getName());
        root.setExpanded(true);
        for (Table table : schema.getTables()) {
            TreeItem<String> tableItem = new TreeItem<>("▣  " + table.getName());
            tableItem.setExpanded(true);
            for (Column col : table.getColumns()) {
                tableItem.getChildren().add(new TreeItem<>(
                        "   ├─ " + col.getName() + " : " + col.getDataType()
                                + (table.isPrimaryKeyColumn(col.getName()) ? " · PK" : "")));
            }
            root.getChildren().add(tableItem);
        }
        schemaTree.setRoot(root);
    }

    private void refreshPreviews() {
        try {
            sqlPreview.setText(new SqlGenerator(dialect()).generateCreateSchema(schema));
        } catch (RuntimeException e) {
            sqlPreview.setText("-- SQL não gerado: " + e.getMessage());
        }
        erPreview.setText(new ErDiagram(schema).generateMermaid());
        historyPreview.setText(versionManager.exportHistory());
        List<SchemaValidator.Issue> issues = new SchemaValidator().validate(schema);
        validationPreview.setText(issues.isEmpty()
                ? "Nenhum problema encontrado: o esquema está coerente."
                : String.join("\n", issues.stream().map(Object::toString).toList()));
    }

    private void status(String message) {
        if (statusLabel != null) statusLabel.setText(message);
    }

    private void error(String title, String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(message == null ? "Erro inesperado." : message);
        alert.showAndWait();
        status(title + ": " + message);
    }
}
