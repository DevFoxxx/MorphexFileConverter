package com.fileconverter.fileconverter;

import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.scene.control.*;
import javafx.scene.input.DragEvent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.util.Duration;

import java.io.File;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ResourceBundle;
import java.util.Set;

public class HelloController implements Initializable {

    // ── Format selectors ──────────────────────────────────────────
    @FXML private ComboBox<String> inputFormat;
    @FXML private ComboBox<String> outputFormat;
    @FXML private Label inputFormatIcon;
    @FXML private Label outputFormatIcon;

    // ── Upload zone ───────────────────────────────────────────────
    @FXML private StackPane dropZone;
    @FXML private Label selectedFileName;

    // ── File info bar ─────────────────────────────────────────────
    @FXML private HBox fileInfoBar;
    @FXML private Label fileTypeLabel;
    @FXML private Label fileNameLabel;
    @FXML private Label fileSizeLabel;

    // ── Progress ──────────────────────────────────────────────────
    @FXML private VBox progressSection;
    @FXML private ProgressBar conversionProgress;
    @FXML private Label progressLabel;
    @FXML private Label progressPercent;

    // ── Misc ──────────────────────────────────────────────────────
    @FXML private Button convertBtn;
    @FXML private Label statusLabel;

    // ── State ─────────────────────────────────────────────────────
    private File selectedFile = null;
    private final ConversionService conversionService = new ConversionService();

    private static final java.util.Map<String, String> FORMAT_ICONS =
            new java.util.LinkedHashMap<>() {{
                put("PDF",  "📄"); put("DOCX", "📝"); put("XLSX", "📊");
                put("TXT",  "🗒"); put("MD",   "📋");
                put("PNG",  "🖼"); put("JPG",  "🖼"); put("WEBP", "🖼");
                put("BMP",  "🖼"); put("GIF",  "🎞");
                put("CSV",  "📉"); put("JSON", "{}"); put("XML",  "</>");
            }};

    // ─────────────────────────────────────────────────────────────
    @Override
    public void initialize(URL url, ResourceBundle rb) {
        // Populate FROM combo with all supported input formats
        inputFormat.setItems(FXCollections.observableArrayList(
                ConversionService.getSupportedConversions().keySet()
        ));

        // When FROM changes, update the TO options
        inputFormat.setOnAction(e -> {
            updateIcon(inputFormat, inputFormatIcon);
            refreshOutputFormats();
        });
        outputFormat.setOnAction(e -> updateIcon(outputFormat, outputFormatIcon));

        // Drag & drop
        dropZone.setOnDragOver(this::onDragOver);
        dropZone.setOnDragDropped(this::onDragDropped);
        dropZone.setOnDragEntered(ev -> dropZone.getStyleClass().add("drag-over"));
        dropZone.setOnDragExited(ev  -> dropZone.getStyleClass().remove("drag-over"));
    }

    // ── Helpers ───────────────────────────────────────────────────
    private void updateIcon(ComboBox<String> combo, Label icon) {
        String val = combo.getValue();
        icon.setText(val != null ? FORMAT_ICONS.getOrDefault(val, "?") : "?");
    }

    private void refreshOutputFormats() {
        String in = inputFormat.getValue();
        if (in == null) return;
        Set<String> targets = ConversionService.getTargetsFor(in);
        outputFormat.setItems(FXCollections.observableArrayList(targets));
        outputFormat.setValue(null);
        outputFormatIcon.setText("?");
    }

    // ── File selection ────────────────────────────────────────────
    @FXML
    protected void onSelectFileClick() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Select a file to convert");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("All supported files",
                        "*.pdf","*.docx","*.xlsx","*.txt","*.md",
                        "*.png","*.jpg","*.jpeg","*.webp","*.bmp","*.gif",
                        "*.csv","*.json","*.xml"),
                new FileChooser.ExtensionFilter("Documents", "*.pdf","*.docx","*.xlsx","*.txt","*.md"),
                new FileChooser.ExtensionFilter("Images",    "*.png","*.jpg","*.jpeg","*.webp","*.bmp","*.gif"),
                new FileChooser.ExtensionFilter("Data",      "*.csv","*.json","*.xml"),
                new FileChooser.ExtensionFilter("All Files", "*.*")
        );
        File file = chooser.showOpenDialog(dropZone.getScene().getWindow());
        if (file != null) loadFile(file);
    }

    @FXML
    protected void onRemoveFileClick() {
        selectedFile = null;
        selectedFileName.setText("");
        fileInfoBar.setVisible(false);
        fileInfoBar.setManaged(false);
        clearStatus();
    }

    // ── Convert ───────────────────────────────────────────────────
    @FXML
    protected void onConvertClick() {
        if (selectedFile == null)           { showError("⚠  Select a file first.");         return; }
        if (inputFormat.getValue() == null)  { showError("⚠  Select the input format.");    return; }
        if (outputFormat.getValue() == null) { showError("⚠  Select the output format.");   return; }

        String tgt = outputFormat.getValue();
        convertBtn.setDisable(true);
        clearStatus();

        // Show indeterminate progress while working
        progressSection.setVisible(true);
        progressSection.setManaged(true);
        conversionProgress.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
        progressPercent.setText("...");
        progressLabel.setText("CONVERTING...");

        // Run conversion off the FX thread
        Thread worker = new Thread(() -> {
            try {
                File result = conversionService.convert(selectedFile, tgt);

                // Animate to 100% then ask where to save
                Platform.runLater(() -> {
                    progressLabel.setText("SAVING...");
                    Timeline finish = new Timeline(
                            new KeyFrame(Duration.millis(400),
                                    new KeyValue(conversionProgress.progressProperty(), 1.0))
                    );
                    finish.setOnFinished(e -> {
                        progressSection.setVisible(false);
                        progressSection.setManaged(false);
                        convertBtn.setDisable(false);
                        promptSaveFile(result, tgt);
                    });
                    conversionProgress.setProgress(0);
                    finish.play();
                });

            } catch (UnsupportedOperationException ex) {
                Platform.runLater(() -> {
                    hideProgress();
                    showError("⚠  " + ex.getMessage());
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    hideProgress();
                    showError("✕  Conversion failed: " + ex.getMessage());
                });
            }
        });
        worker.setDaemon(true);
        worker.start();
    }

    // ── Save dialog ───────────────────────────────────────────────
    private void promptSaveFile(File tempFile, String ext) {
        FileChooser saver = new FileChooser();
        saver.setTitle("Save converted file");
        String baseName = ConversionService.stripExtension(selectedFile.getName());
        saver.setInitialFileName(baseName + "_converted." + ext.toLowerCase());
        saver.getExtensionFilters().add(
                new FileChooser.ExtensionFilter(ext + " file", "*." + ext.toLowerCase())
        );
        // Default to user's Downloads folder if it exists
        File downloads = new File(System.getProperty("user.home"), "Downloads");
        if (downloads.exists()) saver.setInitialDirectory(downloads);

        File dest = saver.showSaveDialog(dropZone.getScene().getWindow());
        if (dest != null) {
            try {
                Files.copy(tempFile.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
                showSuccess("✓  Saved to: " + dest.getAbsolutePath());
            } catch (Exception ex) {
                showError("✕  Could not save file: " + ex.getMessage());
            }
        } else {
            // User cancelled save — keep temp file, show info
            showSuccess("✓  Converted! Click Convert again to save.");
        }
    }

    // ── Drag & Drop ───────────────────────────────────────────────
    private void onDragOver(DragEvent event) {
        if (event.getDragboard().hasFiles()) event.acceptTransferModes(TransferMode.COPY);
        event.consume();
    }

    private void onDragDropped(DragEvent event) {
        Dragboard db = event.getDragboard();
        boolean ok = false;
        if (db.hasFiles() && !db.getFiles().isEmpty()) {
            loadFile(db.getFiles().get(0));
            ok = true;
        }
        event.setDropCompleted(ok);
        event.consume();
    }

    // ── Load file into UI ─────────────────────────────────────────
    private void loadFile(File file) {
        selectedFile = file;
        String name = file.getName();
        String ext  = ConversionService.getExtension(name).toUpperCase();
        double mb   = file.length() / (1024.0 * 1024.0);

        selectedFileName.setText(name);
        fileTypeLabel.setText(ext.isEmpty() ? "?" : ext);
        fileNameLabel.setText(name);
        fileSizeLabel.setText(String.format("%.2f MB", mb));
        fileInfoBar.setVisible(true);
        fileInfoBar.setManaged(true);

        // Auto-select input format
        if (FORMAT_ICONS.containsKey(ext)) {
            inputFormat.setValue(ext);
            updateIcon(inputFormat, inputFormatIcon);
            refreshOutputFormats();
        }
        clearStatus();
    }

    // ── Status helpers ────────────────────────────────────────────
    private void hideProgress() {
        progressSection.setVisible(false);
        progressSection.setManaged(false);
        convertBtn.setDisable(false);
    }

    private void clearStatus() {
        statusLabel.setText("");
        statusLabel.getStyleClass().removeAll("error");
    }

    private void showError(String msg) {
        if (!statusLabel.getStyleClass().contains("error"))
            statusLabel.getStyleClass().add("error");
        statusLabel.setText(msg);
    }

    private void showSuccess(String msg) {
        statusLabel.getStyleClass().removeAll("error");
        statusLabel.setText(msg);
    }
}