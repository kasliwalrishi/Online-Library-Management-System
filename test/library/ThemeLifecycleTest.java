package library;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.lang.reflect.Field;
import java.sql.Connection;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import javax.swing.*;

public final class ThemeLifecycleTest {
  private static int checks;

  private static <T> T edt(Callable<T> task) throws Exception {
    FutureTask<T> future = new FutureTask<>(task);
    SwingUtilities.invokeAndWait(future);
    return future.get();
  }

  private static void check(boolean ok, String message) {
    if (!ok) throw new AssertionError(message);
    checks++;
  }

  private static Object field(Object object, String name) throws Exception {
    Field field = object.getClass().getDeclaredField(name);
    field.setAccessible(true);
    return field.get(object);
  }

  private static <T extends Window> T window(Class<T> type) throws Exception {
    for (int attempt = 0; attempt < 200; attempt++) {
      T found =
          edt(
              () -> {
                for (Window w : Window.getWindows())
                  if (type.isInstance(w) && w.isShowing()) return type.cast(w);
                return null;
              });
      if (found != null) return found;
      Thread.sleep(100);
    }
    throw new AssertionError("Window did not open: " + type.getSimpleName());
  }

  private static double luminance(Color c) {
    double[] v = {c.getRed() / 255.0, c.getGreen() / 255.0, c.getBlue() / 255.0};
    for (int i = 0; i < v.length; i++)
      v[i] = v[i] <= .04045 ? v[i] / 12.92 : Math.pow((v[i] + .055) / 1.055, 2.4);
    return .2126 * v[0] + .7152 * v[1] + .0722 * v[2];
  }

  private static double contrast(Color a, Color b) {
    double x = luminance(a), y = luminance(b);
    return (Math.max(x, y) + .05) / (Math.min(x, y) + .05);
  }

  private static void palette(boolean dark) {
    check(Theme.isDark() == dark, "Wrong active theme");
    for (String type :
        new String[] {"Label", "TextField", "PasswordField", "ComboBox", "Table", "TableHeader"}) {
      String bg = type.equals("Label") ? "Panel.background" : type + ".background";
      check(
          contrast(UIManager.getColor(type + ".foreground"), UIManager.getColor(bg)) >= 4.5,
          "Low contrast: " + type);
    }
    check(
        contrast(UIManager.getColor("Button.foreground"), UIManager.getColor("Button.background"))
            >= 4.5,
        "Low contrast button");
    check(
        contrast(
                UIManager.getColor("OptionPane.messageForeground"),
                UIManager.getColor("OptionPane.background"))
            >= 4.5,
        "Low contrast dialog");
  }

  private static JLabel title(Container parent) {
    for (Component c : parent.getComponents()) {
      if (c instanceof JLabel label && label.getText().equals("Welcome back")) return label;
      if (c instanceof Container child) {
        JLabel result = title(child);
        if (result != null) return result;
      }
    }
    return null;
  }

  private static void loginAppearance(Login login) throws Exception {
    edt(
        () -> {
          palette(false);
          JLabel heading = title(login);
          check(
              heading != null && contrast(heading.getForeground(), Color.WHITE) >= 4.5,
              "Login heading unreadable");
          JTextField user = (JTextField) field(login, "user");
          JPasswordField pass = (JPasswordField) field(login, "password");
          JComboBox<?> role = (JComboBox<?>) field(login, "role");
          check(
              contrast(user.getForeground(), user.getBackground()) >= 4.5,
              "Login username unreadable");
          check(
              contrast(pass.getForeground(), pass.getBackground()) >= 4.5,
              "Login password unreadable");
          check(
              contrast(role.getForeground(), role.getBackground()) >= 4.5, "Login role unreadable");
          return null;
        });
  }

  private static void submit(Login login, String name, boolean admin) throws Exception {
    for (int i = 0; i < 200; i++) {
      if (edt(() -> ((JButton) field(login, "submit")).isEnabled())) break;
      Thread.sleep(100);
    }
    edt(
        () -> {
          ((JTextField) field(login, "user")).setText(name);
          ((JPasswordField) field(login, "password")).setText("ui-test-password");
          ((JComboBox<?>) field(login, "role")).setSelectedIndex(admin ? 1 : 0);
          ((JButton) field(login, "submit")).doClick();
          return null;
        });
  }

  public static void main(String[] args) throws Exception {
    String isolated = System.getenv("LIBRARY_TEST_DIR");
    if (isolated != null && !isolated.isBlank()) {
      System.setProperty(
          "library.one.dataDir", java.nio.file.Path.of(isolated, "theme-ui").toString());
      DatabaseManager.standalone();
    }
    try (Connection c = DatabaseManager.getConnection()) {
      if (!"proj2_lms_v2_dev".equals(c.getCatalog())
          && !c.getMetaData().getURL().startsWith("jdbc:h2:file:"))
        throw new AssertionError("Development MySQL or isolated H2 database required");
      Setup.initialize();
      for (boolean admin : new boolean[] {true, false}) {
        String name = admin ? "qa_theme_admin" : "qa_theme_member";
        Store.update(
            c,
            "INSERT IGNORE INTO users(username,email,password,is_admin,must_change_password) VALUES"
                + " (?,?,?,?,FALSE)",
            name,
            name + "@example.invalid",
            Passwords.hash("ui-test-password"),
            admin);
        if (Auth.login(name, "ui-test-password", admin) != 1)
          throw new AssertionError("QA account unavailable");
      }
    }
    try {
      edt(
          () -> {
            Login.open();
            return null;
          });
      for (int cycle = 0; cycle < 4; cycle++) {
        boolean admin = cycle % 2 == 0;
        Login login = window(Login.class);
        loginAppearance(login);
        submit(login, admin ? "qa_theme_admin" : "qa_theme_member", admin);
        ModernDashboard dashboard = window(ModernDashboard.class);
        edt(
            () -> {
              palette(false);
              dashboard.switchTheme();
              palette(true);
              check(
                  contrast(UIManager.getColor("Label.foreground"), Theme.workspace()) >= 4.5,
                  "Dark workspace contrast");
              dashboard.switchTheme();
              palette(false);
              dashboard.switchTheme();
              palette(true);
              dashboard.logout();
              check(!dashboard.isDisplayable(), "Dashboard not disposed");
              return null;
            });
        loginAppearance(window(Login.class));
      }
      edt(
          () -> {
            for (Window w : Window.getWindows()) w.dispose();
            return null;
          });
      edt(
          () -> {
            Login.open();
            return null;
          });
      loginAppearance(window(Login.class));
      System.out.println(
          "PASS "
              + checks
              + " theme checks: fresh launch, Admin/Member sign-in and logout, repeated switching,"
              + " component contrast and restart.");
    } finally {
      edt(
          () -> {
            for (Window w : Window.getWindows()) w.dispose();
            return null;
          });
    }
  }
}
