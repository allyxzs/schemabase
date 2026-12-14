package com.schemabase.ui;

import com.schemabase.model.Column;
import com.schemabase.model.Table;
import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * Editor visual de uma tabela: renomear, adicionar e remover colunas
 * com tipo, comprimento, nulidade, default e auto-incremento.
 */
public class TableEditorView extends BorderPane {

    private static final List<String> TYPES = List.of(
            "INTEGER", "BIGINT", "SMALLINT", "VARCHAR", "CHAR", "TEXT", "DECIMAL",
            "BOOLEAN", "DATE", "TIME", "TIMESTAMP", "UUID", "JSON", "JSONB", "BLOB");

    private final Table table;
    private final Runnable onChange;
    private final TableView<Column> columnTable = new TableView<>();
    private final Label feedback = new Label();

    public TableEditorView(Table table, Runnable onChange) {
        this.table = table;
        this.onChange = onChange;
        setPadding(new Insets(14));
        setStyle("-fx-background-color: #0b2a4a;");

        TextField nameField = new TextField(table.getName());
        nameField.setPromptText("Nome da tabela");
        Button rename = new Button("Renomear");
        rename.setOnAction(event -> {
            String name = nameField.getText() == null ? "" : nameField.getText().trim();
            if (name.isEmpty()) {
                feedback.setText("O nome da tabela não pode ser vazio.");
                return;
            }
            table.setName(name);
            feedback.setText("Tabela renomeada para " + name + ".");
            onChange.run();
        });
        HBox nameBox = new HBox(8, new Label("Tabela"), nameField, rename);
        HBox.setHgrow(nameField, Priority.ALWAYS);

        TableColumn<Column, String> nameCol = new TableColumn<>("Coluna");
        nameCol.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue().getName()));
        TableColumn<Column, String> typeCol = new TableColumn<>("Tipo");
        typeCol.setCellValueFactory(cell -> new SimpleStringProperty(describe(cell.getValue())));
        TableColumn<Column, String> nullCol = new TableColumn<>("NULL?");
        nullCol.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().isNullable() ? "sim" : "NOT NULL"));
        TableColumn<Column, String> defaultCol = new TableColumn<>("Default");
        defaultCol.setCellValueFactory(cell -> new SimpleStringProperty(
                cell.getValue().getDefaultValue() == null ? "—" : cell.getValue().getDefaultValue()));
        columnTable.getColumns().addAll(List.of(nameCol, typeCol, nullCol, defaultCol));
        columnTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        refreshColumns();

        TextField columnName = new TextField();
        columnName.setPromptText("nova_coluna");
        ComboBox<String> typeBox = new ComboBox<>();
        typeBox.getItems().addAll(TYPES);
        typeBox.setValue("VARCHAR");
        typeBox.setEditable(true);
        TextField lengthField = new TextField();
        lengthField.setPromptText("tam.");
        lengthField.setPrefWidth(64);
        CheckBox nullableBox = new CheckBox("Aceita NULL");
        nullableBox.setSelected(true);
        CheckBox autoBox = new CheckBox("Auto-incremento");
        TextField defaultField = new TextField();
        defaultField.setPromptText("DEFAULT (opcional)");
        Button add = new Button("Adicionar coluna");
        add.setOnAction(event -> {
            String name = columnName.getText() == null ? "" : columnName.getText().trim();
            if (name.isEmpty()) {
                feedback.setText("Informe o nome da coluna.");
                return;
            }
            if (table.findColumn(name) != null) {
                feedback.setText("A coluna " + name + " já existe em " + table.getName() + ".");
                return;
            }
            try {
                Column column = new Column(name, typeBox.getValue(), nullableBox.isSelected());
                if (!lengthField.getText().isBlank()) {
                    column.setLength(Integer.parseInt(lengthField.getText().trim()));
                }
                column.setDefaultValue(defaultField.getText());
                column.setAutoIncrement(autoBox.isSelected());
                table.addColumn(column);
                columnName.clear();
                defaultField.clear();
                feedback.setText("Coluna " + name + " adicionada.");
                refreshColumns();
                onChange.run();
            } catch (RuntimeException e) {
                feedback.setText(e.getMessage());
            }
        });
        Button remove = new Button("Remover selecionada");
        remove.setOnAction(event -> {
            Column selected = columnTable.getSelectionModel().getSelectedItem();
            if (selected == null) {
                feedback.setText("Selecione uma coluna para remover.");
                return;
            }
            table.removeColumn(selected);
            feedback.setText("Coluna " + selected.getName() + " removida.");
            refreshColumns();
            onChange.run();
        });

        HBox addBox = new HBox(8, columnName, typeBox, lengthField, nullableBox, autoBox);
        HBox addBox2 = new HBox(8, defaultField, add, remove);
        HBox.setHgrow(defaultField, Priority.ALWAYS);
        feedback.setWrapText(true);

        VBox box = new VBox(10, nameBox, new Label("Colunas"), columnTable,
                new Label("Nova coluna"), addBox, addBox2, feedback);
        VBox.setVgrow(columnTable, Priority.ALWAYS);
        setCenter(box);
    }

    private void refreshColumns() {
        columnTable.getItems().setAll(table.getColumns());
    }

    private String describe(Column column) {
        StringBuilder sb = new StringBuilder(column.getDataType());
        if (column.getLength() != null) sb.append('(').append(column.getLength()).append(')');
        else if (column.getPrecision() != null) {
            sb.append('(').append(column.getPrecision());
            if (column.getScale() != null) sb.append(',').append(column.getScale());
            sb.append(')');
        }
        if (column.isAutoIncrement()) sb.append(" ⤴");
        if (table.isPrimaryKeyColumn(column.getName())) sb.append(" · PK");
        return sb.toString();
    }
}
