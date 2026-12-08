package library;

import com.google.gson.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;

final class Backup {
  private static final String[] TABLES = {
    "users",
    "books",
    "borrowings",
    "digital_assets",
    "digital_reading_progress",
    "digital_bookmarks",
    "digital_favourites",
    "reading_sessions",
    "reservations",
    "library_policy",
    "audit_log",
    "notification_dismissals"
  };

  static void save(String actor, Path path) throws Exception {
    JsonObject root = new JsonObject();
    root.addProperty("format", "library-one-v2");
    try (Connection c = DatabaseManager.getConnection()) {
      Store.require(c, actor, true);
      c.setReadOnly(true);
      c.setAutoCommit(false);
      for (String table : TABLES) {
        JsonArray rows = new JsonArray();
        try (PreparedStatement p = c.prepareStatement("SELECT * FROM " + table);
            ResultSet r = p.executeQuery()) {
          var md = r.getMetaData();
          while (r.next()) {
            JsonObject row = new JsonObject();
            for (int i = 1; i <= md.getColumnCount(); i++) {
              String v = r.getString(i);
              row.add(md.getColumnName(i), v == null ? JsonNull.INSTANCE : new JsonPrimitive(v));
            }
            rows.add(row);
          }
        }
        root.add(table, rows);
      }
      c.rollback();
    }
    Files.writeString(path, new GsonBuilder().setPrettyPrinting().create().toJson(root));
  }

  static void restore(String actor, Path path) throws Exception {
    if (Files.size(path) > 40_000_000) throw new IllegalArgumentException("Backup exceeds 40 MB.");
    JsonObject root = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    if (!root.has("format") || !"library-one-v2".equals(root.get("format").getAsString()))
      throw new IllegalArgumentException("Unsupported backup format.");
    try (Connection c = DatabaseManager.getConnection()) {
      Store.require(c, actor, true);
      c.setAutoCommit(false);
      try {
        for (String table : TABLES) {
          if (!root.has(table) || !root.get(table).isJsonArray())
            throw new IllegalArgumentException("Incomplete backup: " + table);
          Set<String> allowed = new HashSet<>();
          try (ResultSet meta = c.getMetaData().getColumns(c.getCatalog(), null, table, null)) {
            while (meta.next()) allowed.add(meta.getString("COLUMN_NAME"));
          }
          for (JsonElement element : root.getAsJsonArray(table)) {
            JsonObject row = element.getAsJsonObject();
            var cols = new ArrayList<>(row.keySet());
            if (cols.isEmpty() || !allowed.containsAll(cols))
              throw new IllegalArgumentException("Invalid backup columns");
            var keys = new ArrayList<String>();
            try (ResultSet pk = c.getMetaData().getPrimaryKeys(c.getCatalog(), null, table)) {
              while (pk.next()) keys.add(pk.getString("COLUMN_NAME"));
            }
            if (!row.keySet().containsAll(keys))
              throw new IllegalArgumentException("Missing primary key in " + table);
            var values = new ArrayList<Object>();
            for (String key : keys) values.add(row.get(key).getAsString());
            String where = String.join(" AND ", keys.stream().map(k -> k + "=?").toList());
            var existing =
                Store.rows(c, "SELECT * FROM " + table + " WHERE " + where, values.toArray());
            if (!existing.isEmpty()) {
              String[] identity =
                  switch (table) {
                    case "users" -> new String[] {"username"};
                    case "books" -> new String[] {"title", "author"};
                    case "digital_assets" -> new String[] {"source", "external_id"};
                    case "borrowings", "reservations" -> new String[] {"user_id", "book_id"};
                    case "reading_sessions" -> new String[] {"user_id", "asset_id"};
                    default -> new String[0];
                  };
              for (String key : identity)
                if (!row.has(key)
                    || !Objects.equals(
                        Store.str(existing.get(0), key),
                        row.get(key).isJsonNull() ? "" : row.get(key).getAsString()))
                  throw new IllegalArgumentException(
                      "Restore stopped: conflicting identity in "
                          + table
                          + ". No records were restored.");
              continue;
            }
            String sql =
                "INSERT INTO "
                    + table
                    + " ("
                    + String.join(",", cols)
                    + ") VALUES ("
                    + String.join(",", Collections.nCopies(cols.size(), "?"))
                    + ")";
            try (PreparedStatement p = c.prepareStatement(sql)) {
              for (int i = 0; i < cols.size(); i++) {
                var value = row.get(cols.get(i));
                p.setString(i + 1, value.isJsonNull() ? null : value.getAsString());
              }
              p.executeUpdate();
            }
          }
        }
        Store.audit(c, actor, "Restore missing records", path.getFileName().toString());
        c.commit();
      } catch (Exception e) {
        c.rollback();
        throw e;
      }
    }
  }
}
