package library;

import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.concurrent.*;
import javax.swing.*;

final class EbookReader extends JDialog {
  private final String user;
  private final ReadingStore.Asset asset;
  private final BookDocument document;
  private final JTextArea text = new JTextArea();
  private final JLabel image = new JLabel("Loading page...", SwingConstants.CENTER),
      status = new JLabel();
  private final JScrollPane scroll;
  private final JProgressBar progress = new JProgressBar(0, 100);
  private final JComboBox<BookDocument.Chapter> chapters;
  private int page, font = 19, seconds, lastPosition;
  private float zoom = 1.2f;
  private boolean ready, closing, full, preservePosition;
  private Rectangle normal;
  private final String session = UUID.randomUUID().toString();
  private final javax.swing.Timer timer;
  private final ExecutorService io = Executors.newSingleThreadExecutor();

  static void open(Component owner, String user, ReadingStore.Asset asset) {
    Ui.work(
        owner,
        () -> new Object[] {ReadingStore.document(user, asset), ReadingStore.progress(user, asset)},
        values ->
            new EbookReader(
                SwingUtilities.getWindowAncestor(owner),
                user,
                asset,
                (BookDocument) values[0],
                (ReadingStore.Progress) values[1]));
  }

  EbookReader(
      Window owner,
      String user,
      ReadingStore.Asset asset,
      BookDocument document,
      ReadingStore.Progress saved) {
    super(owner, asset.title(), ModalityType.MODELESS);
    this.user = user;
    this.asset = asset;
    this.document = document;
    setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
    Ui.fitWindow(this, new Dimension(1050, 780), new Dimension(720, 500));
    setLayout(new BorderLayout());
    JPanel header = Ui.panel(new BorderLayout());
    header.setBorder(BorderFactory.createEmptyBorder(14, 18, 12, 18));
    header.add(Ui.title(asset.title(), 20), BorderLayout.NORTH);
    GridLayout toolbarLayout = new GridLayout(0, 6, 7, 8);
    JPanel toolbar = Ui.panel(toolbarLayout);
    chapters = new JComboBox<>(document.chapters.toArray(BookDocument.Chapter[]::new));
    chapters.setPreferredSize(new Dimension(200, 32));
    toolbar.add(chapters);
    toolbar.add(
        Ui.button(
            "Previous", () -> jump(document.isPdf() ? page - 1 : Math.max(0, offset() - 2500))));
    toolbar.add(
        Ui.button(
            "Next",
            () ->
                jump(
                    document.isPdf()
                        ? page + 1
                        : Math.min(document.total() - 1, offset() + 2500))));
    toolbar.add(Ui.button("A-", () -> resize(-1)));
    toolbar.add(Ui.button("A+", () -> resize(1)));
    toolbar.add(Ui.button("Find", this::find));
    toolbar.add(Ui.button("Bookmark", this::bookmark));
    toolbar.add(Ui.button("Bookmarks", this::marks));
    toolbar.add(Ui.button("Fullscreen", this::fullscreen));
    JComboBox<String> theme = new JComboBox<>(new String[] {"Paper", "Sepia", "Night"});
    theme.addActionListener(e -> theme(theme.getSelectedIndex()));
    toolbar.add(theme);
    toolbar.addComponentListener(
        new ComponentAdapter() {
          public void componentResized(ComponentEvent e) {
            int columns = toolbar.getWidth() < 850 ? 3 : toolbar.getWidth() < 1180 ? 5 : 6;
            if (toolbarLayout.getColumns() != columns) {
              toolbarLayout.setColumns(columns);
              toolbar.revalidate();
            }
          }
        });
    header.add(toolbar);
    add(header, BorderLayout.NORTH);
    text.setEditable(false);
    text.setLineWrap(true);
    text.setWrapStyleWord(true);
    text.setMargin(new Insets(30, 60, 40, 60));
    text.setFont(new Font("Serif", Font.PLAIN, font));
    text.setText(document.text);
    text.setCaretPosition(0);
    scroll = Ui.scroll(document.isPdf() ? image : text);
    add(scroll);
    JPanel bottom = Ui.panel(new BorderLayout(18, 0));
    bottom.setBorder(BorderFactory.createEmptyBorder(10, 20, 12, 20));
    bottom.add(status, BorderLayout.WEST);
    bottom.add(progress);
    bottom.add(Ui.button("Save & close", this::closeReader), BorderLayout.EAST);
    add(bottom, BorderLayout.SOUTH);
    progress.setStringPainted(true);
    chapters.addActionListener(
        e -> {
          if (ready) jump(((BookDocument.Chapter) chapters.getSelectedItem()).offset());
        });
    scroll
        .getVerticalScrollBar()
        .addAdjustmentListener(
            e -> {
              if (ready) {
                update();
                if (!preservePosition) lastPosition = offset();
              }
            });
    addComponentListener(
        new ComponentAdapter() {
          public void componentResized(ComponentEvent e) {
            if (ready && !document.isPdf() && !closing) {
              int saved = lastPosition;
              preservePosition = true;
              SwingUtilities.invokeLater(
                  () -> {
                    if (!closing) jump(saved);
                    SwingUtilities.invokeLater(() -> preservePosition = false);
                  });
            }
          }
        });
    timer =
        new javax.swing.Timer(
            1000,
            e -> {
              if (isFocused() && !closing) {
                seconds++;
                if (seconds % 10 == 0) save(false);
              }
            });
    addWindowListener(
        new WindowAdapter() {
          public void windowClosing(WindowEvent e) {
            closeReader();
          }
        });
    getRootPane()
        .registerKeyboardAction(
            e -> {
              if (full) fullscreen();
            },
            KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
            JComponent.WHEN_IN_FOCUSED_WINDOW);
    setVisible(true);
    theme(0);
    SwingUtilities.invokeLater(
        () -> {
          ready = true;
          jump(saved.offset());
          timer.start();
        });
  }

  private int offset() {
    return document.isPdf()
        ? page
        : Math.max(
            0,
            text.viewToModel2D(
                new Point(text.getInsets().left, scroll.getViewport().getViewPosition().y + 4)));
  }

  private boolean complete() {
    return document.isPdf()
        ? page == document.total() - 1
        : scroll.getVerticalScrollBar().getValue()
                + scroll.getVerticalScrollBar().getVisibleAmount()
            >= scroll.getVerticalScrollBar().getMaximum();
  }

  private void update() {
    int n = document.total();
    int percent = n == 0 ? 0 : complete() ? 100 : (int) ((long) offset() * 100 / n);
    progress.setValue(Math.min(100, percent));
    status.setText(
        document.isPdf() ? "Page " + (page + 1) + " / " + n : "Position " + offset() + " / " + n);
  }

  private void jump(int position) {
    if (closing) return;
    int p = Math.max(0, Math.min(Math.max(0, document.total() - 1), position));
    lastPosition = p;
    if (document.isPdf()) {
      page = p;
      if (chapters.getSelectedIndex() != p) {
        boolean wasReady = ready;
        ready = false;
        chapters.setSelectedIndex(p);
        ready = wasReady;
      }
      image.setText("Loading page...");
      float scale = zoom;
      io.execute(
          () -> {
            try {
              var img = document.page(p, scale);
              SwingUtilities.invokeLater(
                  () -> {
                    if (!closing && page == p) {
                      image.setIcon(new ImageIcon(img));
                      image.setText("");
                      scroll.getViewport().setViewPosition(new Point());
                      update();
                    }
                  });
            } catch (Exception e) {
              SwingUtilities.invokeLater(() -> Ui.error(this, e));
            }
          });
    } else {
      try {
        Rectangle r = text.modelToView2D(p).getBounds();
        scroll.getViewport().setViewPosition(new Point(0, Math.max(0, r.y - 4)));
        update();
      } catch (Exception e) {
        Ui.error(this, e);
      }
    }
  }

  private void resize(int delta) {
    if (document.isPdf()) {
      zoom = Math.max(.5f, Math.min(2.5f, zoom + delta * .15f));
      jump(page);
    } else {
      int old = lastPosition;
      font = Math.max(12, Math.min(32, font + delta));
      text.setFont(text.getFont().deriveFont((float) font));
      preservePosition = true;
      SwingUtilities.invokeLater(
          () -> {
            jump(old);
            SwingUtilities.invokeLater(() -> preservePosition = false);
          });
    }
  }

  private void theme(int index) {
    Color bg =
        index == 2
            ? new Color(36, 34, 40)
            : index == 1 ? new Color(245, 231, 202) : new Color(253, 252, 249);
    text.setBackground(bg);
    text.setForeground(index == 2 ? new Color(232, 226, 215) : Ui.INK);
    image.setOpaque(true);
    image.setBackground(bg);
    image.setForeground(index == 2 ? new Color(232, 226, 215) : Ui.INK);
    scroll.getViewport().setBackground(bg);
  }

  private void fullscreen() {
    if (!full) {
      normal = getBounds();
      setBounds(getGraphicsConfiguration().getBounds());
    } else setBounds(normal);
    full = !full;
  }

  private void find() {
    String term = JOptionPane.showInputDialog(this, "Find in book:");
    if (term == null || term.isBlank()) return;
    if (document.isPdf()) {
      io.execute(
          () -> {
            try {
              int found = document.findPdf(term, page);
              SwingUtilities.invokeLater(
                  () -> {
                    if (found < 0) JOptionPane.showMessageDialog(this, "No match found.");
                    else jump(found);
                  });
            } catch (Exception e) {
              SwingUtilities.invokeLater(() -> Ui.error(this, e));
            }
          });
    } else {
      String lower = document.text.toLowerCase(Locale.ROOT), needle = term.toLowerCase(Locale.ROOT);
      int at = lower.indexOf(needle, Math.max(offset(), text.getSelectionEnd()));
      if (at < 0) at = lower.indexOf(needle);
      if (at < 0) {
        JOptionPane.showMessageDialog(this, "No match found.");
        return;
      }
      jump(at);
      text.select(at, Math.min(document.total(), at + term.length()));
      text.requestFocusInWindow();
    }
  }

  private void bookmark() {
    int p = offset();
    io.execute(
        () -> {
          try {
            ReadingStore.bookmark(user, asset, p, false);
            SwingUtilities.invokeLater(() -> status.setText("Bookmark saved"));
          } catch (Exception e) {
            SwingUtilities.invokeLater(() -> Ui.error(this, e));
          }
        });
  }

  private void marks() {
    Ui.work(
        this,
        () -> ReadingStore.marks(user, asset),
        list -> {
          if (list.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No bookmarks yet.");
            return;
          }
          Integer chosen =
              (Integer)
                  JOptionPane.showInputDialog(
                      this,
                      document.isPdf() ? "Page index (starts at zero)" : "Saved reading positions",
                      "Bookmarks",
                      JOptionPane.PLAIN_MESSAGE,
                      null,
                      list.toArray(),
                      list.get(0));
          if (chosen != null) jump(chosen);
        });
  }

  private void save(boolean exit) {
    int p = offset(), duration = seconds;
    boolean done = complete();
    io.execute(
        () -> {
          try {
            ReadingStore.save(user, asset, p, document.total(), done, session, duration);
            if (exit) {
              document.close();
              SwingUtilities.invokeLater(this::dispose);
              io.shutdown();
            }
          } catch (Exception e) {
            SwingUtilities.invokeLater(
                () -> {
                  closing = false;
                  Ui.error(this, e);
                  if (exit) timer.start();
                });
          }
        });
  }

  private void closeReader() {
    if (closing) return;
    timer.stop();
    closing = true;
    save(true);
  }
}
