package library;

import java.sql.*;
import java.util.*;

final class V2Schema {
  static void migrate(Connection c) throws SQLException {
    column(c, "users", "full_name", "VARCHAR(255) NOT NULL DEFAULT ''");
    column(c, "users", "contact", "VARCHAR(80) NOT NULL DEFAULT ''");
    column(c, "users", "joined_at", "TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP");
    column(c, "books", "archived", "BOOLEAN NOT NULL DEFAULT FALSE");
    column(c, "books", "isbn", "VARCHAR(20)");
    column(c, "books", "description", "TEXT");
    column(c, "books", "cover_url", "VARCHAR(2048)");
    column(c, "borrowings", "returned_at", "DATE");
    column(c, "borrowings", "renewals", "INT NOT NULL DEFAULT 0");
    column(c, "borrowings", "fee_rate", "DECIMAL(10,2) NOT NULL DEFAULT 1.00");
    column(c, "digital_assets", "active", "BOOLEAN NOT NULL DEFAULT TRUE");
    column(
        c,
        "digital_assets",
        "license_info",
        "VARCHAR(2000) NOT NULL DEFAULT 'Check rights in your location'");
    column(c, "digital_assets", "format", "VARCHAR(20) NOT NULL DEFAULT 'TXT'");
    column(c, "digital_reading_progress", "total_units", "INT NOT NULL DEFAULT 0");
    column(c, "digital_reading_progress", "completed", "BOOLEAN NOT NULL DEFAULT FALSE");
    column(c, "users", "reading_goal", "INT NOT NULL DEFAULT 12");
    String[] ddl = {
      "CREATE TABLE IF NOT EXISTS notification_dismissals (user_id INT NOT NULL,event_key"
          + " VARCHAR(120) NOT NULL,PRIMARY KEY(user_id,event_key),FOREIGN KEY(user_id) REFERENCES"
          + " users(id))",
      "CREATE TABLE IF NOT EXISTS library_policy (id INT PRIMARY KEY, borrow_limit INT NOT NULL,"
          + " loan_days INT NOT NULL, renewal_limit INT NOT NULL, daily_fee DECIMAL(10,2) NOT"
          + " NULL)",
      "INSERT IGNORE INTO library_policy VALUES (1,3,14,2,1.00)",
      "CREATE TABLE IF NOT EXISTS reservations (id INT AUTO_INCREMENT PRIMARY KEY,user_id INT NOT"
          + " NULL,book_id INT NOT NULL,created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,status"
          + " ENUM('waiting','fulfilled','cancelled') NOT NULL DEFAULT 'waiting',FOREIGN"
          + " KEY(user_id) REFERENCES users(id),FOREIGN KEY(book_id) REFERENCES books(id),INDEX"
          + " reservation_queue(book_id,status,id))",
      "CREATE TABLE IF NOT EXISTS digital_favourites (user_id INT NOT NULL,asset_id INT NOT"
          + " NULL,PRIMARY KEY(user_id,asset_id),FOREIGN KEY(user_id) REFERENCES users(id),FOREIGN"
          + " KEY(asset_id) REFERENCES digital_assets(id))",
      "CREATE TABLE IF NOT EXISTS reading_sessions (id VARCHAR(36) PRIMARY KEY,user_id INT NOT"
          + " NULL,asset_id INT NOT NULL,started_at TIMESTAMP DEFAULT"
          + " CURRENT_TIMESTAMP,seconds_read INT NOT NULL DEFAULT 0,FOREIGN KEY(user_id) REFERENCES"
          + " users(id),FOREIGN KEY(asset_id) REFERENCES digital_assets(id))",
      "CREATE TABLE IF NOT EXISTS audit_log (id BIGINT AUTO_INCREMENT PRIMARY KEY,actor"
          + " VARCHAR(255) NOT NULL,action VARCHAR(255) NOT NULL,details TEXT,created_at TIMESTAMP"
          + " DEFAULT CURRENT_TIMESTAMP)"
    };
    for (String sql : ddl)
      try (PreparedStatement p = c.prepareStatement(sql)) {
        p.executeUpdate();
      }
  }

  private static void column(Connection c, String table, String name, String type)
      throws SQLException {
    try (ResultSet r = c.getMetaData().getColumns(c.getCatalog(), null, table, name)) {
      if (r.next()) return;
    }
    try (PreparedStatement p =
        c.prepareStatement("ALTER TABLE " + table + " ADD COLUMN " + name + " " + type)) {
      p.executeUpdate();
    }
  }
}
