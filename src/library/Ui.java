package library;

import java.awt.*;
import java.awt.event.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;

final class Ui {
  static final Color BG = new Color(242, 240, 246),
      INK = new Color(49, 40, 61),
      MUTED = new Color(129, 119, 140),
      PURPLE = new Color(111, 85, 128);

  static JPanel panel(LayoutManager layout) {
    JPanel p = new JPanel(layout);
    p.setOpaque(false);
    return p;
  }

  static class Card extends JPanel {
    Card(LayoutManager layout) {
      super(layout);
      setOpaque(false);
      setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
    }

    protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics.create();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setColor(new Color(38, 20, 60, 9));
      g.fillRoundRect(1, 3, getWidth() - 2, getHeight() - 3, 22, 22);
      g.setColor(UIManager.getColor("Panel.background"));
      g.fillRoundRect(0, 0, getWidth() - 2, getHeight() - 4, 22, 22);
      g.dispose();
      super.paintComponent(graphics);
    }
  }

  static JLabel title(String s, int size) {
    JLabel l = new JLabel(s);
    l.setFont(l.getFont().deriveFont(Font.BOLD, (float) size));
    return l;
  }

  static JLabel muted(String s) {
    JLabel l =
        new JLabel(s) {
          @Override
          public void updateUI() {
            super.updateUI();
            setForeground(mutedColor());
          }
        };
    l.setForeground(mutedColor());
    return l;
  }

  static Color mutedColor() {
    Color panel = UIManager.getColor("Panel.background");
    return panel != null && panel.getRed() < 100 ? new Color(195, 188, 204) : MUTED;
  }

  static JButton button(String s, Runnable action) {
    JButton b = new JButton(s);
    b.addActionListener(e -> action.run());
    return b;
  }

  static JScrollPane scroll(Component c) {
    JScrollPane s = new JScrollPane(c);
    s.setBorder(null);
    s.getViewport().setOpaque(false);
    s.setOpaque(false);
    s.getVerticalScrollBar().setUnitIncrement(22);
    return s;
  }

  static String escape(String s) {
    return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
  }

  static void error(Component owner, Throwable t) {
    while (t.getCause() != null) t = t.getCause();
    JOptionPane.showMessageDialog(owner, t.getMessage(), "Library", JOptionPane.ERROR_MESSAGE);
  }

  static <T> void work(Component owner, Callable<T> call, Consumer<T> done) {
    new SwingWorker<T, Void>() {
      protected T doInBackground() throws Exception {
        return call.call();
      }

      protected void done() {
        try {
          done.accept(get());
        } catch (Exception e) {
          error(owner, e);
        }
      }
    }.execute();
  }

  static JPanel form(Object... fields) {
    JPanel p = panel(new GridLayout(0, 1, 0, 6));
    for (Object o : fields)
      p.add(o instanceof Component ? (Component) o : new JLabel(String.valueOf(o)));
    return p;
  }

  static class Grid extends JPanel implements Scrollable {
    private final int tileWidth, tileHeight;

    Grid(int width, int height) {
      super(new GridLayout(0, 3, 18, 18));
      tileWidth = width;
      tileHeight = height;
      setOpaque(false);
      addComponentListener(
          new ComponentAdapter() {
            public void componentResized(ComponentEvent e) {
              int n = Math.max(1, (getWidth() + 18) / (tileWidth + 18));
              GridLayout l = (GridLayout) getLayout();
              if (l.getColumns() != n) {
                l.setColumns(n);
                revalidate();
              }
            }
          });
    }

    public Dimension getPreferredSize() {
      int cols = Math.max(1, ((GridLayout) getLayout()).getColumns());
      return new Dimension(
          tileWidth * cols,
          Math.max(1, (getComponentCount() + cols - 1) / cols) * (tileHeight + 18));
    }

    public Dimension getPreferredScrollableViewportSize() {
      return new Dimension(750, 500);
    }

    public int getScrollableUnitIncrement(Rectangle r, int o, int d) {
      return 25;
    }

    public int getScrollableBlockIncrement(Rectangle r, int o, int d) {
      return 300;
    }

    public boolean getScrollableTracksViewportWidth() {
      return true;
    }

    public boolean getScrollableTracksViewportHeight() {
      return false;
    }
  }

  static Icon icon(String kind) {
    return new Icon() {
      public int getIconWidth() {
        return 22;
      }

      public int getIconHeight() {
        return 22;
      }

      public void paintIcon(Component c, Graphics gg, int x, int y) {
        Graphics2D g = (Graphics2D) gg.create();
        g.translate(x, y);
        g.setColor(c.getForeground());
        g.setStroke(new BasicStroke(1.7f));
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        switch (kind) {
          case "home":
            g.drawPolyline(new int[] {2, 11, 20}, new int[] {10, 2, 10}, 3);
            g.drawRect(5, 10, 12, 10);
            break;
          case "user":
            g.drawOval(7, 1, 8, 8);
            g.drawArc(3, 11, 16, 14, 0, 180);
            break;
          case "chart":
            g.drawLine(2, 20, 20, 20);
            g.drawRect(4, 10, 3, 10);
            g.drawRect(10, 4, 3, 16);
            g.drawRect(16, 7, 3, 13);
            break;
          case "heart":
            g.drawOval(2, 4, 9, 9);
            g.drawOval(11, 4, 9, 9);
            g.drawPolyline(new int[] {3, 11, 19}, new int[] {11, 20, 11}, 3);
            break;
          default:
            g.drawRoundRect(3, 2, 16, 18, 3, 3);
            g.drawLine(7, 2, 7, 20);
            g.drawLine(10, 7, 16, 7);
            g.drawLine(10, 11, 16, 11);
        }
        g.dispose();
      }
    };
  }
}
