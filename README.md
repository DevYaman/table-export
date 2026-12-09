# table-export

[![](https://jitpack.io/v/DevYaman/table-export.svg)](https://jitpack.io/#DevYaman/table-export)

A small Java library that turns any table of data into an **Excel (.xlsx)** or **PDF** file with one call.

- Excel: one sheet per table, bold header with filter arrows, frozen header row, real number and date cells, columns sized to their content.
- PDF: header repeated on every page, striped rows, page numbers, automatic landscape for wide tables.
- Arabic is supported (right-to-left sheets and PDF text, embedded DejaVu Sans font).
- No framework needed. Works in Spring Boot or any Java 17+ project.

## Usage

```java
TableData table = TableData.builder("Tickets")
        .subtitle("Exported on 2026-12-09")
        .column("Number")
        .column("Title", 3)                      // 3x wider in the PDF
        .column("Comments", 1, Align.RIGHT)
        .column("Created", 1.5f, Align.CENTER)
        .row("TKT-2026-00001", "Laptop does not turn on", 3, LocalDateTime.now())
        .row("TKT-2026-00002", "Printer jammed", 0, LocalDateTime.now())
        .build();

byte[] xlsx = TableExport.toExcel(table);
byte[] pdf  = TableExport.toPdf(table);

// format chosen at runtime ("excel" / "xlsx" / "pdf"), several tables in one file
ExportFormat format = ExportFormat.from("pdf");
byte[] file = TableExport.export(format, table, otherTable);
```

Cell values can be `String`, numbers, `Boolean`, `LocalDate`, `LocalDateTime`, `java.util.Date`, enums or `null`.

Arabic table (columns run right to left):

```java
TableData.builder("التذاكر").rightToLeft(true).column("الرقم").column("العنوان", 3) ... .build();
```

### Spring MVC download

```java
@GetMapping("/tickets/export")
public ResponseEntity<byte[]> export(@RequestParam String format) {
    ExportFormat f = ExportFormat.from(format);
    byte[] body = TableExport.export(f, buildTable());
    return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(f.getContentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + f.fileName("tickets") + "\"")
            .body(body);
}
```

## Installation

### From GitHub (JitPack)

```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>

<!-- With JitPack the groupId is always com.github.<GitHub user>, whatever the pom says -->
<dependency>
    <groupId>com.github.DevYaman</groupId>
    <artifactId>table-export</artifactId>
    <version>v1.0.0</version>
</dependency>
```

### Local (same computer)

```bash
mvn install
```

```xml
<dependency>
    <groupId>com.ats</groupId>
    <artifactId>table-export</artifactId>
    <version>1.0.0</version>
</dependency>
```

## Publishing a new version

1. Change `<version>` in `pom.xml` (e.g. `1.1.0`) and commit.
2. Create a GitHub release with the tag `v1.1.0`.
3. Open `https://jitpack.io/#DevYaman/table-export` and click **Get it** next to the tag (the first build takes a minute).

## Dependencies

- [Apache POI](https://poi.apache.org/) (Apache 2.0) for Excel
- [OpenPDF](https://github.com/LibrePDF/OpenPDF) (LGPL / MPL) for PDF
- DejaVu Sans font (free license, see `src/main/resources/com/ats/tableexport/fonts/DejaVu-LICENSE.txt`)
