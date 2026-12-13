package library;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.nio.file.*;
import java.util.concurrent.*;
import javax.swing.*;

public final class OnboardingWizardUiTest {
  private static int checks;

  private static <T> T edt(Callable<T> task) throws Exception {
    FutureTask<T> future = new FutureTask<>(task);
    SwingUtilities.invokeAndWait(future);
    return future.get();
  }

  private static void check(boolean value, String message) {
    if (!value) throw new AssertionError(message);
    checks++;
  }

  private static double luminance(Color c) {
    double[] v = {c.getRed() / 255.0, c.getGreen() / 255.0, c.getBlue() / 255.0};
    for (int i = 0; i < v.length; i++) v[i] = v[i] <= .04045 ? v[i] / 12.92 : Math.pow((v[i] + .055) / 1.055, 2.4);
    return .2126 * v[0] + .7152 * v[1] + .0722 * v[2];
  }

  private static double contrast(Color a, Color b) {
    double x = luminance(a), y = luminance(b);
    return (Math.max(x, y) + .05) / (Math.min(x, y) + .05);
  }

  private static Object field(Object object, String name) throws Exception {
    var f = object.getClass().getDeclaredField(name);
    f.setAccessible(true);
    return f.get(object);
  }

  private static <T extends Window> T visible(Class<T> type) throws Exception {
    for (int i = 0; i < 200; i++) {
      T found = edt(() -> {
        for (Window w : Window.getWindows()) if (type.isInstance(w) && w.isShowing()) return type.cast(w);
        return null;
      });
      if (found != null) return found;
      Thread.sleep(50);
    }
    throw new AssertionError("Window did not open: " + type.getSimpleName());
  }

  private static void waitFor(Callable<Boolean> predicate, String message) throws Exception {
    for (int i = 0; i < 240; i++) {
      if (edt(predicate)) return;
      Thread.sleep(50);
    }
    throw new AssertionError(message);
  }

  private static JLabel findLabel(Container parent, String text) {
    for (Component component : parent.getComponents()) {
      if (component instanceof JLabel label && text.equals(label.getText())) return label;
      if (component instanceof Container child) {
        JLabel found = findLabel(child, text);
        if (found != null) return found;
      }
    }
    return null;
  }

  private static void clickText(JComponent component, String text) {
    JLabel label = findLabel(component, text);
    if (label == null) throw new AssertionError("Card label missing: " + text);
    label.dispatchEvent(new MouseEvent(label, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 3, 3, 1, false));
  }

  private static void verifyTheme(boolean dark, Path data) throws Exception {
    edt(() -> { if (dark) Theme.dark(); else Theme.install(); return null; });
    System.setProperty("library.one.dataDir", data.toString());
    ModeSelection wizard = edt(ModeSelection::new);
    SwingUtilities.invokeLater(() -> wizard.setVisible(true));
    visible(ModeSelection.class);
    check(Theme.isDark() == dark, "Wizard changed the selected theme");
    check(contrast(Ui.mutedColor(), UIManager.getColor("Panel.background")) >= 4.5, "Wizard helper text contrast is too low");
    check(contrast(UIManager.getColor("Label.foreground"), UIManager.getColor("Panel.background")) >= 4.5, "Wizard heading contrast is too low");
    check(wizard.standalone.isSelected(), "Standalone should be selected by default");
    check(wizard.standalone.getAccessibleContext().getAccessibleName().contains("Recommended"), "Recommended Standalone label missing");
    check(wizard.mysql.getAccessibleContext().getAccessibleDescription().contains("Multiple workstations"), "MySQL card benefits missing");
    check(wizard.getMinimumSize().width <= 680 && wizard.getMinimumSize().height <= 560, "Responsive minimum size exceeds target window");
    check(((JPanel) field(wizard, "pages")).getComponentCount() == 4, "Choose, configure, progress and ready screens missing");

    edt(() -> { clickText(wizard.mysql, "MySQL Server"); return null; });
    check(wizard.mysql.isSelected() && !wizard.standalone.isSelected(), "Clicking the MySQL card did not select it");
    edt(() -> { wizard.next.doClick(); return null; });
    check(!wizard.databaseForm.host.isVisible() || wizard.databaseForm.isVisible(), "MySQL configuration form missing");
    check(wizard.databaseForm.connect.isVisible(), "MySQL Test Connection action is not available in the fixed footer");
    check("idle".equals(wizard.databaseForm.status.getClientProperty("connectionState"))
        || wizard.databaseForm.status.getText().equals("Not tested yet"), "MySQL connection status is missing");
    Dimension originalSize = wizard.getSize();
    edt(() -> { wizard.setSize(700, 580); wizard.validate(); return null; });
    check(wizard.getWidth() == 700 && wizard.getHeight() == 580, "Wizard could not resize to its supported minimum window size");
    check(wizard.databaseForm.connect.isShowing() && wizard.next.isShowing(), "Footer actions disappeared when the wizard was resized");
    edt(() -> { wizard.setSize(originalSize); wizard.validate(); return null; });
    int echo = wizard.databaseForm.password.getEchoChar();
    edt(() -> { wizard.databaseForm.showPassword.doClick(); return null; });
    check(wizard.databaseForm.password.getEchoChar() == 0, "Password visibility control did not reveal text");
    edt(() -> { wizard.databaseForm.showPassword.doClick(); return null; });
    check(wizard.databaseForm.password.getEchoChar() == echo, "Password visibility control did not hide text");
    edt(() -> { wizard.databaseForm.database.setText("proj2_lms"); return null; });
    edt(() -> { wizard.databaseForm.connect.doClick(); return null; });
    check("error".equals(wizard.databaseForm.status.getClientProperty("connectionState")), "Original database protection missing in setup form");
    edt(() -> {
      wizard.databaseForm.database.setText("library_one_qa");
      wizard.databaseForm.host.setText("127.0.0.1");
      wizard.databaseForm.port.setText("1");
      wizard.databaseForm.user.setText("qa_ui");
      wizard.databaseForm.password.setText("qa-only-value");
      return null;
    });
    edt(() -> { wizard.databaseForm.connect.doClick(); return null; });
    waitFor(() -> "error".equals(wizard.databaseForm.status.getClientProperty("connectionState")), "MySQL connection failure did not return to the UI");
    check(wizard.next.isEnabled(), "MySQL form became unusable after connection failure");

    edt(() -> { wizard.back.doClick(); return null; });
    edt(() -> { clickText(wizard.standalone, "Standalone mode"); return null; });
    check(wizard.standalone.isSelected() && !wizard.mysql.isSelected(), "Clicking the Standalone card did not select it");
    edt(() -> { wizard.next.doClick(); return null; });
    check(wizard.progressText.getParent() != null, "Initialization progress content missing");
    edt(() -> { wizard.next.doClick(); return null; });
    waitFor(() -> wizard.finish.isVisible(), "Standalone initialization did not reach Ready");
    check(ModeSelection.savedStandalone(), "Standalone selection was not saved");
    check(Files.isRegularFile(data.resolve("database/library.mv.db")), "Standalone H2 database was not initialized");
    check(Theme.isDark() == dark, "Standalone setup lost the active theme");
    edt(() -> { wizard.finish.doClick(); return null; });
    Login login = visible(Login.class);
    waitFor(() -> ((JButton) field(login, "submit")).isEnabled(), "Login did not finish database setup");
    edt(() -> { ((JButton) field(login, "fillFirstRun")).doClick(); return null; });
    check("admin".equals(((JTextField) field(login, "user")).getText()), "First-run Admin username not filled");
    check("admin123".equals(new String(((JPasswordField) field(login, "password")).getPassword())), "First-run Admin password not filled");
    check(((JComboBox<?>) field(login, "role")).getSelectedIndex() == 1, "First-run Admin role not selected");
    check(Auth.login("admin", "admin123", true) == 2, "First-run Admin does not require a new password");
    edt(() -> { for (Window w : Window.getWindows()) w.dispose(); return null; });
  }

  public static void main(String[] args) throws Exception {
    String base = System.getenv("LIBRARY_TEST_DIR");
    Path root = base == null ? Files.createTempDirectory("library-onboarding-ui-") : Path.of(base, "onboarding-ui");
    Files.createDirectories(root);
    try {
      Path data = root.resolve("library-data");
      verifyTheme(false, data);
      verifyTheme(true, data);
      System.out.println("PASS " + checks + " onboarding checks: light/dark themes, clickable modes, MySQL form/status/security, async H2 setup, Ready screen and first-run credentials.");
    } finally {
      edt(() -> { for (Window w : Window.getWindows()) w.dispose(); return null; });
      DatabaseManager.configure(null, null, null);
    }
  }
}
