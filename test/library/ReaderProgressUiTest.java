package library;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;
import javax.swing.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;

public final class ReaderProgressUiTest {
  private static int checks;

  private static <T> T edt(Callable<T> task) throws Exception {
    FutureTask<T> future = new FutureTask<>(task);
    SwingUtilities.invokeAndWait(future);
    return future.get();
  }

  private static Object field(Object object, String name) throws Exception {
    Field f = object.getClass().getDeclaredField(name);
    f.setAccessible(true);
    return f.get(object);
  }

  private static Object call(Object object, String name, Class<?>... signature) throws Exception {
    Method m = object.getClass().getDeclaredMethod(name, signature);
    m.setAccessible(true);
    return m.invoke(object);
  }

  private static Object callWith(Object object, String name, Class<?>[] signature, Object... args)
      throws Exception {
    Method m = object.getClass().getDeclaredMethod(name, signature);
    m.setAccessible(true);
    return m.invoke(object, args);
  }

  private static void check(boolean condition, String message) {
    if (!condition) throw new AssertionError(message);
    checks++;
  }

  private static void pause(int ms) throws InterruptedException {
    Thread.sleep(ms);
  }

  private static String longText(String heading) {
    return (heading + "\n" + ("Library reading position restoration. ".repeat(30)) + "\n\n")
        .repeat(500);
  }

  private static Path fixture(Path dir, String ext) throws Exception {
    Path path = dir.resolve("reader-fixture." + ext);
    String content = longText("Chapter 1");
    if (ext.equals("txt")) Files.writeString(path, content, StandardCharsets.UTF_8);
    else if (ext.equals("html"))
      Files.writeString(path, "<html><body><h1>Opening</h1><p>" + content.replace("\n", "</p><p>") + "</p></body></html>");
    else if (ext.equals("epub")) {
      try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(path))) {
        entry(zip, "META-INF/container.xml", "<container xmlns='urn:oasis:names:tc:opendocument:names:container'><rootfiles><rootfile full-path='OEBPS/content.opf'/></rootfiles></container>");
        entry(zip, "OEBPS/content.opf", "<package xmlns='http://www.idpf.org/2007/opf'><manifest><item id='chapter' href='chapter.xhtml'/></manifest><spine><itemref idref='chapter'/></spine></package>");
        entry(zip, "OEBPS/chapter.xhtml", "<html><body><h1>Opening</h1><p>" + content.replace("\n", "</p><p>") + "</p></body></html>");
      }
    } else if (ext.equals("pdf")) {
      try (PDDocument doc = new PDDocument()) {
        for (int i = 1; i <= 3; i++) {
          PDPage page = new PDPage();
          doc.addPage(page);
          try (PDPageContentStream stream = new PDPageContentStream(doc, page)) {
            stream.beginText();
            stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 16);
            stream.newLineAtOffset(40, 700);
            stream.showText("Reader restoration test page " + i);
            stream.endText();
          }
        }
        doc.save(path.toFile());
      }
    }
    return path;
  }

  private static void entry(ZipOutputStream zip, String name, String text) throws Exception {
    zip.putNextEntry(new ZipEntry(name));
    zip.write(text.getBytes(StandardCharsets.UTF_8));
    zip.closeEntry();
  }

  private static void waitReady(EbookReader reader) throws Exception {
    for (int i = 0; i < 100; i++) {
      if (edt(() -> (boolean) field(reader, "ready"))) return;
      pause(50);
    }
    throw new AssertionError("Reader did not finish opening");
  }

  private static void close(EbookReader reader) throws Exception {
    edt(() -> {
      call(reader, "closeReader");
      return null;
    });
    for (int i = 0; i < 150; i++) {
      if (!edt(reader::isDisplayable)) return;
      pause(50);
    }
    throw new AssertionError("Reader did not save and close");
  }

  private static int offset(EbookReader reader) throws Exception {
    return edt(() -> (int) call(reader, "offset"));
  }

  private static boolean sameRenderedLine(EbookReader reader, int actual, int expected)
      throws Exception {
    return edt(() -> {
      JTextArea text = (JTextArea) field(reader, "text");
      // The viewport restores the start of the saved visual line. Its character
      // count depends on the runner's fonts, display size and scaling.
      return javax.swing.text.Utilities.getRowStart(text, actual)
          == javax.swing.text.Utilities.getRowStart(text, expected);
    });
  }

  private static double contrast(Color fg, Color bg) {
    double a = luminance(fg), b = luminance(bg);
    return (Math.max(a, b) + .05) / (Math.min(a, b) + .05);
  }

  private static double luminance(Color c) {
    double[] v = {c.getRed() / 255.0, c.getGreen() / 255.0, c.getBlue() / 255.0};
    for (int i = 0; i < v.length; i++)
      v[i] = v[i] <= .04045 ? v[i] / 12.92 : Math.pow((v[i] + .055) / 1.055, 2.4);
    return .2126 * v[0] + .7152 * v[1] + .0722 * v[2];
  }

  private static JComboBox<?> readerTheme(EbookReader reader) {
    for (Window w : Window.getWindows())
      if (w == reader) return findTheme(w);
    throw new AssertionError("Reader window not found");
  }

  private static JComboBox<?> findTheme(Container parent) {
    for (Component c : parent.getComponents()) {
      if (c instanceof JComboBox<?> box && box.getItemCount() == 3 && "Paper".equals(box.getItemAt(0))) return box;
      if (c instanceof Container child) {
        JComboBox<?> found = findTheme(child);
        if (found != null) return found;
      }
    }
    return null;
  }

  private static void exercise(Path path, String ext, int savedOffset, int total) throws Exception {
    if (total == 0) {
      try (BookDocument d = BookDocument.load(path)) { total = d.total(); }
    }
    var asset = ReadingStore.upload("admin", path, "Reader restore " + ext, "Test fixture", "Authorized QA fixture");
    ReadingStore.save("user", asset, savedOffset, total, false, "restore-seed-" + ext, 0);
    var saved = ReadingStore.progress("user", asset);
    EbookReader first = edt(() -> new EbookReader(null, "user", asset, BookDocument.load(path), saved));
    waitReady(first);
    int restored = offset(first);
    check(ext.equals("pdf") ? restored == savedOffset : sameRenderedLine(first, restored, savedOffset),
        ext + " saved position not restored: " + restored);

    edt(() -> {
      first.setSize(760, 520);
      first.validate();
      @SuppressWarnings("unchecked") JComboBox<String> theme = (JComboBox<String>) readerTheme(first);
      theme.setSelectedItem("Night");
      JTextArea text = (JTextArea) field(first, "text");
      JLabel image = (JLabel) field(first, "image");
      Color foreground = ext.equals("pdf") ? image.getForeground() : text.getForeground();
      Color background = ext.equals("pdf") ? image.getBackground() : text.getBackground();
      check(contrast(foreground, background) >= 4.5, ext + " Night theme contrast too low");
      theme.setSelectedItem("Sepia");
      theme.setSelectedItem("Paper");
      if (!ext.equals("pdf")) callWith(first, "resize", new Class<?>[] {int.class}, 1);
      return null;
    });
    pause(150);
    close(first);
    int stored = ReadingStore.progress("user", asset).offset();
    check(Math.abs(stored - restored) <= (ext.equals("pdf") ? 0 : 100), ext + " position was not saved on close: " + stored);

    EbookReader reopened = edt(() -> new EbookReader(null, "user", asset, BookDocument.load(path), ReadingStore.progress("user", asset)));
    waitReady(reopened);
    int resumed = offset(reopened);
    check(ext.equals("pdf") ? resumed == stored : sameRenderedLine(reopened, resumed, stored),
        ext + " position did not resume after reopen: " + resumed);
    close(reopened);
  }

  public static void main(String[] args) throws Exception {
    String base = System.getenv("LIBRARY_TEST_DIR");
    if (base == null || base.isBlank()) throw new AssertionError("Test directory required");
    Path data = Path.of(base).resolve("reader-ui");
    System.setProperty("library.one.dataDir", data.toString());
    DatabaseManager.standalone();
    Setup.initialize();
    Path fixtures = data.resolve("fixtures");
    Files.createDirectories(fixtures);
    edt(() -> { Theme.install(); return null; });
    try {
      exercise(fixture(fixtures, "txt"), "txt", 18000, 0);
      exercise(fixture(fixtures, "html"), "html", 18000, 0);
      exercise(fixture(fixtures, "epub"), "epub", 18000, 0);
      exercise(fixture(fixtures, "pdf"), "pdf", 1, 3);
      System.out.println("PASS " + checks + " reader UI checks: TXT, HTML, EPUB and PDF resume, close/save, resize and Paper/Sepia/Night themes.");
    } finally {
      edt(() -> {
        for (Window w : Window.getWindows()) {
          if (w instanceof EbookReader reader) {
            try { ((ExecutorService) field(reader, "io")).shutdownNow(); } catch (Exception ignored) {}
            try { ((BookDocument) field(reader, "document")).close(); } catch (Exception ignored) {}
          }
          w.dispose();
        }
        return null;
      });
    }
  }
}
