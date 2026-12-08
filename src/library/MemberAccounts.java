package library;

import java.sql.*;

final class MemberAccounts {
  static void toggle(String actor, int target) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      c.setAutoCommit(false);
      try {
        try (PreparedStatement p =
            c.prepareStatement(
                "SELECT id FROM users WHERE username=? AND is_admin=TRUE AND active=TRUE FOR"
                    + " UPDATE")) {
          p.setString(1, actor);
          try (ResultSet r = p.executeQuery()) {
            if (!r.next()) throw new SQLException("An active administrator is required.");
          }
        }
        try (PreparedStatement p =
            c.prepareStatement(
                "UPDATE users SET active=NOT active WHERE id=? AND is_admin=FALSE")) {
          p.setInt(1, target);
          if (p.executeUpdate() != 1)
            throw new SQLException("Only member accounts can be changed here.");
        }
        Store.audit(c, actor, "Toggle member status", Integer.toString(target));
        c.commit();
      } catch (SQLException e) {
        c.rollback();
        throw e;
      }
    }
  }
}
