package library;

import com.google.gson.*;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

public final class V2SafetyTest {
  private static int checks;

  private static void check(boolean ok, String message) {
    if (!ok) throw new AssertionError(message);
    checks++;
  }

  interface Task {
    void run() throws Exception;
  }

  private static void rejects(Task task) throws Exception {
    try {
      task.run();
    } catch (SQLException | IllegalArgumentException e) {
      checks++;
      return;
    }
    throw new AssertionError("Expected rejection");
  }

  public static void main(String[] args) throws Exception {
    try (Connection c = DatabaseManager.getConnection()) {
      if (!"proj2_lms_v2_dev".equals(c.getCatalog()) && !c.getMetaData().getURL().startsWith("jdbc:h2:mem:library_compatibility"))
        throw new AssertionError("Development DB only");
    }
    Setup.initialize();
    String prefix = "qa_safe_" + System.currentTimeMillis(), a = prefix + "a", b = prefix + "b";
    Auth.register(a, a + "@example.invalid", "Test-password-123");
    Auth.register(b, b + "@example.invalid", "Test-password-123");
    rejects(() -> Auth.register(a, a + "@example.invalid", "Test-password-123"));
    check(Auth.login(a, "Test-password-123", false) == 1, "Member login");
    check(Auth.login(a, "Test-password-123", true) == 0, "Role bypass");
    check(Auth.login(a, "wrong", false) == 0, "Password bypass");
    rejects(() -> Auth.changePassword(a, "wrong", "New-password-456"));
    Auth.changePassword(a, "Test-password-123", "New-password-456");
    check(
        Auth.login(a, "New-password-456", false) == 1
            && Auth.login(a, "Test-password-123", false) == 0,
        "Password replacement");
    int aId = Store.num(Store.query("SELECT id FROM users WHERE username=?", a).get(0), "id");
    MemberAccounts.toggle("admin", aId);
    check(Auth.login(a, "New-password-456", false) == 0, "Disabled login");
    rejects(() -> ReadingStore.shelf(a, "History"));
    MemberAccounts.toggle("admin", aId);
    rejects(() -> MemberAccounts.toggle(b, aId));
    var ids = new ArrayList<Integer>();
    int limit = Circulation.policy().limit();
    if (limit > 20) throw new AssertionError("Use a test policy below 20");
    try (Connection c = DatabaseManager.getConnection()) {
      for (int i = 0; i < limit + 2; i++) {
        String title = prefix + " book " + i;
        Store.update(
            c,
            "INSERT INTO books(title,author,genre,num_of_books,availability) VALUES"
                + " (?,'QA','QA',1,TRUE)",
            title);
        ids.add(Store.num(Store.rows(c, "SELECT id FROM books WHERE title=?", title).get(0), "id"));
      }
    }
    ExecutorService pool = Executors.newFixedThreadPool(5);
    try {
      CountDownLatch gate = new CountDownLatch(1);
      var tasks = new ArrayList<Future<Boolean>>();
      for (int id : ids)
        tasks.add(
            pool.submit(
                () -> {
                  gate.await();
                  try {
                    Circulation.borrow(a, id, LocalDate.now().plusDays(2));
                    return true;
                  } catch (SQLException e) {
                    return false;
                  }
                }));
      gate.countDown();
      int successes = 0;
      for (var f : tasks) if (f.get()) successes++;
      check(successes == limit, "Concurrent borrowing exceeded limit: " + successes);
      check(NotificationPanel.read(a).size() == limit, "Due reminders absent");
      NotificationPanel.dismiss(a, NotificationPanel.read(a));
      check(NotificationPanel.read(a).isEmpty(), "Clear notifications failed");
      for (var r :
          Store.query(
              "SELECT br.id FROM borrowings br JOIN users u ON u.id=br.user_id WHERE u.username=?"
                  + " AND br.status<>'returned'",
              a)) Circulation.returnLoan(a, Store.num(r, "id"));
      CountDownLatch race = new CountDownLatch(1);
      var x = pool.submit(() -> borrow(race, a, ids.get(0)));
      var y = pool.submit(() -> borrow(race, b, ids.get(0)));
      race.countDown();
      check((x.get() ? 1 : 0) + (y.get() ? 1 : 0) == 1, "Last copy allocated twice");
      check(
          Store.num(
                  Store.query("SELECT num_of_books FROM books WHERE id=?", ids.get(0)).get(0),
                  "num_of_books")
              == 0,
          "Negative inventory");
    } finally {
      pool.shutdownNow();
    }
    Path backup = Path.of("build/verification/safety-backup.json");
    Backup.save("admin", backup);
    JsonObject json = JsonParser.parseString(Files.readString(backup)).getAsJsonObject();
    JsonObject first = json.getAsJsonArray("users").get(0).getAsJsonObject();
    first.addProperty("username", "conflicting-identity");
    Path bad = backup.resolveSibling("conflict.json");
    Files.writeString(bad, json.toString());
    rejects(() -> Backup.restore("admin", bad));
    rejects(() -> Backup.save(a, bad));
    JsonObject valid = JsonParser.parseString(Files.readString(backup)).getAsJsonObject();
    JsonObject extra = valid.getAsJsonArray("books").get(0).getAsJsonObject().deepCopy();
    int newId =
        Store.num(Store.query("SELECT MAX(id)+100 AS next_id FROM books").get(0), "next_id");
    extra.addProperty("id", newId);
    extra.addProperty("title", prefix + " restored record");
    extra.addProperty("archived", 1);
    valid.getAsJsonArray("books").add(extra);
    Path missing = backup.resolveSibling("missing-record.json");
    Files.writeString(missing, valid.toString());
    Backup.restore("admin", missing);
    check(
        Store.query(
                    "SELECT id FROM books WHERE id=? AND title=?",
                    newId,
                    prefix + " restored record")
                .size()
            == 1,
        "Missing record not restored");

    var google =
        MetadataService.parse(
            "{\"items\":[{\"volumeInfo\":{\"title\":\"Closed\",\"previewLink\":\"https://books.google.com/test\"},\"accessInfo\":{\"viewability\":\"NO_PAGES\"}}]}",
            true);
    check(google.get(0).preview().isEmpty(), "Unauthorized preview");
    var shelf = ReadingStore.shelf(b, "Library Ebooks");
    check(!shelf.isEmpty(), "Uploaded catalog empty");
    ReadingStore.shelf(b, "Recommendations");
    for (String user : new String[] {a, b})
      for (var row :
          Store.query(
              "SELECT br.id FROM borrowings br JOIN users u ON u.id=br.user_id WHERE u.username=?"
                  + " AND br.status<>'returned'",
              user)) Circulation.returnLoan(user, Store.num(row, "id"));
    rejects(() -> Circulation.issue(b, a, ids.get(0), LocalDate.now().plusDays(2)));
    Circulation.issue("admin", b, ids.get(0), LocalDate.now().plusDays(2));
    int issued =
        Store.num(
            Store.query(
                    "SELECT br.id FROM borrowings br JOIN users u ON u.id=br.user_id WHERE"
                        + " u.username=? AND br.status<>'returned'",
                    b)
                .get(0),
            "id");
    check(issued > 0, "Admin issue failed");
    Circulation.returnLoan(b, issued);
    String isbnBase = "979" + String.format("%09d", System.nanoTime() % 1000000000L);
    int sum = 0;
    for (int i = 0; i < 12; i++) sum += (isbnBase.charAt(i) - '0') * (i % 2 == 0 ? 1 : 3);
    String isbn = isbnBase + ((10 - sum % 10) % 10);
    var entry =
        new MetadataService.Entry(prefix + " import", prefix, isbn, "Test metadata", "", "", "QA");
    MetadataService.importPhysical("admin", entry, 1);
    rejects(() -> MetadataService.importPhysical("admin", entry, 1));
    rejects(() -> MetadataService.importPhysical(b, entry, 1));
    rejects(() -> TaxonomyPanel.rename(b, true, prefix, prefix + " renamed"));
    TaxonomyPanel.rename("admin", true, prefix, prefix + " renamed");
    check(
        Store.query("SELECT id FROM books WHERE isbn=? AND author=?", isbn, prefix + " renamed")
                .size()
            == 1,
        "Author management failed");
    try (Connection c = DatabaseManager.getConnection()) {
      Store.update(c, "UPDATE books SET archived=TRUE WHERE isbn=?", isbn);
    }
    try (Connection c = DatabaseManager.getConnection()) {
      for (int id : ids) Store.update(c, "UPDATE books SET archived=TRUE WHERE id=?", id);
      for (String user : new String[] {a, b})
        Store.update(c, "UPDATE users SET active=FALSE WHERE username=?", user);
    }
    System.out.println(
        "PASS "
            + checks
            + " safety checks: role/authentication, activation, password changes, concurrent borrow"
            + " limit, last-copy race, reminders, backup conflicts and preview rights.");
  }

  private static boolean borrow(CountDownLatch gate, String user, int book) throws Exception {
    gate.await();
    try {
      Circulation.borrow(user, book, LocalDate.now().plusDays(2));
      return true;
    } catch (SQLException e) {
      return false;
    }
  }
}
