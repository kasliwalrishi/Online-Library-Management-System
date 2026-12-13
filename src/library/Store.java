package library;

import java.sql.*;
import java.util.*;

final class Store {
  static java.nio.file.Path uploadRoot(Connection c) throws SQLException {
    return (c.getMetaData().getDatabaseProductName().equalsIgnoreCase("H2") ? AppPaths.data() : AppPaths.legacy()).resolve("uploads").resolve(c.getCatalog());
  }

  static String overdueDays(Connection c, String end, String due) throws SQLException {
    return c.getMetaData().getDatabaseProductName().equalsIgnoreCase("H2")
        ? "DATEDIFF('DAY'," + due + "," + end + ")" : "DATEDIFF(" + end + "," + due + ")";
  }

  static String passwordMatch(Connection c) throws SQLException {
    return c.getMetaData().getDatabaseProductName().equalsIgnoreCase("H2")
        ? "password=?" : "BINARY password=BINARY ?";
  }

  record User(int id, String name, boolean admin) {}

  static User require(Connection c, String username, boolean admin) throws SQLException {
    try (PreparedStatement p =
        c.prepareStatement(
            "SELECT id,username,is_admin FROM users WHERE username=? AND active=TRUE")) {
      p.setString(1, username);
      try (ResultSet r = p.executeQuery()) {
        if (!r.next() || (admin && !r.getBoolean(3)))
          throw new SQLException(
              "This action requires an active " + (admin ? "administrator" : "account") + ".");
        return new User(r.getInt(1), r.getString(2), r.getBoolean(3));
      }
    }
  }

  static java.util.List<Map<String, Object>> rows(Connection c, String sql, Object... args)
      throws SQLException {
    try (PreparedStatement p = c.prepareStatement(sql)) {
      bind(p, args);
      try (ResultSet r = p.executeQuery()) {
        var out = new ArrayList<Map<String, Object>>();
        var md = r.getMetaData();
        while (r.next()) {
          Map<String, Object> row = new LinkedHashMap<>();
          for (int i = 1; i <= md.getColumnCount(); i++)
            row.put(md.getColumnLabel(i).toLowerCase(Locale.ROOT), r.getObject(i));
          out.add(row);
        }
        return out;
      }
    }
  }

  static java.util.List<Map<String, Object>> query(String sql, Object... args) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      return rows(c, sql, args);
    }
  }

  static int update(Connection c, String sql, Object... args) throws SQLException {
    try (PreparedStatement p = c.prepareStatement(sql)) {
      bind(p, args);
      return p.executeUpdate();
    }
  }

  static void bind(PreparedStatement p, Object... args) throws SQLException {
    for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
  }

  static void audit(Connection c, String actor, String action, String details) throws SQLException {
    update(c, "INSERT INTO audit_log(actor,action,details) VALUES (?,?,?)", actor, action, details);
  }

  static String str(Map<String, Object> r, String k) {
    Object v = r.get(k);
    return v == null ? "" : v.toString();
  }

  static int num(Map<String, Object> r, String k) {
    Object v = r.get(k);
    return v instanceof Number ? ((Number) v).intValue() : 0;
  }

  static boolean bool(Map<String, Object> r, String k) {
    Object v = r.get(k);
    return Boolean.TRUE.equals(v) || (v instanceof Number && ((Number) v).intValue() != 0);
  }
}
