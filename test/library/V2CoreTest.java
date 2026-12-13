package library;

import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.zip.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.font.*;

public final class V2CoreTest {
  private static String suffix = Long.toString(System.currentTimeMillis());
  private static int checks;

  static void check(boolean condition, String message) {
    if (!condition) throw new AssertionError(message);
    checks++;
  }

  interface Action {
    void run() throws Exception;
  }

  static void rejects(Action action, String message) throws Exception {
    try {
      action.run();
    } catch (SQLException | IllegalArgumentException e) {
      checks++;
      return;
    }
    throw new AssertionError(message);
  }

  public static void main(String[] args) throws Exception {
    try (Connection c = DatabaseManager.getConnection()) {
      check("proj2_lms_v2_dev".equals(c.getCatalog()) || c.getMetaData().getURL().startsWith("jdbc:h2:mem:library_compatibility"), "Development database required");
    }
    Setup.initialize();
    Setup.initialize();
    String first = "qa_a_" + suffix, second = "qa_b_" + suffix, third = "qa_c_" + suffix;
    int book, secondBook;
    Path folder = Paths.get("build", "verification");
    Files.createDirectories(folder);
    try (Connection c = DatabaseManager.getConnection()) {
      for (String name : new String[] {first, second, third})
        Store.update(
            c,
            "INSERT INTO users(username,email,password) VALUES (?,?,?)",
            name,
            name + "@example.invalid",
            Passwords.hash("test-password"));
      Store.update(
          c,
          "INSERT INTO books(title,author,genre,num_of_books,availability) VALUES (?, 'QA"
              + " Author','QA',1,TRUE)",
          "QA title " + suffix);
      book =
          Store.num(
              Store.rows(c, "SELECT id FROM books WHERE title=?", "QA title " + suffix).get(0),
              "id");
      Store.update(
          c,
          "INSERT INTO books(title,author,genre,num_of_books,availability) VALUES (?, 'QA"
              + " Author','QA',1,TRUE)",
          "QA other " + suffix);
      secondBook =
          Store.num(
              Store.rows(c, "SELECT id FROM books WHERE title=?", "QA other " + suffix).get(0),
              "id");
    }
    Circulation.borrow(first, book, LocalDate.now().plusDays(5));
    rejects(
        () -> Circulation.borrow(first, book, LocalDate.now().plusDays(5)),
        "Duplicate active loan accepted");
    rejects(
        () -> Circulation.borrow(second, secondBook, LocalDate.now().minusDays(1)),
        "Past date accepted");
    Circulation.reserve(second, book);
    rejects(() -> Circulation.reserve(second, book), "Duplicate reservation accepted");
    int loan =
        Store.num(
            Store.query(
                    "SELECT br.id FROM borrowings br JOIN users u ON u.id=br.user_id WHERE"
                        + " u.username=?",
                    first)
                .get(0),
            "id");
    rejects(() -> Circulation.renew(first, loan), "Reserved loan renewed");
    rejects(() -> Circulation.returnLoan(second, loan), "Member returned another member's loan");
    Circulation.returnLoan(first, loan);
    rejects(() -> Circulation.returnLoan(first, loan), "Double return accepted");
    rejects(
        () -> Circulation.borrow(third, book, LocalDate.now().plusDays(5)),
        "Reservation queue bypassed");
    Circulation.borrow(second, book, LocalDate.now().plusDays(5));
    int nextLoan =
        Store.num(
            Store.query(
                    "SELECT br.id FROM borrowings br JOIN users u ON u.id=br.user_id WHERE"
                        + " u.username=?",
                    second)
                .get(0),
            "id");
    Circulation.renew(second, nextLoan);
    check(
        Store.num(
                Store.query("SELECT renewals FROM borrowings WHERE id=?", nextLoan).get(0),
                "renewals")
            == 1,
        "Renewal not saved");
    try (Connection c = DatabaseManager.getConnection()) {
      Store.update(
          c,
          "UPDATE borrowings SET return_date=? WHERE id=?",
          java.sql.Date.valueOf(LocalDate.now().minusDays(3)), nextLoan);
    }
    rejects(() -> Circulation.renew(second, nextLoan), "Overdue loan renewed");
    Circulation.returnLoan(second, nextLoan);
    try (Connection c=DatabaseManager.getConnection()) {
      var returned=Store.rows(c,"SELECT returned_at,fee_rate*" + Store.overdueDays(c,"returned_at","return_date") + " AS fine FROM borrowings WHERE id=?",nextLoan).get(0);
      check(returned.get("returned_at")!=null && ((java.math.BigDecimal)returned.get("fine")).signum()>0,"Return or fine missing");
    }
    Path txt = folder.resolve("reader.txt"),
        html = folder.resolve("reader.html"),
        pdf = folder.resolve("reader.pdf"),
        epub = folder.resolve("reader.epub");
    Files.writeString(txt, "Chapter I\nA library test.\n".repeat(100));
    Files.writeString(
        html,
        "<html><body><h1>Chapter One</h1><p>Hello"
            + " library.</p><script>secret_script</script></body></html>");
    try (PDDocument d = new PDDocument()) {
      for (int i = 0; i < 2; i++) {
        PDPage p = new PDPage();
        d.addPage(p);
        try (PDPageContentStream s = new PDPageContentStream(d, p)) {
          s.beginText();
          s.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 14);
          s.newLineAtOffset(40, 700);
          s.showText("Library page " + (i + 1));
          s.endText();
        }
      }
      d.save(pdf.toFile());
    }
    try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(epub))) {
      entry(
          z,
          "META-INF/container.xml",
          "<container xmlns='urn:oasis:names:tc:opendocument:xmlns:container'><rootfiles><rootfile"
              + " full-path='OEBPS/content.opf'/></rootfiles></container>");
      entry(
          z,
          "OEBPS/content.opf",
          "<package xmlns='http://www.idpf.org/2007/opf'><manifest><item id='one'"
              + " href='one.xhtml'/><item id='two' href='two.xhtml'/></manifest><spine><itemref"
              + " idref='one'/><itemref idref='two'/></spine></package>");
      entry(z, "OEBPS/one.xhtml", "<html><body><h1>One</h1><p>First chapter</p></body></html>");
      entry(z, "OEBPS/two.xhtml", "<html><body><h1>Two</h1><p>Second chapter</p></body></html>");
    }
    for (Path path : List.of(txt, html, epub, pdf)) {
      try (BookDocument d = BookDocument.load(path)) {
        check(d.total() > 0, "Empty document " + path);
        if (path.equals(pdf)) {
          check(d.page(0, 1).getWidth() > 100, "PDF rendering failed");
          check(d.findPdf("page 2", 0) == 1, "PDF search failed");
        }
        if (path.equals(epub))
          check(d.chapters.size() == 2 && d.text.contains("Second chapter"), "EPUB spine failed");
        if (path.equals(html)) check(!d.text.contains("secret_script"), "HTML script included");
      }
    }
    var asset =
        ReadingStore.upload(
            "admin", epub, "QA EPUB " + suffix, "Test author", "Original test content");
    rejects(
        () -> ReadingStore.upload(first, txt, "Not allowed", "QA", "Test"),
        "Member uploaded content");
    int inventory =
        Store.num(Store.query("SELECT SUM(num_of_books) AS total FROM books").get(0), "total");
    ReadingStore.save(first, asset, 10, 100, false, "qa-session-" + suffix, 25);
    ReadingStore.bookmark(first, asset, 10, false);
    ReadingStore.favourite(first, asset.id());
    check(ReadingStore.progress(first, asset).offset() == 10, "Progress lost");
    check(
        ReadingStore.marks(first, asset).contains(10)
            && ReadingStore.marks(second, asset).isEmpty(),
        "Bookmarks not isolated");
    check(
        ReadingStore.shelf(first, "Favourites").stream()
            .anyMatch(r -> Store.num(r, "id") == asset.id()),
        "Favourite missing");
    check(ReadingStore.shelf(second, "Favourites").isEmpty(), "Favourites leaked");
    check(
        Store.num(Store.query("SELECT SUM(num_of_books) AS total FROM books").get(0), "total")
            == inventory,
        "Digital reading changed inventory");
    Reports.write(
        Store.query("SELECT id,title FROM books LIMIT 3"), folder.resolve("report.pdf"), true);
    try (var d = org.apache.pdfbox.Loader.loadPDF(folder.resolve("report.pdf").toFile())) {
      check(d.getNumberOfPages() > 0, "Report invalid");
    }
    check(Reports.csv("=2+2").startsWith("\"'"), "CSV formula not escaped");
    Backup.save("admin", folder.resolve("backup.json"));
    Backup.restore("admin", folder.resolve("backup.json"));
    check(ReadingStore.progress(first, asset).offset() == 10, "Restore changed existing progress");
    BackupArchive.save("admin", folder.resolve("portable.zip"));
    BackupArchive.restore("admin", folder.resolve("portable.zip"));
    check(Files.size(folder.resolve("portable.zip")) > 0, "Portable backup missing");
    check(
        PhysicalCatalog.validIsbn("9780132350884") && !PhysicalCatalog.validIsbn("9780132350885"),
        "ISBN validation failed");
    try (Connection c = DatabaseManager.getConnection()) {
      Store.update(c, "UPDATE books SET archived=TRUE WHERE id IN (?,?)", book, secondBook);
      for (String user : new String[] {first, second, third})
        Store.update(c, "UPDATE users SET active=FALSE WHERE username=?", user);
    }
    System.out.println(
        "PASS "
            + checks
            + " core checks: circulation, queue, renewal, authorization, fees, PDF/EPUB/HTML/TXT,"
            + " progress, bookmarks, favourites, reports and restore.");
  }

  private static void entry(ZipOutputStream z, String name, String text) throws Exception {
    z.putNextEntry(new ZipEntry(name));
    z.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    z.closeEntry();
  }
}
