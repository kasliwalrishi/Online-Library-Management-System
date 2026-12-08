package library;

import java.nio.file.*;
import java.sql.*;
import java.util.*;

final class ReadingStore {
  record Asset(
      int id,
      String title,
      String author,
      String location,
      String format,
      String source,
      String externalId,
      String rights) {}

  record Progress(int offset, int total, boolean complete) {}

  static Asset map(Map<String, Object> r) {
    return new Asset(
        Store.num(r, "id"),
        Store.str(r, "title"),
        Store.str(r, "author"),
        Store.str(r, "text_url"),
        Store.str(r, "format"),
        Store.str(r, "source"),
        Store.str(r, "external_id"),
        Store.str(r, "license_info"));
  }

  static Asset register(String user, DigitalService.Book b) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      Store.require(c, user, false);
      Store.update(
          c,
          "INSERT IGNORE INTO digital_assets(source,external_id,title,author,text_url) VALUES"
              + " ('gutenberg',?,?,?,?)",
          b.id(),
          b.title(),
          b.author(),
          b.url());
      var r =
          Store.rows(
                  c,
                  "SELECT * FROM digital_assets WHERE source='gutenberg' AND external_id=?",
                  b.id())
              .get(0);
      if (!Store.bool(r, "active")) throw new SQLException("This title has been deactivated.");
      return map(r);
    }
  }

  static java.util.List<Map<String, Object>> shelf(String user, String mode) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      var u = Store.require(c, user, false);
      String filter =
          mode.equals("Favourites")
              ? " AND f.user_id IS NOT NULL"
              : mode.equals("Continue Reading")
                  ? " AND p.user_id IS NOT NULL AND p.completed=FALSE"
                  : mode.equals("History")
                      ? " AND p.user_id IS NOT NULL"
                      : mode.equals("Recommendations") ? " AND p.user_id IS NULL" : "";
      return Store.rows(
          c,
          "SELECT a.*,p.character_offset,p.total_units,p.completed,p.updated_at, f.user_id AS"
              + " favourite FROM digital_assets a LEFT JOIN digital_reading_progress p ON"
              + " p.asset_id=a.id AND p.user_id=? LEFT JOIN digital_favourites f ON f.asset_id=a.id"
              + " AND f.user_id=? WHERE a.active=TRUE"
              + filter
              + (mode.equals("Recommendations")
                  ? " ORDER BY (SELECT COUNT(*) FROM digital_reading_progress prior JOIN"
                        + " digital_assets pa ON pa.id=prior.asset_id WHERE prior.user_id=(SELECT"
                        + " id FROM users WHERE username=?) AND pa.author=a.author) DESC,(SELECT"
                        + " COUNT(*) FROM reading_sessions rs WHERE rs.asset_id=a.id) DESC,a.id"
                        + " DESC LIMIT 12"
                  : " ORDER BY p.updated_at DESC,a.id DESC"),
          mode.equals("Recommendations")
              ? new Object[] {u.id(), u.id(), user}
              : new Object[] {u.id(), u.id()});
    }
  }

  static void favourite(String user, int asset) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      var u = Store.require(c, user, false);
      if (Store.update(
              c, "DELETE FROM digital_favourites WHERE user_id=? AND asset_id=?", u.id(), asset)
          == 0)
        Store.update(
            c,
            "INSERT IGNORE INTO digital_favourites(user_id,asset_id) VALUES (?,?)",
            u.id(),
            asset);
    }
  }

  static Progress progress(String user, Asset a) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      var u = Store.require(c, user, false);
      var r =
          Store.rows(
              c,
              "SELECT * FROM digital_reading_progress WHERE user_id=? AND asset_id=?",
              u.id(),
              a.id);
      return r.isEmpty()
          ? new Progress(0, 0, false)
          : new Progress(
              Store.num(r.get(0), "character_offset"),
              Store.num(r.get(0), "total_units"),
              Store.bool(r.get(0), "completed"));
    }
  }

  static void save(
      String user, Asset a, int offset, int total, boolean done, String session, int seconds)
      throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      c.setAutoCommit(false);
      try {
        var u = Store.require(c, user, false);
        Store.update(
            c,
            "INSERT INTO"
                + " digital_reading_progress(user_id,asset_id,character_offset,total_units,completed)"
                + " VALUES (?,?,?,?,?) ON DUPLICATE KEY UPDATE"
                + " character_offset=VALUES(character_offset),total_units=VALUES(total_units),completed=VALUES(completed)",
            u.id(),
            a.id,
            Math.max(0, offset),
            total,
            done);
        Store.update(
            c,
            "INSERT INTO reading_sessions(id,user_id,asset_id,seconds_read) VALUES (?,?,?,?) ON"
                + " DUPLICATE KEY UPDATE seconds_read=GREATEST(seconds_read,VALUES(seconds_read))",
            session,
            u.id(),
            a.id,
            Math.max(0, seconds));
        c.commit();
      } catch (SQLException e) {
        c.rollback();
        throw e;
      }
    }
  }

  static java.util.List<Integer> marks(String user, Asset a) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      var u = Store.require(c, user, false);
      var out = new ArrayList<Integer>();
      for (var r :
          Store.rows(
              c,
              "SELECT character_offset FROM digital_bookmarks WHERE user_id=? AND asset_id=? ORDER"
                  + " BY character_offset",
              u.id(),
              a.id)) out.add(Store.num(r, "character_offset"));
      return out;
    }
  }

  static void bookmark(String user, Asset a, int pos, boolean delete) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      var u = Store.require(c, user, false);
      Store.update(
          c,
          delete
              ? "DELETE FROM digital_bookmarks WHERE user_id=? AND asset_id=? AND"
                    + " character_offset=?"
              : "INSERT IGNORE INTO digital_bookmarks(user_id,asset_id,character_offset) VALUES"
                    + " (?,?,?)",
          u.id(),
          a.id,
          pos);
    }
  }

  static Asset upload(String user, Path file, String title, String author, String rights)
      throws Exception {
    if (title.isBlank() || rights.isBlank())
      throw new IllegalArgumentException("A title and licensing statement are required.");
    String name = file.getFileName().toString(),
        ext = name.substring(name.lastIndexOf('.') + 1).toUpperCase(Locale.ROOT);
    if (!Set.of("PDF", "EPUB", "TXT", "HTML", "HTM").contains(ext) || Files.size(file) > 30_000_000)
      throw new IllegalArgumentException("Use a PDF, EPUB, TXT or HTML file under 30 MB.");
    try (Connection c = DatabaseManager.getConnection()) {
      Store.require(c, user, true);
      try (BookDocument validation = BookDocument.load(file)) {
        if (validation.total() == 0)
          throw new IllegalArgumentException("The file has no readable content.");
      }
      Path dir =
          Paths.get(System.getProperty("user.home"), ".library-one", "uploads", c.getCatalog());
      Files.createDirectories(dir);
      String id = UUID.randomUUID().toString();
      Path destination = dir.resolve(id + "." + ext.toLowerCase(Locale.ROOT));
      Files.copy(file, destination);
      try {
        Store.update(
            c,
            "INSERT INTO"
                + " digital_assets(source,external_id,title,author,text_url,format,license_info)"
                + " VALUES ('upload',?,?,?,?,?,?)",
            id,
            title,
            author,
            destination.toUri().toString(),
            ext,
            rights);
        Store.audit(c, user, "Upload digital asset", title);
        return map(
            Store.rows(
                    c, "SELECT * FROM digital_assets WHERE source='upload' AND external_id=?", id)
                .get(0));
      } catch (Exception e) {
        Files.deleteIfExists(destination);
        throw e;
      }
    }
  }

  static BookDocument document(String user, Asset a) throws Exception {
    try (Connection c = DatabaseManager.getConnection()) {
      Store.require(c, user, false);
      if (Store.rows(c, "SELECT id FROM digital_assets WHERE id=? AND active=TRUE", a.id).isEmpty())
        throw new SQLException("This title is not active.");
    }
    if (a.source.equals("upload")) {
      Path file = Paths.get(java.net.URI.create(a.location)).toRealPath();
      Path base;
      try (Connection c = DatabaseManager.getConnection()) {
        base =
            Paths.get(System.getProperty("user.home"), ".library-one", "uploads", c.getCatalog())
                .toRealPath();
      }
      if (!file.startsWith(base))
        throw new java.io.IOException(
            "Uploaded file must be inside this library storage directory.");
      return BookDocument.load(file);
    }
    return BookDocument.text(
        DigitalService.text(new DigitalService.Book(a.externalId, a.title, a.author, a.location)));
  }
}
