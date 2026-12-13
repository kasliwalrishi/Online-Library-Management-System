package library;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import java.awt.*;
import java.awt.event.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import javax.swing.*;

final class Ui {
  static final Color BG = new Color(242, 240, 246),
      INK = new Color(49, 40, 61),
      MUTED = new Color(100, 92, 111),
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

  static Icon svgIcon(String name, int size) {
    Color light = new Color(117, 91, 130), dark = new Color(211, 189, 223);
    FlatSVGIcon.ColorFilter filter =
        new FlatSVGIcon.ColorFilter().add(new Color(117, 91, 130), light, dark);
    return new FlatSVGIcon("library/icons/" + name + ".svg", size, size).setColorFilter(filter);
  }

  static void fitWindow(Window window, Dimension preferred, Dimension minimum) {
    if (GraphicsEnvironment.isHeadless()) {
      window.setMinimumSize(minimum);
      window.setSize(preferred);
      return;
    }
    Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
    int width = Math.max(1, usable.width - 24), height = Math.max(1, usable.height - 24);
    window.setMinimumSize(new Dimension(Math.min(minimum.width, width), Math.min(minimum.height, height)));
    window.setSize(new Dimension(Math.min(preferred.width, width), Math.min(preferred.height, height)));
    window.setLocationRelativeTo(window.getOwner());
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
    message(owner, "Something went wrong", t.getMessage(), JOptionPane.ERROR_MESSAGE);
  }

  static void message(Component owner, String title, String message, int type) {
    JDialog dialog = dialog(owner, title);
    JPanel card = new Card(new BorderLayout(16, 12));
    card.add(new JLabel(svgIcon(type == JOptionPane.ERROR_MESSAGE ? "shield" : "books", 34)), BorderLayout.WEST);
    JTextArea text = new JTextArea(message == null || message.isBlank() ? "Please try again." : message);
    text.setEditable(false);
    text.setOpaque(false);
    text.setColumns(34);
    text.setRows(3);
    text.setLineWrap(true);
    text.setWrapStyleWord(true);
    text.setFocusable(false);
    card.add(text, BorderLayout.CENTER);
    JButton close = button("Got it", dialog::dispose);
    stylePrimary(close);
    JPanel actions = panel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    actions.add(close);
    card.add(actions, BorderLayout.SOUTH);
    dialog.setContentPane(card);
    dialog.getRootPane().setDefaultButton(close);
    fitDialog(dialog, new Dimension(480, 240), new Dimension(360, 200));
    dialog.setVisible(true);
  }

  static boolean confirm(Component owner, String title, String message, String cancel, String accept) {
    JDialog dialog = dialog(owner, title);
    boolean[] accepted = {false};
    JPanel card = new Card(new BorderLayout(16, 12));
    card.add(new JLabel(svgIcon("shield", 34)), BorderLayout.WEST);
    JTextArea text = new JTextArea(message);
    text.setEditable(false);
    text.setOpaque(false);
    text.setColumns(34);
    text.setRows(3);
    text.setLineWrap(true);
    text.setWrapStyleWord(true);
    text.setFocusable(false);
    card.add(text, BorderLayout.CENTER);
    JPanel actions = panel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
    JButton back = button(cancel, dialog::dispose), proceed = button(accept, () -> { accepted[0] = true; dialog.dispose(); });
    styleSecondary(back);
    stylePrimary(proceed);
    actions.add(back);
    actions.add(proceed);
    card.add(actions, BorderLayout.SOUTH);
    dialog.setContentPane(card);
    dialog.getRootPane().setDefaultButton(back);
    dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
        KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
    fitDialog(dialog, new Dimension(500, 260), new Dimension(380, 210));
    dialog.setVisible(true);
    return accepted[0];
  }

  static String promptPassword(Component owner, String title, String instruction, String acceptLabel) {
    JDialog dialog = dialog(owner, title);
    boolean[] accepted = {false};
    JPasswordField password = new JPasswordField(24);
    char echo = password.getEchoChar();
    JToggleButton reveal = new JToggleButton("Show");
    reveal.addActionListener(e -> {
      password.setEchoChar(reveal.isSelected() ? (char) 0 : echo);
      reveal.setText(reveal.isSelected() ? "Hide" : "Show");
    });
    JPanel secret = panel(new BorderLayout(8, 0));
    secret.add(password, BorderLayout.CENTER);
    secret.add(reveal, BorderLayout.EAST);
    JPanel fields = panel(new BorderLayout(0, 10));
    JTextArea note = new JTextArea(instruction);
    note.setEditable(false);
    note.setOpaque(false);
    note.setColumns(36);
    note.setRows(2);
    note.setLineWrap(true);
    note.setWrapStyleWord(true);
    note.setFocusable(false);
    note.setForeground(mutedColor());
    fields.add(note, BorderLayout.NORTH);
    fields.add(secret, BorderLayout.CENTER);
    JPanel card = new Card(new BorderLayout(0, 16));
    card.add(new JLabel(svgIcon("shield", 34)), BorderLayout.WEST);
    card.add(fields, BorderLayout.CENTER);
    JPanel actions = panel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
    JButton cancel = button("Cancel", dialog::dispose);
    JButton set = button(acceptLabel, () -> { accepted[0] = true; dialog.dispose(); });
    styleSecondary(cancel);
    stylePrimary(set);
    actions.add(cancel);
    actions.add(set);
    card.add(actions, BorderLayout.SOUTH);
    dialog.setContentPane(card);
    dialog.getRootPane().setDefaultButton(set);
    dialog.getRootPane().registerKeyboardAction(e -> dialog.dispose(),
        KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
    fitDialog(dialog, new Dimension(500, 250), new Dimension(390, 210));
    dialog.setVisible(true);
    return accepted[0] ? new String(password.getPassword()) : null;
  }

  static void about(Window owner) {
    JDialog dialog = new JDialog(owner, "About Library One", Dialog.ModalityType.APPLICATION_MODAL);
    JPanel root = new JPanel(new BorderLayout(0, 18));
    root.setBorder(BorderFactory.createEmptyBorder(28, 32, 26, 32));
    JPanel brand = panel(new BorderLayout(16, 0));
    brand.add(new JLabel(svgIcon("books", 48)), BorderLayout.WEST);
    JPanel copy = panel(new GridLayout(0, 1, 0, 5));
    copy.add(title("Library One", 25));
    copy.add(muted("Physical and digital library management"));
    brand.add(copy);
    root.add(brand, BorderLayout.NORTH);
    JPanel info = new Card(new GridLayout(0, 1, 0, 8));
    info.add(new JLabel("Version 2.0.1"));
    info.add(muted("Java 17 desktop application"));
    info.add(muted("Your library data stays in the location you choose."));
    root.add(info);
    JButton close = button("Close", dialog::dispose);
    stylePrimary(close);
    JPanel actions = panel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
    actions.add(close);
    root.add(actions, BorderLayout.SOUTH);
    dialog.setContentPane(root);
    dialog.getRootPane().setDefaultButton(close);
    fitDialog(dialog, new Dimension(560, 330), new Dimension(400, 270));
    dialog.setVisible(true);
  }

  private static JDialog dialog(Component owner, String title) {
    Window parent = owner == null ? null : owner instanceof Window ? (Window) owner : SwingUtilities.getWindowAncestor(owner);
    JDialog dialog = new JDialog(parent, title, Dialog.ModalityType.APPLICATION_MODAL);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    return dialog;
  }

  private static void fitDialog(JDialog dialog, Dimension preferred, Dimension minimum) {
    dialog.pack();
    Dimension packed = dialog.getSize();
    fitWindow(dialog, new Dimension(Math.max(preferred.width, packed.width), Math.max(preferred.height, packed.height)), minimum);
  }

  static void stylePrimary(AbstractButton button) {
    button.setBackground(PURPLE);
    button.setForeground(Color.WHITE);
    button.setFocusPainted(false);
  }

  static void styleSecondary(AbstractButton button) {
    button.setBackground(UIManager.getColor("Panel.background"));
    button.setForeground(UIManager.getColor("Label.foreground"));
    button.setFocusPainted(false);
  }

  static JWindow splash() {
    JWindow window = new JWindow();
    JPanel root = new JPanel(new BorderLayout(0, 20));
    root.setBorder(BorderFactory.createEmptyBorder(30, 34, 28, 34));
    root.setBackground(UIManager.getColor("Panel.background"));
    JPanel brand = panel(new BorderLayout(16, 0));
    brand.add(new JLabel(svgIcon("books", 46)), BorderLayout.WEST);
    JPanel words = panel(new GridLayout(0, 1, 0, 6));
    words.add(title("LIBRARY / ONE", 23));
    words.add(muted("Physical & digital library management"));
    words.add(muted("Version 2.0.1"));
    brand.add(words);
    root.add(brand, BorderLayout.NORTH);
    JProgressBar progress = new JProgressBar();
    progress.setIndeterminate(true);
    progress.setPreferredSize(new Dimension(420, 8));
    root.add(progress, BorderLayout.SOUTH);
    window.setContentPane(root);
    window.pack();
    window.setLocationRelativeTo(null);
    return window;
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
