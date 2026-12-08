package library;

import java.sql.*;

/** Additive setup for the original schema. Existing rows are never overwritten. */
final class Setup {
  static void initialize() throws SQLException {
    try (Connection c = DatabaseManager.getConnection();
        Statement s = c.createStatement()) {
      s.executeUpdate(
          "CREATE TABLE IF NOT EXISTS users (id INT AUTO_INCREMENT PRIMARY KEY, username"
              + " VARCHAR(255) NOT NULL UNIQUE, email VARCHAR(255) NOT NULL UNIQUE, password"
              + " VARCHAR(255) NOT NULL, is_admin BOOLEAN NOT NULL DEFAULT FALSE)");
      s.executeUpdate(
          "CREATE TABLE IF NOT EXISTS books (id INT AUTO_INCREMENT PRIMARY KEY, title VARCHAR(255)"
              + " NOT NULL, author VARCHAR(255) NOT NULL, genre VARCHAR(255), publication_date"
              + " DATE, num_of_books INT NOT NULL, availability BOOLEAN NOT NULL DEFAULT TRUE)");
      s.executeUpdate(
          "CREATE TABLE IF NOT EXISTS borrowings (id INT AUTO_INCREMENT PRIMARY KEY, user_id INT"
              + " NOT NULL, book_id INT NOT NULL, borrow_date DATE NOT NULL, return_date DATE NOT"
              + " NULL, status ENUM('borrowed','returned','overdue') NOT NULL, FOREIGN KEY(user_id)"
              + " REFERENCES users(id), FOREIGN KEY(book_id) REFERENCES books(id))");
      if (!hasColumn(c, "users", "is_admin"))
        s.executeUpdate("ALTER TABLE users ADD COLUMN is_admin BOOLEAN NOT NULL DEFAULT FALSE");
      if (!hasColumn(c, "users", "active"))
        s.executeUpdate("ALTER TABLE users ADD COLUMN active BOOLEAN NOT NULL DEFAULT TRUE");
      if (!hasColumn(c, "users", "must_change_password"))
        s.executeUpdate(
            "ALTER TABLE users ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE");
      s.executeUpdate(
          "CREATE TABLE IF NOT EXISTS app_migrations (name VARCHAR(100) PRIMARY KEY, applied_at"
              + " TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP)");
      s.executeUpdate(
          "CREATE TABLE IF NOT EXISTS digital_assets (id INT AUTO_INCREMENT PRIMARY KEY, source"
              + " VARCHAR(32) NOT NULL, external_id VARCHAR(64) NOT NULL, title VARCHAR(512) NOT"
              + " NULL, author VARCHAR(512) NOT NULL, text_url VARCHAR(2048) NOT NULL, UNIQUE KEY"
              + " digital_source_id (source,external_id))");
      s.executeUpdate(
          "CREATE TABLE IF NOT EXISTS digital_reading_progress (user_id INT NOT NULL, asset_id INT"
              + " NOT NULL, character_offset INT NOT NULL DEFAULT 0, updated_at TIMESTAMP NOT NULL"
              + " DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP, PRIMARY"
              + " KEY(user_id,asset_id), FOREIGN KEY(user_id) REFERENCES users(id), FOREIGN"
              + " KEY(asset_id) REFERENCES digital_assets(id))");
      s.executeUpdate(
          "CREATE TABLE IF NOT EXISTS digital_bookmarks (user_id INT NOT NULL, asset_id INT NOT"
              + " NULL, character_offset INT NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT"
              + " CURRENT_TIMESTAMP, PRIMARY KEY(user_id,asset_id,character_offset), FOREIGN"
              + " KEY(user_id) REFERENCES users(id), FOREIGN KEY(asset_id) REFERENCES"
              + " digital_assets(id))");
      V2Schema.migrate(c);
      c.setAutoCommit(false);
      try {
        int inserted;
        try (PreparedStatement p =
            c.prepareStatement(
                "INSERT IGNORE INTO app_migrations(name) VALUES ('initial_seed_v1')")) {
          inserted = p.executeUpdate();
        }
        if (inserted == 1) {
          seedAccount(c, "admin", "admin123", true);
          seedAccount(c, "user", "user123", false);
          try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM books")) {
            rs.next();
            if (rs.getInt(1) == 0) seedBooks(c);
          }
        }
        c.commit();
      } catch (SQLException | RuntimeException ex) {
        c.rollback();
        throw ex;
      }
    }
  }

  private static boolean hasColumn(Connection c, String table, String column) throws SQLException {
    try (ResultSet rs = c.getMetaData().getColumns(c.getCatalog(), null, table, column)) {
      return rs.next();
    }
  }

  private static void seedAccount(Connection c, String username, String pass, boolean admin)
      throws SQLException {
    try (PreparedStatement p =
        c.prepareStatement(
            "INSERT IGNORE INTO users(username,email,password,is_admin,must_change_password) VALUES"
                + " (?,?,?,?,TRUE)")) {
      p.setString(1, username);
      p.setString(2, username + "@example.invalid");
      p.setString(3, Passwords.hash(pass));
      p.setBoolean(4, admin);
      p.executeUpdate();
    }
  }

  private static void seedBooks(Connection c) throws SQLException {
    String[][] books = {
      {"Clean Code", "Robert C. Martin", "Programming"},
      {"The Pragmatic Programmer", "Andrew Hunt and David Thomas", "Programming"},
      {"Introduction to Algorithms", "Thomas H. Cormen and others", "Programming"},
      {"Effective Java", "Joshua Bloch", "Programming"},
      {"A Brief History of Time", "Stephen Hawking", "Science"},
      {"Cosmos", "Carl Sagan", "Science"},
      {"The Selfish Gene", "Richard Dawkins", "Science"},
      {"Dune", "Frank Herbert", "Fiction"},
      {"Pride and Prejudice", "Jane Austen", "Fiction"},
      {"1984", "George Orwell", "Fiction"},
      {"The Hobbit", "J. R. R. Tolkien", "Fiction"},
      {"Sapiens", "Yuval Noah Harari", "History"},
      {"The Silk Roads", "Peter Frankopan", "History"},
      {"Atomic Habits", "James Clear", "Self-development"},
      {"Deep Work", "Cal Newport", "Self-development"}
    };
    try (PreparedStatement p =
        c.prepareStatement(
            "INSERT INTO books(title,author,genre,num_of_books,availability) VALUES"
                + " (?,?,?,3,TRUE)")) {
      for (String[] book : books) {
        for (int i = 0; i < 3; i++) p.setString(i + 1, book[i]);
        p.addBatch();
      }
      p.executeBatch();
    }
  }
}
