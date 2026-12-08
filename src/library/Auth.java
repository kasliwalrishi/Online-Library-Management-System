package library;

import java.sql.*;

final class Auth {
  static int login(String name, String pass, boolean admin) throws SQLException {
    try (Connection c = DatabaseManager.getConnection();
        PreparedStatement p =
            c.prepareStatement(
                "SELECT id,password,is_admin,must_change_password FROM users WHERE username=? AND"
                    + " active=TRUE")) {
      p.setString(1, name);
      try (ResultSet r = p.executeQuery()) {
        if (!r.next()
            || r.getBoolean("is_admin") != admin
            || !Passwords.verify(pass, r.getString("password"))) return 0;
        String stored = r.getString("password");
        if (!Passwords.isHash(stored)) {
          try (PreparedStatement u =
              c.prepareStatement(
                  "UPDATE users SET password=? WHERE id=? AND BINARY password=BINARY ?")) {
            u.setString(1, Passwords.hash(pass));
            u.setInt(2, r.getInt("id"));
            u.setString(3, stored);
            if (u.executeUpdate() != 1) throw new SQLException("Account changed. Try again.");
          }
        }
        return r.getBoolean("must_change_password") ? 2 : 1;
      }
    }
  }

  static void register(String name, String email, String password) throws SQLException {
    if (name.isBlank()
        || name.length() > 100
        || !email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
        || password.length() < 8)
      throw new IllegalArgumentException(
          "Enter a username, valid email and password of at least 8 characters.");
    try (Connection c = DatabaseManager.getConnection()) {
      Store.update(
          c,
          "INSERT INTO users(username,email,password,is_admin) VALUES (?,?,?,FALSE)",
          name,
          email,
          Passwords.hash(password));
    }
  }

  static void changePassword(String name, String old, String next) throws SQLException {
    if (next.length() < 8 || next.equals(old))
      throw new IllegalArgumentException(
          "Choose a different password of at least eight characters.");
    try (Connection c = DatabaseManager.getConnection()) {
      var u = Store.require(c, name, false);
      var row = Store.rows(c, "SELECT password FROM users WHERE id=?", u.id()).get(0);
      String hash = Store.str(row, "password");
      if (!Passwords.verify(old, hash)) throw new SQLException("Current password is incorrect.");
      if (Store.update(
              c,
              "UPDATE users SET password=?,must_change_password=FALSE WHERE id=? AND BINARY"
                  + " password=BINARY ?",
              Passwords.hash(next),
              u.id(),
              hash)
          != 1) throw new SQLException("Account changed. Try again.");
    }
  }
}
