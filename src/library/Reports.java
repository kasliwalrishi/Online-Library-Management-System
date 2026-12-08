package library;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;

final class Reports {
  static void write(java.util.List<Map<String, Object>> rows, Path path, boolean pdf)
      throws Exception {
    if (!pdf) {
      StringBuilder b = new StringBuilder();
      b.append(
              rows.get(0).keySet().stream()
                  .map(Reports::csv)
                  .collect(java.util.stream.Collectors.joining(",")))
          .append("\r\n");
      for (var r : rows)
        b.append(
                r.values().stream()
                    .map(v -> csv(v == null ? "" : v.toString()))
                    .collect(java.util.stream.Collectors.joining(",")))
            .append("\r\n");
      Files.writeString(path, b, StandardCharsets.UTF_8);
      return;
    }
    try (PDDocument doc = new PDDocument()) {
      PDPageContentStream stream = null;
      try {
        int line = 0;
        for (var row : rows) {
          if (stream == null || line > 44) {
            if (stream != null) {
              stream.endText();
              stream.close();
            }
            PDPage page = new PDPage();
            doc.addPage(page);
            stream = new PDPageContentStream(doc, page);
            stream.beginText();
            stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 9);
            stream.newLineAtOffset(35, 750);
            stream.showText("LIBRARY / ONE - Report");
            stream.newLineAtOffset(0, -22);
            line = 0;
          }
          for (var e : row.entrySet()) {
            String text =
                (e.getKey() + ": " + Objects.toString(e.getValue(), ""))
                    .replaceAll("[^\\x20-\\x7E]", "?");
            for (int start = 0; start < text.length(); start += 105) {
              if (line > 46) {
                stream.endText();
                stream.close();
                PDPage page = new PDPage();
                doc.addPage(page);
                stream = new PDPageContentStream(doc, page);
                stream.beginText();
                stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 9);
                stream.newLineAtOffset(35, 750);
                line = 0;
              }
              stream.showText(text.substring(start, Math.min(text.length(), start + 105)));
              stream.newLineAtOffset(0, -14);
              line++;
            }
          }
          stream.newLineAtOffset(0, -12);
          line++;
        }
        if (stream != null) stream.endText();
      } finally {
        if (stream != null) stream.close();
      }
      doc.save(path.toFile());
    }
  }

  static String csv(String s) {
    if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) s = "'" + s;
    return "\"" + s.replace("\"", "\"\"") + "\"";
  }
}
