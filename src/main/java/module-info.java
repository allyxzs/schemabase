module com.schemabase {
    requires javafx.controls;
    requires javafx.fxml;
    requires javafx.graphics;
    requires net.sf.jsqlparser;

    exports com.schemabase;
    exports com.schemabase.model;
    exports com.schemabase.generator;
    exports com.schemabase.comparator;
    exports com.schemabase.version;
    exports com.schemabase.diagram;
    exports com.schemabase.validation;
    exports com.schemabase.io;
    exports com.schemabase.cli;
    exports com.schemabase.ui;

    opens com.schemabase.ui to javafx.fxml;
}
