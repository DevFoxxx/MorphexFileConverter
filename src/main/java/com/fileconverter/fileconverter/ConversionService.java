package com.fileconverter.fileconverter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.dataformat.csv.CsvMapper;
import com.fasterxml.jackson.dataformat.csv.CsvSchema;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.List;

/**
 * Central conversion engine.
 * Each convert() call receives source File + target extension
 * and returns the converted File (in the system temp directory).
 */
public class ConversionService {

    // ── Supported conversion matrix ───────────────────────────────
    private static final Map<String, Set<String>> SUPPORTED = new LinkedHashMap<>();

    static {
        SUPPORTED.put("PDF",  new LinkedHashSet<>(List.of("TXT", "PNG")));
        SUPPORTED.put("DOCX", new LinkedHashSet<>(List.of("TXT", "PDF")));
        SUPPORTED.put("XLSX", new LinkedHashSet<>(List.of("CSV", "TXT")));
        SUPPORTED.put("TXT",  new LinkedHashSet<>(List.of("PDF", "MD")));
        SUPPORTED.put("MD",   new LinkedHashSet<>(List.of("HTML", "TXT")));
        SUPPORTED.put("PNG",  new LinkedHashSet<>(List.of("JPG", "WEBP", "BMP", "GIF")));
        SUPPORTED.put("JPG",  new LinkedHashSet<>(List.of("PNG", "WEBP", "BMP", "GIF")));
        SUPPORTED.put("WEBP", new LinkedHashSet<>(List.of("PNG", "JPG")));
        SUPPORTED.put("BMP",  new LinkedHashSet<>(List.of("PNG", "JPG")));
        SUPPORTED.put("GIF",  new LinkedHashSet<>(List.of("PNG", "JPG")));
        SUPPORTED.put("CSV",  new LinkedHashSet<>(List.of("JSON", "XML", "TXT")));
        SUPPORTED.put("JSON", new LinkedHashSet<>(List.of("XML", "CSV", "TXT")));
        SUPPORTED.put("XML",  new LinkedHashSet<>(List.of("JSON", "TXT")));
    }

    public static Map<String, Set<String>> getSupportedConversions() {
        return Collections.unmodifiableMap(SUPPORTED);
    }

    public static Set<String> getTargetsFor(String inputExt) {
        return SUPPORTED.getOrDefault(inputExt.toUpperCase(), Collections.emptySet());
    }

    // ── Main entry point ──────────────────────────────────────────
    public File convert(File source, String targetExt) throws Exception {
        String srcExt = getExtension(source.getName()).toUpperCase();
        String tgtExt = targetExt.toUpperCase();

        String baseName = stripExtension(source.getName());
        File output = File.createTempFile(baseName + "_converted_", "." + tgtExt.toLowerCase());
        output.deleteOnExit();

        switch (srcExt + "->" + tgtExt) {

            // ── PDF ───────────────────────────────────────────────
            case "PDF->TXT"  -> pdfToTxt(source, output);
            case "PDF->PNG"  -> pdfToPng(source, output);

            // ── DOCX ──────────────────────────────────────────────
            case "DOCX->TXT" -> docxToTxt(source, output);
            case "DOCX->PDF" -> docxToPdf(source, output);

            // ── XLSX ──────────────────────────────────────────────
            case "XLSX->CSV" -> xlsxToCsv(source, output);
            case "XLSX->TXT" -> xlsxToTxt(source, output);

            // ── TXT ───────────────────────────────────────────────
            case "TXT->PDF"  -> txtToPdf(source, output);
            case "TXT->MD"   -> txtToMd(source, output);

            // ── MARKDOWN ──────────────────────────────────────────
            case "MD->HTML"  -> mdToHtml(source, output);
            case "MD->TXT"   -> mdToTxt(source, output);

            // ── IMAGES ────────────────────────────────────────────
            case "PNG->JPG", "JPG->PNG", "PNG->BMP", "JPG->BMP",
                 "BMP->PNG", "BMP->JPG", "GIF->PNG", "GIF->JPG",
                 "PNG->GIF",  "JPG->GIF",
                 "PNG->WEBP", "JPG->WEBP", "WEBP->PNG", "WEBP->JPG"
                    -> imageConvert(source, output, tgtExt);

            // ── DATA ──────────────────────────────────────────────
            case "CSV->JSON" -> csvToJson(source, output);
            case "CSV->XML"  -> csvToXml(source, output);
            case "CSV->TXT"  -> fileCopy(source, output);
            case "JSON->XML" -> jsonToXml(source, output);
            case "JSON->CSV" -> jsonToCsv(source, output);
            case "JSON->TXT" -> jsonToTxt(source, output);
            case "XML->JSON" -> xmlToJson(source, output);
            case "XML->TXT"  -> fileCopy(source, output);

            default -> throw new UnsupportedOperationException(
                    "Conversion " + srcExt + " → " + tgtExt + " is not supported.");
        }

        return output;
    }

    // ══════════════════════════════════════════════════════════════
    //  PDF
    // ══════════════════════════════════════════════════════════════
    private void pdfToTxt(File src, File out) throws Exception {
        try (PDDocument doc = Loader.loadPDF(src)) {
            PDFTextStripper stripper = new PDFTextStripper();
            String text = stripper.getText(doc);
            Files.writeString(out.toPath(), text, StandardCharsets.UTF_8);
        }
    }

    private void pdfToPng(File src, File out) throws Exception {
        try (PDDocument doc = Loader.loadPDF(src)) {
            // Render first page only
            org.apache.pdfbox.rendering.PDFRenderer renderer =
                    new org.apache.pdfbox.rendering.PDFRenderer(doc);
            BufferedImage image = renderer.renderImageWithDPI(0, 150);
            ImageIO.write(image, "PNG", out);
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  DOCX
    // ══════════════════════════════════════════════════════════════
    private void docxToTxt(File src, File out) throws Exception {
        try (XWPFDocument doc = new XWPFDocument(new FileInputStream(src));
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
            Files.writeString(out.toPath(), extractor.getText(), StandardCharsets.UTF_8);
        }
    }

    private void docxToPdf(File src, File out) throws Exception {
        // Extract text from DOCX and build a simple PDF with PDFBox
        // (Full layout fidelity would require docx4j + FO renderer;
        //  this gives a clean, readable PDF from the raw text)
        try (XWPFDocument doc = new XWPFDocument(new FileInputStream(src));
             XWPFWordExtractor extractor = new XWPFWordExtractor(doc)) {
            String text = extractor.getText();
            writePlainTextToPdf(text, out);
        }
    }

    // ══════════════════════════════════════════════════════════════
    //  XLSX
    // ══════════════════════════════════════════════════════════════
    private void xlsxToCsv(File src, File out) throws Exception {
        try (XSSFWorkbook wb = new XSSFWorkbook(new FileInputStream(src));
             PrintWriter pw = new PrintWriter(out, StandardCharsets.UTF_8)) {
            var sheet = wb.getSheetAt(0);
            for (var row : sheet) {
                StringBuilder sb = new StringBuilder();
                for (var cell : row) {
                    if (sb.length() > 0) sb.append(',');
                    String val = switch (cell.getCellType()) {
                        case NUMERIC -> String.valueOf(cell.getNumericCellValue());
                        case BOOLEAN -> String.valueOf(cell.getBooleanCellValue());
                        default      -> cell.toString();
                    };
                    // CSV-escape
                    if (val.contains(",") || val.contains("\"") || val.contains("\n")) {
                        val = "\"" + val.replace("\"", "\"\"") + "\"";
                    }
                    sb.append(val);
                }
                pw.println(sb);
            }
        }
    }

    private void xlsxToTxt(File src, File out) throws Exception {
        xlsxToCsv(src, out); // same layout, just .txt extension
    }

    // ══════════════════════════════════════════════════════════════
    //  TXT
    // ══════════════════════════════════════════════════════════════
    private void txtToPdf(File src, File out) throws Exception {
        String text = Files.readString(src.toPath(), StandardCharsets.UTF_8);
        writePlainTextToPdf(text, out);
    }

    private void txtToMd(File src, File out) throws Exception {
        // Wrap plain text as a Markdown code block
        String text = Files.readString(src.toPath(), StandardCharsets.UTF_8);
        Files.writeString(out.toPath(), "```\n" + text + "\n```\n", StandardCharsets.UTF_8);
    }

    // ══════════════════════════════════════════════════════════════
    //  MARKDOWN
    // ══════════════════════════════════════════════════════════════
    private void mdToHtml(File src, File out) throws Exception {
        String md = Files.readString(src.toPath(), StandardCharsets.UTF_8);
        MutableDataSet opts = new MutableDataSet();
        Parser parser = Parser.builder(opts).build();
        HtmlRenderer renderer = HtmlRenderer.builder(opts).build();
        Node document = parser.parse(md);
        String html = "<!DOCTYPE html><html><head><meta charset=\"UTF-8\"><style>"
                + "body{font-family:sans-serif;max-width:800px;margin:auto;padding:2em;line-height:1.6}"
                + "pre{background:#f4f4f4;padding:1em;border-radius:4px}"
                + "code{background:#f4f4f4;padding:0.2em 0.4em;border-radius:3px}"
                + "</style></head><body>"
                + renderer.render(document)
                + "</body></html>";
        Files.writeString(out.toPath(), html, StandardCharsets.UTF_8);
    }

    private void mdToTxt(File src, File out) throws Exception {
        // Strip Markdown syntax — very lightweight approach
        String md = Files.readString(src.toPath(), StandardCharsets.UTF_8);
        String txt = md
                .replaceAll("(?m)^#{1,6}\\s*", "")    // headings
                .replaceAll("\\*{1,2}([^*]+)\\*{1,2}", "$1") // bold/italic
                .replaceAll("`{1,3}[^`]*`{1,3}", "")   // code
                .replaceAll("!?\\[([^]]+)]\\([^)]+\\)", "$1") // links/images
                .replaceAll("(?m)^[->*+]\\s+", "")      // blockquotes / lists
                .replaceAll("\n{3,}", "\n\n");
        Files.writeString(out.toPath(), txt, StandardCharsets.UTF_8);
    }

    // ══════════════════════════════════════════════════════════════
    //  IMAGES
    // ══════════════════════════════════════════════════════════════
    private void imageConvert(File src, File out, String targetFmt) throws Exception {
        BufferedImage img = ImageIO.read(src);
        if (img == null) throw new IOException("Cannot read image: " + src.getName());

        String fmt = targetFmt.toLowerCase();
        // JPEG doesn't support transparency — convert to white background
        if (fmt.equals("jpg") || fmt.equals("jpeg")) {
            BufferedImage rgb = new BufferedImage(img.getWidth(), img.getHeight(),
                    BufferedImage.TYPE_INT_RGB);
            Graphics2D g = rgb.createGraphics();
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, rgb.getWidth(), rgb.getHeight());
            g.drawImage(img, 0, 0, null);
            g.dispose();
            img = rgb;
            fmt = "jpg";
        }

        // GIF — reduce to indexed color
        if (fmt.equals("gif")) {
            BufferedImage indexed = new BufferedImage(
                    img.getWidth(), img.getHeight(), BufferedImage.TYPE_BYTE_INDEXED);
            Graphics2D g = indexed.createGraphics();
            g.drawImage(img, 0, 0, null);
            g.dispose();
            img = indexed;
        }

        // TwelveMonkeys handles WEBP automatically via SPI
        boolean written = ImageIO.write(img, fmt, out);
        if (!written) throw new IOException("No ImageIO writer found for format: " + fmt);
    }

    // ══════════════════════════════════════════════════════════════
    //  DATA — CSV / JSON / XML
    // ══════════════════════════════════════════════════════════════
    private void csvToJson(File src, File out) throws Exception {
        CsvMapper csvMapper = new CsvMapper();
        CsvSchema schema = CsvSchema.emptySchema().withHeader();
        List<Map<?, ?>> rows = csvMapper
                .readerFor(Map.class)
                .with(schema)
                .<Map<?, ?>>readValues(src)
                .readAll();

        ObjectMapper json = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
        json.writeValue(out, rows);
    }

    private void csvToXml(File src, File out) throws Exception {
        CsvMapper csvMapper = new CsvMapper();
        CsvSchema schema = CsvSchema.emptySchema().withHeader();
        List<Map<?, ?>> rows = csvMapper
                .readerFor(Map.class)
                .with(schema)
                .<Map<?, ?>>readValues(src)
                .readAll();

        XmlMapper xmlMapper = new XmlMapper();
        xmlMapper.enable(SerializationFeature.INDENT_OUTPUT);

        // Wrap rows in a root element
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("row", rows);
        xmlMapper.writer().withRootName("data").writeValue(out, root);
    }

    private void jsonToXml(File src, File out) throws Exception {
        ObjectMapper jsonMapper = new ObjectMapper();
        JsonNode node = jsonMapper.readTree(src);
        XmlMapper xmlMapper = new XmlMapper();
        xmlMapper.enable(SerializationFeature.INDENT_OUTPUT);
        xmlMapper.writer().withRootName("root").writeValue(out, node);
    }

    private void jsonToCsv(File src, File out) throws Exception {
        ObjectMapper jsonMapper = new ObjectMapper();
        JsonNode root = jsonMapper.readTree(src);

        // Expect a JSON array of objects
        if (!root.isArray() || root.isEmpty())
            throw new IllegalArgumentException("JSON must be an array of objects for CSV conversion.");

        CsvMapper csvMapper = new CsvMapper();
        // Build schema from first object's keys
        CsvSchema.Builder schemaBuilder = CsvSchema.builder();
        root.get(0).fieldNames().forEachRemaining(schemaBuilder::addColumn);
        CsvSchema schema = schemaBuilder.build().withHeader();

        csvMapper.writer(schema).writeValue(out, root);
    }

    private void jsonToTxt(File src, File out) throws Exception {
        // Pretty-print JSON as text
        ObjectMapper mapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
        JsonNode node = mapper.readTree(src);
        Files.writeString(out.toPath(), mapper.writeValueAsString(node), StandardCharsets.UTF_8);
    }

    private void xmlToJson(File src, File out) throws Exception {
        XmlMapper xmlMapper = new XmlMapper();
        JsonNode node = xmlMapper.readTree(src);
        ObjectMapper jsonMapper = new ObjectMapper().enable(SerializationFeature.INDENT_OUTPUT);
        jsonMapper.writeValue(out, node);
    }

    // ══════════════════════════════════════════════════════════════
    //  SHARED HELPERS
    // ══════════════════════════════════════════════════════════════

    /** Write multi-line plain text into a well-formatted PDF. */
    private void writePlainTextToPdf(String text, File out) throws Exception {
        float margin   = 50f;
        float fontSize = 11f;
        float leading  = 14f;
        float pageW    = PDRectangle.A4.getWidth();
        float pageH    = PDRectangle.A4.getHeight();
        float maxWidth = pageW - 2 * margin;

        try (PDDocument pdf = new PDDocument()) {
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            // Split text into lines, then wrap long lines
            List<String> lines = new ArrayList<>();
            for (String raw : text.split("\r?\n", -1)) {
                if (raw.isEmpty()) { lines.add(""); continue; }
                // word-wrap
                StringBuilder cur = new StringBuilder();
                for (String word : raw.split(" ")) {
                    String candidate = cur.isEmpty() ? word : cur + " " + word;
                    float w = font.getStringWidth(sanitize(candidate)) / 1000f * fontSize;
                    if (w > maxWidth && !cur.isEmpty()) {
                        lines.add(cur.toString());
                        cur = new StringBuilder(word);
                    } else {
                        cur = new StringBuilder(candidate);
                    }
                }
                if (!cur.isEmpty()) lines.add(cur.toString());
            }

            // Paginate
            PDPage page = null;
            PDPageContentStream cs = null;
            float y = 0;

            for (String line : lines) {
                if (page == null || y < margin + leading) {
                    if (cs != null) { cs.endText(); cs.close(); }
                    page = new PDPage(PDRectangle.A4);
                    pdf.addPage(page);
                    cs = new PDPageContentStream(pdf, page);
                    cs.setFont(font, fontSize);
                    cs.setLeading(leading);
                    cs.beginText();
                    y = pageH - margin;
                    cs.newLineAtOffset(margin, y);
                }
                cs.showText(sanitize(line));
                cs.newLine();
                y -= leading;
            }

            if (cs != null) { cs.endText(); cs.close(); }
            pdf.save(out);
        }
    }

    private String sanitize(String s) {
        // PDFBox Type1 fonts accept only Latin-1 — replace unsupported chars
        return s.chars()
                .map(c -> c > 255 ? '?' : c)
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append)
                .toString();
    }

    private void fileCopy(File src, File out) throws Exception {
        Files.copy(src.toPath(), out.toPath(),
                java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    public static String getExtension(String filename) {
        int i = filename.lastIndexOf('.');
        return i >= 0 ? filename.substring(i + 1) : "";
    }

    public static String stripExtension(String filename) {
        int i = filename.lastIndexOf('.');
        return i >= 0 ? filename.substring(0, i) : filename;
    }
}