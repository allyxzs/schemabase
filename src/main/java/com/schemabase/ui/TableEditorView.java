package com.schemabase.ui;

import com.schemabase.model.Column;
import com.schemabase.model.Table;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;

/**
 * Editor visual de tabelas do SchemaBase.
 */
public class TableEditorView extends BorderPane {

    private final Table table;
    private final TableView<Column> columnTable;
    private final TextField nameField;
    private final TextField typeField;
    private final CheckBox nullableBox;

    public TableEditorView(Table table) {
        this.table = table;
        setPadding(new Insets(15));

        nameField = new TextField(table.getName());
        typeField = new TextField();
        nullableBox = new CheckBox("Nullable");

        columnTable = new TableView<>();
        TableColumn<Column, String> nameCol = new TableColumn<>("Nome");
        nameCol.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getName()));
        TableColumn<Column, String> typeCol = new TableColumn<>("Tipo");
        typeCol.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(cell.getValue().getDataType()));
        columnTable.getColumns().addAll(nameCol, typeCol);
        columnTable.getItems().addAll(table.getColumns());

        VBox left = new VBox(10);
        left.getChildren().addAll(new Label("Nome da Tabela"), nameField,
                new Label("Colunas"), columnTable);

        HBox addBox = new HBox(10);
        addBox.getChildren().addAll(typeField, nullableBox, new Button("Adicionar Coluna"));
        left.getChildren().add(addBox);

        setLeft(left);
        setRight(new Label("Visualização do esquema em breve"));
    }
}