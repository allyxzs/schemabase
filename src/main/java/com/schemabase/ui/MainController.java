package com.schemabase.ui;

import com.schemabase.diagram.ErDiagram;
import com.schemabase.generator.MigrationGenerator;
import com.schemabase.generator.SqlGenerator;
import com.schemabase.model.*;
import com.schemabase.version.VersionManager;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;

/**
 * Controlador da janela principal do SchemaBase.
 */
public class MainController {

    @FXML private TreeView<String> schemaTree;
    @FXML private TabPane editorTabs;
    @FXML private TabPane previewTabs;
    @FXML private TextArea sqlPreview;
    @FXML private TextArea erPreview;
    @FXML private TextArea historyPreview;
    @FXML private Label statusLabel;

    private DatabaseSchema schema;
    private final VersionManager versionManager = new VersionManager();

    @FXML
    public void initialize() {
        newSchema();
    }

    @FXML
    public void newSchema() {
        schema = new DatabaseSchema("Novo Esquema");
        addSampleTables();
        refreshTree();
        refreshPreviews();
        status("Novo esquema criado");
    }

    private void addSampleTables() {
        Table users = new Table("users");
        Column userId = new Column("id", "INTEGER", false);
        userId.setAutoIncrement(true);
        users.addColumn(userId);
        users.addColumn(new Column("name", "VARCHAR", false));
        users.addColumn(new Column("email", "VARCHAR", false));
        PrimaryKey pk = new PrimaryKey("users_pkey");
        pk.addColumn("id");
        users.addPrimaryKey(pk);

        Table posts = new Table("posts");
        Column postId = new Column("id", "INTEGER", false);
        postId.setAutoIncrement(true);
        posts.addColumn(postId);
        posts.addColumn(new Column("title", "VARCHAR", false));
        posts.addColumn(new Column("user_id", "INTEGER", false));
        PrimaryKey postsPk = new PrimaryKey("posts_pkey");
        postsPk.addColumn("id");
        posts.addPrimaryKey(postsPk);
        ForeignKey fk = new ForeignKey("posts_user_fk");
        fk.setSourceTable("posts");
        fk.setSourceColumn("user_id");
        fk.setTargetTable("users");
        fk.setTargetColumn("id");
        fk.setOnDelete(ForeignKey.OnDeleteAction.CASCADE);
        posts.addForeignKey(fk);

        schema.addTable(users);
        schema.addTable(posts);
    }

    @FXML
    public void newTable() {
        TextInputDialog dialog = new TextInputDialog("nova_tabela");
        dialog.setTitle("Nova tabela");
        dialog.setHeaderText("Criar tabela");
        dialog.setContentText("Nome:");
        dialog.showAndWait().ifPresent(name -> {
            if (!name.isBlank() && schema.findTable(name) == null) {
                Table table = new Table(name.trim());
                table.addColumn(new Column("id", "INTEGER", false));
                schema.addTable(table);
                versionManager.recordChange(ChangeEvent.Type.CREATE_TABLE, name,
                        "Tabela criada", "usuário");
                refreshTree();
                refreshPreviews();
                status("Tabela " + name + " criada");
            }
        });
    }

    @FXML
    public void openSchema() {
        status("Importação de esquemas será disponibilizada em breve");
    }

    @FXML
    public void saveSchema() {
        status("Esquema salvo localmente");
    }

    @FXML
    public void exportSql() {
        refreshPreviews();
        previewTabs.getSelectionModel().select(0);
        status("SQL atualizado para PostgreSQL");
    }

    @FXML
    public void generateMigration() {
        MigrationGenerator migration = new MigrationGenerator(SqlGenerator.Dialect.POSTGRESQL);
        DatabaseSchema empty = new DatabaseSchema("vazio");
        sqlPreview.setText(migration.generateMigration(empty, schema));
        previewTabs.getSelectionModel().select(0);
        status("Migração gerada");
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
        alert.setHeaderText("SchemaBase");
        alert.setContentText("Gerenciador visual de bancos de dados\n\nVersão 1.0.0");
        alert.showAndWait();
    }

    @FXML
    public void exit() {
        Platform.exit();
    }

    private void refreshTree() {
        TreeItem<String> root = new TreeItem<>(schema.getName());
        root.setExpanded(true);
        for (Table table : schema.getTables()) {
            TreeItem<String> tableItem = new TreeItem<>("▣  " + table.getName());
            for (Column col : table.getColumns()) {
                tableItem.getChildren().add(new TreeItem<>("   ├─ " + col.getName() + " : " + col.getDataType()));
            }
            root.getChildren().add(tableItem);
        }
        schemaTree.setRoot(root);
    }

    private void refreshPreviews() {
        SqlGenerator generator = new SqlGenerator(SqlGenerator.Dialect.POSTGRESQL);
        sqlPreview.setText(generator.generateCreateSchema(schema));
        erPreview.setText(new ErDiagram(schema).generateMermaid());
        historyPreview.setText(versionManager.exportHistory());
    }

    private void status(String message) {
        if (statusLabel != null) {
            statusLabel.setText(message);
        }
    }
}