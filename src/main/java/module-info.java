module com.fileconverter.fileconverter {
    requires javafx.controls;
    requires javafx.fxml;
    requires com.fasterxml.jackson.databind;
    requires com.fasterxml.jackson.dataformat.csv;
    requires com.fasterxml.jackson.dataformat.xml;
    requires flexmark.util.data;
    requires flexmark;
    requires flexmark.util.ast;
    requires org.apache.pdfbox;
    requires org.apache.poi.ooxml;
    requires java.desktop;


    opens com.fileconverter.fileconverter to javafx.fxml;
    exports com.fileconverter.fileconverter;
}