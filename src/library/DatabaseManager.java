package library;
import java.sql.*;

public class DatabaseManager {
    public static Connection getConnection() throws SQLException {
        String url = System.getenv("PROJ2_DB_URL");
        String user = System.getenv("PROJ2_DB_USER");
        String password = System.getenv("PROJ2_DB_PASSWORD");
        if (url == null || url.isBlank() || user == null || user.isBlank()) {
            throw new SQLException("Set PROJ2_DB_URL and PROJ2_DB_USER before starting the application.");
        }
        return DriverManager.getConnection(url, user, password == null ? "" : password);
    }
}
