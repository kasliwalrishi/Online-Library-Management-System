package library;

import java.awt.*;
import java.nio.file.*;
import java.util.concurrent.*;
import javax.swing.*;

public final class StandaloneUiTest {
  static <T> T edt(Callable<T> work) throws Exception {
    FutureTask<T> f = new FutureTask<>(work);
    SwingUtilities.invokeAndWait(f);
    return f.get();
  }

  static Object field(Object o, String name) throws Exception {
    var f = o.getClass().getDeclaredField(name);
    f.setAccessible(true);
    return f.get(o);
  }

  static <T extends Window> T window(Class<T> type) throws Exception {
    for (int i = 0; i < 200; i++) {
      T w = edt(() -> {
        for (Window x : Window.getWindows()) if (type.isInstance(x) && x.isShowing()) return type.cast(x);
        return null;
      });
      if (w != null) return w;
      Thread.sleep(100);
    }
    throw new AssertionError("Window missing: " + type.getSimpleName());
  }

  static String labels(Container c) {
    StringBuilder b = new StringBuilder();
    for (Component x : c.getComponents()) {
      if (x instanceof JLabel) b.append(((JLabel) x).getText()).append(" | ");
      if (x instanceof Container) b.append(labels((Container) x));
    }
    return b.toString();
  }

  public static void main(String[] args) throws Exception {
    Path dir = Files.createTempDirectory("library-standalone-ui-");
    System.setProperty("library.one.dataDir", dir.toString());
    try {
      ModeSelection wizard = edt(() -> { Theme.install(); return new ModeSelection(); });
      SwingUtilities.invokeLater(() -> wizard.setVisible(true));
      window(ModeSelection.class);
      edt(() -> { wizard.next.doClick(); return null; });
      edt(() -> { wizard.next.doClick(); return null; });
      for (int i = 0; i < 200 && !edt(() -> wizard.finish.isVisible()); i++) Thread.sleep(100);
      if (!wizard.finish.isVisible()) throw new AssertionError("Standalone setup did not reach Ready");
      edt(() -> { wizard.finish.doClick(); return null; });
      Login login = window(Login.class);
      for (int i = 0; i < 200 && !edt(() -> ((JButton) field(login, "submit")).isEnabled()); i++) Thread.sleep(100);
      if (!ModeSelection.savedStandalone() || Auth.login("admin", "admin123", true) != 2 || Auth.login("user", "user123", false) != 2)
        throw new AssertionError("Standalone seed or mandatory first-login password change failed");
      edt(() -> { login.dispose(); new ModernDashboard("admin", true); return null; });
      ModernDashboard dashboard = window(ModernDashboard.class);
      for (String page : new String[] {"Overview", "Physical Library", "Library Ebooks", "Continue Reading", "Favourites", "Reading History", "Recommendations", "Circulation", "Reservations", "Notifications", "Authors", "Genres", "Members", "Content Management", "Overdue Books", "Reports & Audit", "Settings", "Profile"}) {
        edt(() -> { dashboard.showPage(page); return null; });
        Thread.sleep(250);
        edt(() -> {
          for (Window w : Window.getWindows()) if (w instanceof JDialog && w.isShowing())
            throw new AssertionError("Unexpected dialog on " + page + ": " + ((JDialog) w).getTitle() + " " + labels((JDialog) w));
          return null;
        });
      }
      edt(() -> { dashboard.dispose(); new ModernDashboard("user", false); return null; });
      ModernDashboard member = window(ModernDashboard.class);
      for (String page : new String[] {"Overview", "Physical Library", "Library Ebooks", "Continue Reading", "Favourites", "Reading History", "Recommendations", "My Borrows", "Reservations", "Notifications", "Profile"}) {
        edt(() -> { member.showPage(page); return null; });
        Thread.sleep(250);
        edt(() -> {
          for (Window w : Window.getWindows()) if (w instanceof JDialog && w.isShowing())
            throw new AssertionError("Unexpected dialog on Member " + page + ": " + ((JDialog) w).getTitle() + " " + labels((JDialog) w));
          return null;
        });
      }
      System.out.println("PASS standalone first-run three-step setup, seeded roles and Admin/Member database navigation");
    } finally {
      edt(() -> { for (Window w : Window.getWindows()) w.dispose(); return null; });
    }
  }
}
