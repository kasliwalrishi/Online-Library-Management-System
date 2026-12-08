package library;

import java.sql.*;
import java.util.*;

public final class SetupIntegrationTest {
  public static void main(String[] args) throws Exception {
    try (Connection c = DatabaseManager.getConnection()) {
      if (!"proj2_lms_v2_dev".equals(c.getCatalog()))
        throw new AssertionError("Development database required");
    }
    var before =
        Store.query(
            "SELECT id,username,password,is_admin,must_change_password FROM users ORDER BY id");
    int books = Store.num(Store.query("SELECT COUNT(*) AS total FROM books").get(0), "total");
    Setup.initialize();
    Setup.initialize();
    var after =
        Store.query(
            "SELECT id,username,password,is_admin,must_change_password FROM users ORDER BY id");
    if (!before.equals(after))
      throw new AssertionError("Repeated initialization modified accounts");
    if (Store.num(Store.query("SELECT COUNT(*) AS total FROM books").get(0), "total") != books)
      throw new AssertionError("Repeated initialization modified books");
    System.out.println("Idempotent setup preserves existing accounts, credentials and books.");
  }
}
