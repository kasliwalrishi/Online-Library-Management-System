package library;

import java.awt.*;
import java.util.concurrent.*;
import javax.swing.*;

final class CoverViews {
  private static final ExecutorService LOADERS =
      Executors.newFixedThreadPool(
          3,
          r -> {
            Thread t = new Thread(r, "library-covers");
            t.setDaemon(true);
            return t;
          });

  static JLabel cover(String title, String external, String source, int width, int height) {
    JLabel l =
        new JLabel("<html><center>" + Ui.escape(title) + "</center></html>", SwingConstants.CENTER);
    l.setOpaque(true);
    l.setBackground(new Color(226, 218, 238));
    l.setForeground(Ui.INK);
    l.setFont(new Font("Serif", Font.BOLD, 18));
    l.setPreferredSize(new Dimension(width, height));
    l.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
    if (source.equals("gutenberg") || source.equals("metadata"))
      LOADERS.execute(
          () -> {
            try {
              var b = new DigitalService.Book(external, title, "", "");
              var img =
                  source.equals("metadata")
                      ? DigitalService.metadataCover(external)
                      : DigitalService.cover(b);
              double ratio =
                  Math.min((double) width / img.getWidth(), (double) height / img.getHeight());
              var icon =
                  new ImageIcon(
                      img.getScaledInstance(
                          (int) (img.getWidth() * ratio),
                          (int) (img.getHeight() * ratio),
                          Image.SCALE_SMOOTH));
              SwingUtilities.invokeLater(
                  () -> {
                    l.setText("");
                    l.setIcon(icon);
                  });
            } catch (Exception ignored) {
            }
          });
    return l;
  }
}
