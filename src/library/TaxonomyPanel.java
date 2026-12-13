package library;

import java.awt.*;
import java.sql.*;
import java.util.*;
import javax.swing.*;

final class TaxonomyPanel extends JPanel {
  private final String user;
  private final boolean authors;
  private final DefaultListModel<String> model = new DefaultListModel<>();
  private final JList<String> list = new JList<>(model);

  TaxonomyPanel(String user, boolean authors) {
    super(new BorderLayout(0, 18));
    this.user = user;
    this.authors = authors;
    setOpaque(false);
    add(Ui.title(authors ? "Authors" : "Genres", 24), BorderLayout.NORTH);
    Ui.Card card = new Ui.Card(new BorderLayout());
    card.add(Ui.scroll(list));
    add(card);
    JPanel actions = Ui.panel(new FlowLayout(FlowLayout.LEFT));
    actions.add(Ui.button("Rename selected", this::rename));
    actions.add(Ui.button("Refresh", this::refresh));
    actions.add(Ui.muted("Add authors and genres when adding a physical book."));
    add(actions, BorderLayout.SOUTH);
    refresh();
  }

  void refresh() {
    String column = authors ? "author" : "genre";
    Ui.work(
        this,
        () -> {
          try (Connection c = DatabaseManager.getConnection()) {
            Store.require(c, user, true);
            return Store.rows(
                c,
                "SELECT DISTINCT "
                    + column
                    + " AS item_name FROM books WHERE "
                    + column
                    + "<>'' ORDER BY "
                    + column);
          }
        },
        rows -> {
          model.clear();
          for (var r : rows) model.addElement(Store.str(r, "item_name"));
        });
  }

  private void rename() {
    String old = list.getSelectedValue();
    if (old == null) return;
    String value = JOptionPane.showInputDialog(this, "New name", old);
    if (value == null || value.isBlank() || value.length() > 255) return;
    Ui.work(
        this,
        () -> {
          rename(user, authors, old, value.trim());
          return true;
        },
        v -> refresh());
  }

  static void rename(String user, boolean authors, String old, String value) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      Store.require(c, user, true);
      c.setAutoCommit(false);
      try {
        String column = authors ? "author" : "genre";
        Store.update(c, "UPDATE books SET " + column + "=? WHERE " + column + "=?", value, old);
        Store.audit(c, user, "Rename " + column, old + " -> " + value);
        c.commit();
      } catch (SQLException e) {
        c.rollback();
        throw e;
      }
    }
  }
}
