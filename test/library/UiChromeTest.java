package library;

import java.awt.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.*;

public final class UiChromeTest {
  private static int checks;
  private static <T> T edt(Callable<T> action) throws Exception {
    FutureTask<T> task = new FutureTask<>(action);
    SwingUtilities.invokeAndWait(task);
    return task.get();
  }

  private static void check(boolean value, String message) {
    if (!value) throw new AssertionError(message);
    checks++;
  }

  private static JDialog dialog(String title) throws Exception {
    for (int i = 0; i < 100; i++) {
      JDialog found = edt(() -> {
        for (Window w : Window.getWindows())
          if (w instanceof JDialog d && d.isShowing() && title.equals(d.getTitle())) return d;
        return null;
      });
      if (found != null) return found;
      Thread.sleep(40);
    }
    throw new AssertionError("Dialog did not open: " + title);
  }

  private static JButton button(Container root, String text) {
    for (Component c : root.getComponents()) {
      if (c instanceof JButton b && text.equals(b.getText())) return b;
      if (c instanceof Container child) {
        JButton found = button(child, text);
        if (found != null) return found;
      }
    }
    return null;
  }

  private static boolean text(Container root, String text) {
    for (Component c : root.getComponents()) {
      if (c instanceof JLabel label && text.equals(label.getText())) return true;
      if (c instanceof JTextArea area && text.equals(area.getText())) return true;
      if (c instanceof Container child && text(child, text)) return true;
    }
    return false;
  }

  private static JPasswordField password(Container root) {
    for (Component c : root.getComponents()) {
      if (c instanceof JPasswordField field) return field;
      if (c instanceof Container child) {
        JPasswordField found = password(child);
        if (found != null) return found;
      }
    }
    return null;
  }

  private static void close(JDialog dialog, String button) throws Exception {
    JButton b = button(dialog.getContentPane(), button);
    if (b == null) throw new AssertionError("Dialog action missing: " + button);
    edt(() -> { b.doClick(); return null; });
  }

  private static void runTheme(boolean dark) throws Exception {
    edt(() -> { if (dark) Theme.dark(); else Theme.install(); return null; });
    JWindow splash = edt(Ui::splash);
    edt(() -> { splash.setVisible(true); return null; });
    check(splash.isVisible() && splash.getContentPane().getComponentCount() >= 2, "Branded splash missing");
    edt(() -> { splash.dispose(); return null; });

    SwingUtilities.invokeLater(() -> Ui.about(null));
    JDialog about = dialog("About Library One");
    check(text(about.getContentPane(), "Version 2.0.1"), "About version missing");
    check(text(about.getContentPane(), "Physical and digital library management"), "About description missing");
    close(about, "Close");

    SwingUtilities.invokeLater(() -> Ui.message(null, "Library startup failed", "A test startup message.", JOptionPane.ERROR_MESSAGE));
    JDialog error = dialog("Library startup failed");
    check(text(error.getContentPane(), "A test startup message."), "Startup error text missing");
    close(error, "Got it");

    AtomicBoolean accepted = new AtomicBoolean();
    SwingUtilities.invokeLater(() -> accepted.set(Ui.confirm(null, "Leave setup?", "Unsaved connection details will be discarded.", "Stay", "Leave setup")));
    JDialog confirm = dialog("Leave setup?");
    check(text(confirm.getContentPane(), "Unsaved connection details will be discarded."), "Confirmation detail missing");
    close(confirm, "Leave setup");
    for (int i = 0; i < 100 && !accepted.get(); i++) Thread.sleep(20);
    check(accepted.get(), "Confirmation did not return the selected action");

    AtomicReference<String> selectedPassword = new AtomicReference<>();
    SwingUtilities.invokeLater(() -> selectedPassword.set(
        Ui.promptPassword(null, "Choose a new password", "Use 8 or more characters.", "Set password")));
    JDialog prompt = dialog("Choose a new password");
    JPasswordField field = password(prompt.getContentPane());
    check(field != null, "Styled password prompt field missing");
    edt(() -> { field.setText("test-password-123"); return null; });
    close(prompt, "Set password");
    for (int i = 0; i < 100 && selectedPassword.get() == null; i++) Thread.sleep(20);
    check("test-password-123".equals(selectedPassword.get()), "Styled password prompt did not return the entered password");
  }

  public static void main(String[] args) throws Exception {
    try {
      runTheme(false);
      runTheme(true);
      System.out.println("PASS " + checks + " dialog/chrome checks: branded splash, startup error, password prompt, confirmation and About in light/dark themes.");
    } finally {
      edt(() -> { for (Window w : Window.getWindows()) w.dispose(); return null; });
    }
  }
}
