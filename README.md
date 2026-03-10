# FileConverter – Universal File Converter

**FileConverter** (codename *Morphex*) is a desktop application developed in **JavaFX** that allows users to convert files across numerous formats. It features a modern, dark, and responsive interface with **drag & drop** support, animated progress bars, and intelligent target format selection.

---

## 📦 Supported Formats

| Category | Input Formats | Available Conversions (Examples) |
| --- | --- | --- |
| Documents | PDF, DOCX, XLSX, TXT, MD | PDF → TXT/PNG · DOCX → TXT/PDF · XLSX → CSV/TXT · TXT → PDF/MD · MD → HTML/TXT |
| Images | PNG, JPG, WEBP, BMP, GIF | PNG → JPG/WEBP/BMP/GIF · JPG → PNG/WEBP/BMP/GIF · WEBP → PNG/JPG · ... |
| Data | CSV, JSON, XML | CSV → JSON/XML/TXT · JSON → XML/CSV/TXT · XML → JSON/TXT |

> **Note:** The conversion matrix is defined within `ConversionService.java` and can be easily extended.

---

## ✨ Features

* **Sleek Interface** in *dark industrial / neon utility* style (Custom CSS).
* **Automatic Selection** of output formats based on the uploaded file type.
* **Drag & Drop** functionality for quick file loading.
* **File Metadata Preview** (name, size, type).
* **Animated Progress** during the conversion process.
* **Smart Saving** with destination folder selection (defaults to Downloads).
* **Robust Error Handling** with clear UI feedback.
* **Modular Architecture** ready for new format implementations.

---

## 🛠️ Technologies Used

* **Java 21** with JPMS modularity (`module-info.java`).
* **JavaFX 21** (Controls, FXML, CSS).
* **Maven** for dependency management and builds.
* **Apache PDFBox 3** – PDF reading and writing.
* **Apache POI 5** – Text extraction from DOCX and XLSX.
* **Jackson** – JSON, CSV, and XML serialization/deserialization.
* **Flexmark** – Markdown → HTML conversion.
* **TwelveMonkeys** – Support for additional image formats (WEBP, etc.).
* **JUnit 5** – (Dependencies included for future testing).

---

## 🚀 Getting Started

### Prerequisites

* JDK 21 or higher
* Maven 3.8+

### Installation & Execution

1. **Clone the repository**
```bash
git clone https://github.com/your-username/FileConverter.git
cd FileConverter

```


2. **Build and Run with Maven**
```bash
./mvnw clean javafx:run

```


(On Windows, use `mvnw.cmd`)

Alternatively, import the project into an IDE (IntelliJ, Eclipse, VS Code) and run the `Launcher` or `HelloApplication` class.

---

## 📁 Project Structure

```
src/main/java/com/fileconverter/fileconverter/
├── HelloApplication.java      # JavaFX Entry point
├── Launcher.java              # Alternative Launcher (fat JAR support)
├── HelloController.java       # Main UI Controller
├── ConversionService.java     # Conversion Engine
└── module-info.java           # Java Module definition

src/main/resources/com/fileconverter/fileconverter/
├── hello-view.fxml             # User Interface layout
└── converter.css               # Custom CSS styling

```

---

## 🤝 Contributing

If you want to add new conversions or improve the app:

1. Fork the project.
2. Create a feature branch (`git checkout -b feature/new-conversion`).
3. Add your logic in `ConversionService.java` and update the `SUPPORTED` map.
4. Run tests and verify the functionality.
5. Open a Pull Request.

UI improvements and documentation updates are also welcome!

---

## 📄 License

This project is licensed under the **MIT License**. See the [LICENSE](https://www.google.com/search?q=LICENSE) file for details.

---

## 📸 Screenshots

![alt text](preview.png)

---

**Morphex File Converter** © 2025 – Built with ☕ and code.

---