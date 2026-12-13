package library;

import java.awt.*;
import java.sql.*;
import java.util.*;
import javax.swing.*;

final class PhysicalCatalog extends JPanel {
  private final String user;
  private final boolean admin;
  private final JTextField search = new JTextField();
  private final JComboBox<String> genre = new JComboBox<>(),
      availability = new JComboBox<>(new String[] {"All copies", "Available", "Unavailable"});
  private final Ui.Grid grid = new Ui.Grid(235, 365);
  private final JLabel status = Ui.muted("Loading catalog...");
  private int generation;

  PhysicalCatalog(String user, boolean admin) {
    super(new BorderLayout(0, 18));
    this.user = user;
    this.admin = admin;
    setOpaque(false);
    JPanel header = Ui.panel(new BorderLayout(12, 12));
    search.putClientProperty("JTextField.placeholderText", "Search titles and authors");
    header.add(search);
    JPanel actions = Ui.panel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    genre.addItem("All genres");
    actions.add(genre);
    actions.add(availability);
    actions.add(Ui.button("Search", this::refresh));
    if (admin) actions.add(Ui.button("Add book", () -> edit(null)));
    header.add(actions, BorderLayout.EAST);
    add(header, BorderLayout.NORTH);
    add(Ui.scroll(grid));
    add(status, BorderLayout.SOUTH);
    search.addActionListener(e -> refresh());
    genre.addActionListener(e -> refresh());
    availability.addActionListener(e -> refresh());
    Ui.work(
        this,
        () ->
            Store.query(
                "SELECT DISTINCT genre FROM books WHERE genre IS NOT NULL AND genre<>'' ORDER BY"
                    + " genre"),
        rows -> {
          for (var r : rows) genre.addItem(Store.str(r, "genre"));
        });
    refresh();
  }

  void search(String value) {
    search.setText(value);
    refresh();
  }

  void refresh() {
    int request = ++generation;
    String q = search.getText().trim(), g = Objects.toString(genre.getSelectedItem(), "All genres");
    int a = availability.getSelectedIndex();
    status.setText("Loading physical catalog...");
    Ui.work(
        this,
        () -> {
          try (Connection c = DatabaseManager.getConnection()) {
            Store.require(c, user, false);
            return Store.rows(
                c,
                "SELECT * FROM books WHERE archived=FALSE AND (title LIKE ? OR author LIKE ?) AND"
                    + " (?='All genres' OR genre=?) AND (?=0 OR (?=1 AND num_of_books>0 AND"
                    + " availability=TRUE) OR (?=2 AND (num_of_books=0 OR availability=FALSE))) ORDER BY"
                    + " title",
                "%" + q + "%",
                "%" + q + "%",
                g,
                g,
                a,
                a,
                a);
          }
        },
        rows -> {
          if (request != generation) return;
          grid.removeAll();
          for (var r : rows) grid.add(tile(r));
          status.setText(
              rows.size() + " physical titles | Inventory is separate from digital reading");
          grid.revalidate();
          grid.repaint();
        });
  }

  private JPanel tile(Map<String, Object> r) {
    Ui.Card card = new Ui.Card(new BorderLayout(0, 12));
    String title = Store.str(r, "title"), author = Store.str(r, "author");
    int id = Store.num(r, "id"), copies = Store.num(r, "num_of_books");
    boolean available = copies > 0 && Store.bool(r, "availability");
    JPanel cover = new JPanel(new BorderLayout());
    Color[] colors = {
      new Color(207, 219, 204),
      new Color(228, 205, 211),
      new Color(207, 210, 231),
      new Color(234, 217, 189)
    };
    cover.setBackground(colors[Math.floorMod(id, 4)]);
    cover.setPreferredSize(new Dimension(150, 145));
    cover.setBorder(BorderFactory.createEmptyBorder(20, 12, 20, 12));
    JLabel text =
        new JLabel("<html><center>" + Ui.escape(title) + "</center></html>", SwingConstants.CENTER);
    text.setFont(new Font("Serif", Font.BOLD, 19));
    text.setForeground(Ui.INK);
    cover.add(text);
    card.add(
        Store.str(r, "cover_url").isBlank()
            ? cover
            : CoverViews.cover(title, Store.str(r, "cover_url"), "metadata", 140, 145),
        BorderLayout.NORTH);
    JPanel info = Ui.panel(new GridLayout(0, 1, 0, 4));
    info.add(new JLabel("<html><b>" + Ui.escape(title) + "</b></html>"));
    info.add(Ui.muted(author));
    JLabel badge = Ui.muted(available ? copies + " copies available" : "Unavailable");
    badge.setForeground(available ? new Color(34, 130, 101) : new Color(184, 86, 112));
    info.add(badge);
    card.add(info);
    JPanel buttons = Ui.panel(new GridLayout(1, 2, 6, 0));
    buttons.add(Ui.button("Details", () -> details(r)));
    buttons.add(
        Ui.button(
            admin ? "Edit" : available ? "Borrow" : "Reserve",
            () -> {
              if (admin) edit(r);
              else if (available)
                new BorrowManager(
                    SwingUtilities.getWindowAncestor(this),
                    user,
                    id,
                    title,
                    author,
                    Store.str(r, "genre"),
                    Store.str(r, "cover_url"),
                    copies);
              else
                Ui.work(
                    this,
                    () -> {
                      Circulation.reserve(user, id);
                      return true;
                    },
                    v -> {
                      JOptionPane.showMessageDialog(this, "Added to the reservation queue.");
                      refresh();
                    });
            }));
    card.add(buttons, BorderLayout.SOUTH);
    return card;
  }

  private void details(Map<String, Object> r) {
    JTextArea text =
        new JTextArea(
            Store.str(r, "title")
                + "\n"
                + Store.str(r, "author")
                + "\nGenre: "
                + Store.str(r, "genre")
                + "\nISBN: "
                + Store.str(r, "isbn")
                + "\n\n"
                + Store.str(r, "description"),
            12,
            42);
    text.setLineWrap(true);
    text.setWrapStyleWord(true);
    text.setEditable(false);
    JOptionPane.showMessageDialog(
        this, Ui.scroll(text), "Physical book details", JOptionPane.PLAIN_MESSAGE);
  }

  private void edit(Map<String, Object> r) {
    JTextField title = new JTextField(r == null ? "" : Store.str(r, "title")),
        author = new JTextField(r == null ? "" : Store.str(r, "author")),
        g = new JTextField(r == null ? "" : Store.str(r, "genre")),
        isbn = new JTextField(r == null ? "" : Store.str(r, "isbn"));
    JSpinner copies =
        new JSpinner(
            new SpinnerNumberModel(r == null ? 1 : Store.num(r, "num_of_books"), 0, 100000, 1));
    JTextArea desc = new JTextArea(r == null ? "" : Store.str(r, "description"), 4, 30);
    desc.setLineWrap(true);
    JCheckBox archive = new JCheckBox("Archive this title (retain all loan history)");
    Object[] fields = {
      "Title",
      title,
      "Author",
      author,
      "Genre",
      g,
      "ISBN (optional)",
      isbn,
      "Available copies",
      copies,
      "Description",
      Ui.scroll(desc),
      archive
    };
    if (JOptionPane.showConfirmDialog(
            this,
            fields,
            r == null ? "Add physical book" : "Edit physical book",
            JOptionPane.OK_CANCEL_OPTION)
        != JOptionPane.OK_OPTION) return;
    String t = title.getText().trim(),
        a = author.getText().trim(),
        is = isbn.getText().replaceAll("[- ]", "");
    if (t.isEmpty() || a.isEmpty() || !validIsbn(is)) {
      Ui.error(this, new Exception("Enter a title, author and valid ISBN (or leave ISBN empty)."));
      return;
    }
    String genreValue = g.getText().trim(), description = desc.getText();
    int availableCopies = (int) copies.getValue();
    boolean archived = archive.isSelected();
    Ui.work(
        this,
        () -> {
          try (Connection c = DatabaseManager.getConnection()) {
            Store.require(c, user, true);
            c.setAutoCommit(false);
            try {
              if (r == null)
                Store.update(
                    c,
                    "INSERT INTO"
                        + " books(title,author,genre,isbn,description,num_of_books,availability)"
                        + " VALUES (?,?,?,?,?,?,?)",
                    t,
                    a,
                    genreValue,
                    is,
                    description,
                    availableCopies,
                    availableCopies > 0);
              else if (Store.update(
                      c,
                      "UPDATE books SET"
                          + " title=?,author=?,genre=?,isbn=?,description=?,num_of_books=?,availability=?,archived=?"
                          + " WHERE id=? AND num_of_books=?",
                      t,
                      a,
                      genreValue,
                      is,
                      description,
                      availableCopies,
                      availableCopies > 0,
                      archived,
                      r.get("id"),
                      r.get("num_of_books"))
                  != 1) throw new SQLException("Inventory changed. Refresh and try again.");
              Store.audit(c, user, "Save physical book", t);
              c.commit();
              return true;
            } catch (Exception e) {
              c.rollback();
              throw e;
            }
          }
        },
        v -> refresh());
  }

  static boolean validIsbn(String s) {
    if (s.isEmpty()) return true;
    if (s.matches("\\d{13}")) {
      int n = 0;
      for (int i = 0; i < 13; i++) n += (s.charAt(i) - '0') * (i % 2 == 0 ? 1 : 3);
      return n % 10 == 0;
    }
    if (s.matches("\\d{9}[\\dXx]")) {
      int n = 0;
      for (int i = 0; i < 10; i++)
        n +=
            (i == 9 && Character.toUpperCase(s.charAt(i)) == 'X' ? 10 : s.charAt(i) - '0')
                * (10 - i);
      return n % 11 == 0;
    }
    return false;
  }
}
