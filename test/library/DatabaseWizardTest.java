package library;

import java.awt.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.*;

/** Optional live-MySQL wizard test restricted to the development database. */
public final class DatabaseWizardTest {
  static <T> T edt(Callable<T> action) throws Exception {
    FutureTask<T> f = new FutureTask<>(action);
    SwingUtilities.invokeAndWait(f);
    return f.get();
  }

  static Object field(Object obj, String name) throws Exception {
    Field f = obj.getClass().getDeclaredField(name);
    f.setAccessible(true);
    return f.get(obj);
  }

  public static void main(String[] args) throws Exception {
    String user = System.getenv("PROJ2_DB_USER"), pass = System.getenv("PROJ2_DB_PASSWORD");
    if (user == null || user.isBlank() || pass == null || pass.isBlank())
      throw new AssertionError("Set PROJ2_DB_USER and PROJ2_DB_PASSWORD for the development-only MySQL test");
    Path home = Files.createTempDirectory("library-wizard-test-");
    Path data = home.resolve(".library-one");
    System.setProperty("user.home", home.toString());
    System.setProperty("library.one.dataDir", data.toString());
    try (Connection c = DriverManager.getConnection(
        "jdbc:mysql://localhost:3306/proj2_lms_v2_dev?connectTimeout=5000", user, pass)) {
      if (!"proj2_lms_v2_dev".equals(c.getCatalog())) throw new AssertionError("Development database only");
    }

    DatabaseWizard wizard = edt(() -> {
      Theme.install();
      DatabaseWizard w = new DatabaseWizard();
      w.host.setText("localhost");
      w.port.setText("3306");
      w.database.setText("proj2_lms_v2_dev");
      w.user.setText(user);
      w.password.setText(pass);
      w.remember.setSelected(true);
      return w;
    });
    CountDownLatch finished = new CountDownLatch(1);
    AtomicReference<Throwable> failure = new AtomicReference<>();
    edt(() -> {
      wizard.initializeAsync(text -> {}, failure::set, finished::countDown);
      return null;
    });
    if (!finished.await(45, TimeUnit.SECONDS)) throw new AssertionError("Wizard initialization timed out");
    if (failure.get() != null) throw new AssertionError("Wizard initialization failed", failure.get());

    Path config = data.resolve("connection.properties");
    if (!Files.isRegularFile(config)) throw new AssertionError("Wizard did not save connection config");
    Properties props = new Properties();
    try (var in = Files.newInputStream(config)) { props.load(in); }
    if (!"proj2_lms_v2_dev".equals(props.getProperty("database"))) throw new AssertionError("Wrong database saved");
    if (Files.readAllLines(config).stream().anyMatch(line -> !line.startsWith("#") && line.endsWith("=" + pass)))
      throw new AssertionError("Configuration contains plaintext password");
    if (WindowsCredentials.available()
        && !pass.equals(WindowsCredentials.unprotect(props.getProperty("protectedPassword"))))
      throw new AssertionError("Protected credential not restored");
    try (Connection c = DatabaseManager.getConnection()) {
      if (!"proj2_lms_v2_dev".equals(c.getCatalog())) throw new AssertionError("Wrong application connection");
    }
    DatabaseManager.configure(null, null, null);
    for (Window w : Window.getWindows()) w.dispose();
    System.out.println("PASS development-only MySQL wizard initialization, schema migration and local credential storage");
  }
}
