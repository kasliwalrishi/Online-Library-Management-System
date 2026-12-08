package library;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jsoup.Jsoup;

final class BookDocument implements AutoCloseable {
  record Chapter(String name, int offset) {
    public String toString() {
      return name;
    }
  }

  final String text;
  final java.util.List<Chapter> chapters;
  private final PDDocument pdf;

  private BookDocument(String text, java.util.List<Chapter> chapters, PDDocument pdf) {
    this.text = text;
    this.chapters = chapters;
    this.pdf = pdf;
  }

  static BookDocument text(String text) {
    var chapters = new ArrayList<Chapter>();
    chapters.add(new Chapter("Beginning", 0));
    var m =
        java.util.regex.Pattern.compile(
                "(?im)^\\s*(?:chapter|part|book)\\s+[0-9ivxlcdm]+[^\\r\\n]{0,90}")
            .matcher(text);
    while (m.find() && chapters.size() < 300)
      chapters.add(new Chapter(m.group().trim(), m.start()));
    return new BookDocument(text, chapters, null);
  }

  static BookDocument load(Path file) throws Exception {
    if (Files.size(file) > 30_000_000) throw new IOException("File exceeds 30 MB.");
    String n = file.toString().toLowerCase(Locale.ROOT);
    if (n.endsWith(".pdf")) {
      PDDocument pdf = Loader.loadPDF(file.toFile());
      if (pdf.isEncrypted()) {
        pdf.close();
        throw new IOException("Encrypted PDFs are not supported.");
      }
      var chapters = new ArrayList<Chapter>();
      for (int i = 0; i < pdf.getNumberOfPages(); i++)
        chapters.add(new Chapter("Page " + (i + 1), i));
      return new BookDocument("", chapters, pdf);
    }
    if (n.endsWith(".epub")) return epub(file);
    String source = Files.readString(file, StandardCharsets.UTF_8);
    return n.endsWith(".html") || n.endsWith(".htm") ? htmlDocument(source) : text(source);
  }

  private static String html(String source) {
    var doc = Jsoup.parse(source);
    doc.select("script,style,iframe,object").remove();
    doc.select("h1,h2,h3,p,li,div,section").forEach(el -> el.appendText("\n\n"));
    return doc.body().wholeText();
  }

  private static BookDocument htmlDocument(String source) {
    String content = html(source);
    var headings = Jsoup.parse(source).select("h1,h2,h3");
    var chapters = new ArrayList<Chapter>();
    int after = 0;
    for (var heading : headings) {
      String name = heading.text();
      int at = content.indexOf(name, after);
      if (at >= 0) {
        chapters.add(new Chapter(name, at));
        after = at + name.length();
      }
    }
    if (chapters.isEmpty()) chapters.add(new Chapter("Beginning", 0));
    return new BookDocument(content, chapters, null);
  }

  private static org.w3c.dom.Document xml(byte[] bytes) throws Exception {
    var f = javax.xml.parsers.DocumentBuilderFactory.newInstance();
    f.setNamespaceAware(true);
    f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    f.setFeature("http://xml.org/sax/features/external-general-entities", false);
    f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
    f.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_DTD, "");
    f.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
    return f.newDocumentBuilder().parse(new ByteArrayInputStream(bytes));
  }

  private static BookDocument epub(Path file) throws Exception {
    Map<String, byte[]> entries = new HashMap<>();
    long total = 0;
    try (ZipInputStream z = new ZipInputStream(Files.newInputStream(file))) {
      ZipEntry e;
      while ((e = z.getNextEntry()) != null) {
        if (e.isDirectory()) continue;
        byte[] b = z.readNBytes(5_000_001);
        total += b.length;
        if (b.length > 5_000_000 || total > 40_000_000 || entries.size() > 3000)
          throw new IOException("EPUB exceeds safe expanded size.");
        entries.put(e.getName(), b);
      }
    }
    if (entries.containsKey("META-INF/encryption.xml"))
      throw new IOException("Encrypted EPUBs are not supported.");
    byte[] container = entries.get("META-INF/container.xml");
    if (container == null) throw new IOException("Invalid EPUB container.");
    var roots = xml(container).getElementsByTagNameNS("*", "rootfile");
    if (roots.getLength() == 0) throw new IOException("EPUB package missing.");
    String packageName = ((org.w3c.dom.Element) roots.item(0)).getAttribute("full-path");
    byte[] packageBytes = entries.get(packageName);
    if (packageBytes == null) throw new IOException("EPUB package missing.");
    var opf = xml(packageBytes);
    Map<String, String> hrefs = new HashMap<>();
    var items = opf.getElementsByTagNameNS("*", "item");
    for (int i = 0; i < items.getLength(); i++) {
      var el = (org.w3c.dom.Element) items.item(i);
      hrefs.put(el.getAttribute("id"), el.getAttribute("href"));
    }
    var spine = opf.getElementsByTagNameNS("*", "itemref");
    StringBuilder text = new StringBuilder();
    var chapters = new ArrayList<Chapter>();
    String base =
        packageName.contains("/") ? packageName.substring(0, packageName.lastIndexOf('/') + 1) : "";
    for (int i = 0; i < spine.getLength(); i++) {
      var el = (org.w3c.dom.Element) spine.item(i);
      String href = hrefs.get(el.getAttribute("idref"));
      if (href == null) continue;
      String path =
          java.net.URI.create("https://epub.invalid/" + base).resolve(href).getPath().substring(1);
      byte[] content = entries.get(path);
      if (content == null) continue;
      var doc = Jsoup.parse(new String(content, StandardCharsets.UTF_8));
      doc.select("script,style,iframe,object").remove();
      String title =
          doc.select("h1,h2,title").stream()
              .findFirst()
              .map(org.jsoup.nodes.Element::text)
              .orElse("Chapter " + (i + 1));
      chapters.add(new Chapter(title, text.length()));
      text.append(html(new String(content, StandardCharsets.UTF_8))).append("\n\n");
    }
    if (text.length() == 0) throw new IOException("EPUB has no readable spine content.");
    return new BookDocument(text.toString(), chapters, null);
  }

  boolean isPdf() {
    return pdf != null;
  }

  int total() {
    return isPdf() ? pdf.getNumberOfPages() : text.length();
  }

  synchronized java.awt.image.BufferedImage page(int page, float zoom) throws IOException {
    var box = pdf.getPage(page).getCropBox();
    float scale = Math.min(zoom, Math.min(1800f / box.getWidth(), 2400f / box.getHeight()));
    return new PDFRenderer(pdf).renderImage(page, Math.max(.1f, scale));
  }

  synchronized int findPdf(String term, int start) throws IOException {
    PDFTextStripper strip = new PDFTextStripper();
    for (int n = 0; n < pdf.getNumberOfPages(); n++) {
      int p = (start + n) % pdf.getNumberOfPages();
      strip.setStartPage(p + 1);
      strip.setEndPage(p + 1);
      if (strip.getText(pdf).toLowerCase(Locale.ROOT).contains(term.toLowerCase(Locale.ROOT)))
        return p;
    }
    return -1;
  }

  public synchronized void close() throws IOException {
    if (pdf != null) pdf.close();
  }
}
