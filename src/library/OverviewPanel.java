package library;

import java.awt.*;
import java.sql.*;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javax.swing.*;

final class OverviewPanel extends JPanel {
  private final String username;
  private final boolean admin;

  OverviewPanel(String username, boolean admin) {
    super(new BorderLayout(0, 18));
    this.username = username;
    this.admin = admin;
    setOpaque(false);
    refresh();
  }

  void refresh() {
    removeAll();
    JLabel loading = new JLabel("Loading library activity…");
    add(loading, BorderLayout.NORTH);
    revalidate();
    repaint();
    new SwingWorker<Snapshot, Void>() {
      protected Snapshot doInBackground() throws Exception {
        return read(username, admin);
      }

      protected void done() {
        try {
          showSnapshot(get());
        } catch (Exception e) {
          loading.setText("Could not load dashboard: " + cause(e));
        }
      }
    }.execute();
  }

  private static String cause(Throwable t) {
    while (t.getCause() != null) t = t.getCause();
    return t.getMessage();
  }

  record Snapshot(
      int titles,
      int copies,
      int loans,
      int overdue,
      int reads,
      int members,
      int[] physical,
      int[] digital) {}

  static Snapshot read(String username, boolean admin) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      int titles = count(c, "SELECT COUNT(*) FROM books WHERE archived=FALSE", false, username),
          copies =
              count(
                  c,
                  "SELECT COALESCE(SUM(num_of_books),0) FROM books WHERE availability=TRUE AND"
                      + " archived=FALSE",
                  false,
                  username),
          members = count(c, "SELECT COUNT(*) FROM users WHERE is_admin=FALSE", false, username);
      String condition = admin ? "" : " AND u.username=?";
      int loans =
          count(
              c,
              "SELECT COUNT(*) FROM borrowings b JOIN users u ON u.id=b.user_id WHERE b.status IN"
                  + " ('borrowed','overdue')"
                  + condition,
              !admin,
              username);
      int overdue =
          count(
              c,
              "SELECT COUNT(*) FROM borrowings b JOIN users u ON u.id=b.user_id WHERE b.status IN"
                  + " ('borrowed','overdue') AND b.return_date<CURDATE()"
                  + condition,
              !admin,
              username);
      int reads =
          count(
              c,
              "SELECT COUNT(*) FROM digital_reading_progress p JOIN users u ON u.id=p.user_id WHERE"
                  + " 1=1"
                  + condition,
              !admin,
              username);
      int[] physical =
          monthly(
              c,
              "SELECT YEAR(b.borrow_date), MONTH(b.borrow_date), COUNT(*) FROM borrowings b JOIN users u"
                  + " ON u.id=b.user_id WHERE b.borrow_date>=?"
                  + condition
                  + " GROUP BY 1,2",
              !admin,
              username);
      int[] digital =
          monthly(
              c,
              "SELECT YEAR(p.started_at), MONTH(p.started_at), COUNT(*) FROM reading_sessions p JOIN"
                  + " users u ON u.id=p.user_id WHERE p.started_at>=?"
                  + condition
                  + " GROUP BY 1,2",
              !admin,
              username);
      return new Snapshot(titles, copies, loans, overdue, reads, members, physical, digital);
    }
  }

  private static int count(Connection c, String sql, boolean bind, String username)
      throws SQLException {
    try (PreparedStatement p = c.prepareStatement(sql)) {
      if (bind) p.setString(1, username);
      try (ResultSet r = p.executeQuery()) {
        r.next();
        return r.getInt(1);
      }
    }
  }

  private static int[] monthly(Connection c, String sql, boolean bind, String username)
      throws SQLException {
    int[] values = new int[6];
    YearMonth first = YearMonth.now().minusMonths(5);
    try (PreparedStatement p = c.prepareStatement(sql)) {
      p.setDate(1, java.sql.Date.valueOf(first.atDay(1)));
      if (bind) p.setString(2, username);
      try (ResultSet r = p.executeQuery()) {
        while (r.next()) {
          YearMonth month = YearMonth.of(r.getInt(1), r.getInt(2));
          long index = java.time.temporal.ChronoUnit.MONTHS.between(first, month);
          if (index >= 0 && index < 6) values[(int) index] = r.getInt(3);
        }
      }
    }
    return values;
  }

  private void showSnapshot(Snapshot s) {
    removeAll();
    JPanel stack = Ui.panel(new BorderLayout(0, 18));
    JPanel upper = Ui.panel(new BorderLayout(0, 18));
    JPanel greeting = Ui.panel(new GridLayout(0, 1, 0, 5));
    greeting.add(Ui.title("Hello, " + username, 30));
    greeting.add(
        Ui.muted(
            admin
                ? "Your library at a glance. Physical collections and digital reading, in one"
                    + " place."
                : "A good day to discover your next favourite book."));
    upper.add(greeting, BorderLayout.NORTH);
    JPanel kpis = Ui.panel(new GridLayout(1, 4, 14, 0));
    kpis.add(card("PHYSICAL TITLES", s.titles, "In the collection"));
    kpis.add(card("AVAILABLE COPIES", s.copies, "Ready to borrow"));
    kpis.add(card("ACTIVE LOANS", s.loans, admin ? "Across the library" : "Your physical loans"));
    kpis.add(
        card(
            admin ? "MEMBERS" : "DIGITAL BOOKS",
            admin ? s.members : s.reads,
            admin ? "Registered members" : "In your reading history"));
    upper.add(kpis);
    stack.add(upper, BorderLayout.NORTH);
    JPanel main = Ui.panel(new BorderLayout(0, 18));
    JPanel charts = Ui.panel(new GridLayout(1, 2, 18, 0));
    charts.add(new Chart("Physical borrowing", s.physical, new Color(204, 86, 130)));
    charts.add(new Chart("Digital reading sessions", s.digital, new Color(150, 115, 199)));
    main.add(charts, BorderLayout.NORTH);
    Ui.Card collection = new Ui.Card(new BorderLayout(0, 12));
    collection.add(
        Ui.title(admin ? "Popular physical titles" : "Continue reading", 21), BorderLayout.NORTH);
    JPanel covers = Ui.panel(new GridLayout(1, 4, 18, 0));
    collection.add(covers);
    if (admin) {
      Ui.work(
          this,
          () ->
              Store.query(
                  "SELECT b.id,b.title,b.author,COUNT(br.id) AS loans FROM books b LEFT JOIN"
                      + " borrowings br ON br.book_id=b.id WHERE b.archived=FALSE GROUP BY b.id"
                      + " ORDER BY loans DESC,b.id LIMIT 4"),
          rows -> {
            for (var r : rows) {
              JPanel tile = Ui.panel(new BorderLayout(0, 7));
              tile.add(CoverViews.cover(Store.str(r, "title"), "", "physical", 140, 150));
              tile.add(
                  new JLabel(
                      "<html><b>"
                          + Ui.escape(Store.str(r, "title"))
                          + "</b><br>"
                          + Ui.escape(Store.str(r, "author"))
                          + "</html>"),
                  BorderLayout.SOUTH);
              covers.add(tile);
            }
            covers.revalidate();
            covers.repaint();
          });
    } else {
      Ui.work(
          this,
          () -> ReadingStore.shelf(username, "Continue Reading"),
          rows -> {
            covers.removeAll();
            if (rows.isEmpty()) {
              covers.add(Ui.muted("Open a book in Digital Library to start reading."));
            } else
              for (var r : rows.stream().limit(3).toList()) {
                var a = ReadingStore.map(r);
                JPanel tile = Ui.panel(new BorderLayout(0, 7));
                tile.add(CoverViews.cover(a.title(), a.externalId(), a.source(), 140, 150));
                JPanel bottom = Ui.panel(new GridLayout(0, 1, 0, 6));
                bottom.add(new JLabel("<html><b>" + Ui.escape(a.title()) + "</b></html>"));
                JProgressBar progress = new JProgressBar(0, 100);
                progress.setValue(
                    Store.num(r, "total_units") == 0
                        ? 0
                        : (int)
                            Math.min(
                                100,
                                (long) Store.num(r, "character_offset")
                                    * 100
                                    / Store.num(r, "total_units")));
                progress.setStringPainted(true);
                bottom.add(progress);
                bottom.add(Ui.button("Resume reading", () -> EbookReader.open(this, username, a)));
                tile.add(bottom, BorderLayout.SOUTH);
                covers.add(tile);
              }
            covers.revalidate();
            covers.repaint();
          });
    }
    main.add(collection);
    stack.add(main);
    Ui.Card note = new Ui.Card(new BorderLayout());
    note.add(Ui.title(s.overdue == 0 ? "All caught up" : "Returns need attention", 18));
    note.add(
        Ui.muted(
            s.overdue
                + " overdue physical loans. Digital reading never affects your borrowing"
                + " allowance."),
        BorderLayout.SOUTH);
    stack.add(note, BorderLayout.SOUTH);
    add(Ui.scroll(stack));
    revalidate();
    repaint();
  }

  private JPanel card(String title, int value, String detail) {
    Ui.Card p = new Ui.Card(new BorderLayout(0, 7));
    JLabel h = Ui.muted(title);
    p.add(h, BorderLayout.NORTH);
    p.add(Ui.title(Integer.toString(value), 30));
    p.add(Ui.muted(detail), BorderLayout.SOUTH);
    return p;
  }

  private static final class Chart extends Ui.Card {
    private final String title;
    private final int[] values;
    private final Color color;
    private int hover = -1;

    Chart(String title, int[] values, Color color) {
      super(new BorderLayout());
      this.title = title;
      this.values = values;
      this.color = color;
      setPreferredSize(new Dimension(340, 265));
      addMouseMotionListener(
          new java.awt.event.MouseMotionAdapter() {
            public void mouseMoved(java.awt.event.MouseEvent e) {
              hover = Math.max(0, Math.min(5, (e.getX() - 35) * 6 / Math.max(1, getWidth() - 60)));
              setToolTipText(month(hover) + ": " + values[hover]);
              repaint();
            }
          });
      addMouseListener(
          new java.awt.event.MouseAdapter() {
            public void mouseExited(java.awt.event.MouseEvent e) {
              hover = -1;
              repaint();
            }

            public void mouseClicked(java.awt.event.MouseEvent e) {
              if (hover >= 0)
                JOptionPane.showMessageDialog(
                    Chart.this,
                    month(hover) + " - " + values[hover] + " records",
                    title,
                    JOptionPane.PLAIN_MESSAGE);
            }
          });
    }

    private String month(int i) {
      return YearMonth.now()
          .minusMonths(5 - i)
          .format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH));
    }

    protected void paintComponent(Graphics graphics) {
      super.paintComponent(graphics);
      Graphics2D g = (Graphics2D) graphics.create();
      try {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setFont(getFont().deriveFont(Font.BOLD, 18f));
        g.setColor(UIManager.getColor("Label.foreground"));
        g.drawString(title, 22, 34);
        int max = Arrays.stream(values).max().orElse(0),
            left = 35,
            top = 65,
            bottom = 42,
            w = Math.max(1, getWidth() - 60),
            h = Math.max(1, getHeight() - top - bottom);
        g.setFont(getFont().deriveFont(11f));
        for (int j = 0; j <= 3; j++) {
          int y = top + h * j / 3;
          g.setColor(new Color(235, 232, 239));
          g.drawLine(left, y, left + w, y);
        }
        for (int i = 0; i < 6; i++) {
          int cell = w / 6,
              x = left + i * cell + cell / 5,
              bw = Math.max(5, cell * 3 / 5),
              bh = max == 0 ? 0 : (int) ((long) values[i] * (h - 15) / max);
          g.setColor(i == hover ? color.darker() : color);
          g.fillRoundRect(x, top + h - bh, bw, bh, 9, 9);
          g.setColor(Ui.mutedColor());
          g.drawString(month(i).substring(0, 3), x, top + h + 20);
          if (values[i] > 0) g.drawString(Integer.toString(values[i]), x, top + h - bh - 5);
        }
        if (max == 0) {
          g.setColor(Ui.mutedColor());
          g.drawString("No activity in this period", left + 15, top + h / 2);
        }
      } finally {
        g.dispose();
      }
    }
  }
}
