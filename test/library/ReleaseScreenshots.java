package library;

import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Captures release documentation images from a fresh, isolated standalone database. */
public final class ReleaseScreenshots {
  private static <T> T edt(Callable<T> task) throws Exception {
    FutureTask<T> future = new FutureTask<>(task);
    SwingUtilities.invokeAndWait(future);
    return future.get();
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

  private static void capture(Window window, Path destination) throws Exception {
    Thread.sleep(300);
    BufferedImage image = edt(() -> {
      if (!(window instanceof RootPaneContainer root)) throw new AssertionError("Expected a Swing root window");
      Container view = root.getContentPane();
      window.validate();
      view.validate();
      Dimension size = view.getSize();
      if (size.width < 1 || size.height < 1) throw new AssertionError("Empty screenshot bounds");
      BufferedImage captured = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_RGB);
      Graphics2D graphics = captured.createGraphics();
      view.paintAll(graphics);
      graphics.dispose();
      return captured;
    });
    ImageIO.write(image, "png", destination.toFile());
  }

  private static void clickCard(ModeSelection.SelectionCard card) throws Exception {
    edt(() -> {
      card.dispatchEvent(new MouseEvent(card, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 12, 12, 1, false));
      return null;
    });
  }

  private static void waitFor(Callable<Boolean> condition, String message) throws Exception {
    for (int i = 0; i < 240; i++) {
      if (edt(condition)) return;
      Thread.sleep(50);
    }
    throw new AssertionError(message);
  }

  public static void main(String[] args) throws Exception {
    Path data = Path.of(args[0]).toAbsolutePath().normalize();
    Path screenshots = Path.of(args[1]).toAbsolutePath().normalize();
    System.setProperty("library.one.dataDir", data.toString());
    System.setProperty("user.home", data.resolve("test-home").toString());
    Files.createDirectories(data.resolve("test-home"));
    Files.createDirectories(screenshots);
    DatabaseManager.standalone();
    Setup.initialize();
    try {
      edt(() -> { Theme.install(); return null; });
      ModeSelection light = edt(ModeSelection::new);
      SwingUtilities.invokeLater(() -> light.setVisible(true));
      visible(ModeSelection.class);
      capture(light, screenshots.resolve("first-run-setup.png"));
      edt(() -> { for (Window w : Window.getWindows()) if (w instanceof ModeSelection) w.dispose(); Theme.dark(); return null; });

      ModeSelection dark = edt(ModeSelection::new);
      SwingUtilities.invokeLater(() -> dark.setVisible(true));
      visible(ModeSelection.class);
      capture(dark, screenshots.resolve("first-run-setup-dark.png"));
      edt(() -> { for (Window w : Window.getWindows()) if (w instanceof ModeSelection) w.dispose(); Theme.install(); return null; });

      ModeSelection mode = edt(ModeSelection::new);
      SwingUtilities.invokeLater(() -> mode.setVisible(true));
      visible(ModeSelection.class);
      clickCard(mode.mysql);
      edt(() -> { mode.next.doClick(); return null; });
      waitFor(() -> mode.databaseForm.isVisible(), "MySQL configuration step did not open");
      capture(mode, screenshots.resolve("mysql-setup.png"));
      edt(() -> { mode.back.doClick(); return null; });
      clickCard(mode.standalone);
      edt(() -> { mode.next.doClick(); mode.next.doClick(); return null; });
      waitFor(() -> mode.finish.isVisible(), "Standalone setup did not reach Ready");
      capture(mode, screenshots.resolve("setup-ready.png"));
      edt(() -> { mode.finish.doClick(); return null; });

      Login login = visible(Login.class);
      waitFor(() -> enabled(login), "Login database setup did not finish");
      capture(login, screenshots.resolve("sign-in.png"));
      edt(() -> { login.setAlwaysOnTop(false); login.dispose(); new ModernDashboard("admin", true); return null; });
      ModernDashboard admin = visible(ModernDashboard.class);
      Thread.sleep(450);
      capture(admin, screenshots.resolve("admin-dashboard.png"));
      edt(() -> { admin.dispose(); new ModernDashboard("user", false); return null; });
      ModernDashboard member = visible(ModernDashboard.class);
      Thread.sleep(450);
      capture(member, screenshots.resolve("member-dashboard.png"));
      System.out.println("Saved seven sanitized onboarding, sign-in and dashboard screenshots.");
    } finally {
      edt(() -> { for (Window w : Window.getWindows()) w.dispose(); return null; });
    }
  }

  private static boolean enabled(Login login) throws Exception {
    var f = Login.class.getDeclaredField("submit");
    f.setAccessible(true);
    return ((JButton) f.get(login)).isEnabled();
  }
}
