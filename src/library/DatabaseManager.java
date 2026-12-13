package library;

import java.sql.*;

public class DatabaseManager {
  private static volatile String sessionUrl, sessionUser, sessionPassword;

  static void configure(String url, String user, String password) {
    sessionUrl = url;
    sessionUser = user;
    sessionPassword = password;
  }

  static void standalone() throws java.io.IOException {
    java.nio.file.Path directory=AppPaths.data().resolve("database");
    java.nio.file.Files.createDirectories(directory);
    String path=directory.resolve("library").toAbsolutePath().toString().replace('\\','/');
    configure("jdbc:h2:file:"+path+";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","sa","");
  }

  static boolean isStandalone() { return sessionUrl != null && sessionUrl.startsWith("jdbc:h2:"); }

  static boolean configured() {
    return sessionUrl != null || (System.getenv("PROJ2_DB_URL") != null && System.getenv("PROJ2_DB_USER") != null);
  }

  public static Connection getConnection() throws SQLException {
    String url = sessionUrl != null ? sessionUrl : System.getenv("PROJ2_DB_URL");
    String user = sessionUser != null ? sessionUser : System.getenv("PROJ2_DB_USER");
    String password = sessionPassword != null ? sessionPassword : System.getenv("PROJ2_DB_PASSWORD");
    if (url == null || url.isBlank() || user == null || user.isBlank())
      throw new SQLException("Configure a MySQL connection before starting the application.");
    return DriverManager.getConnection(url, user, password == null ? "" : password);
  }
}
