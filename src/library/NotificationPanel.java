package library;

import java.awt.*;
import java.sql.*;
import java.util.*;
import java.util.List;
import javax.swing.*;

final class NotificationPanel extends JPanel {
  private final String user;
  private final JPanel items = Ui.panel(new GridLayout(0, 1, 0, 12));
  private final JLabel count = Ui.title("Notifications", 24);
  private List<Map<String, Object>> current = List.of();

  NotificationPanel(String user) {
    super(new BorderLayout(0, 18));
    this.user = user;
    setOpaque(false);
    JPanel top = Ui.panel(new BorderLayout());
    top.add(count);
    JPanel actions = Ui.panel(new FlowLayout());
    actions.add(Ui.button("Refresh", this::refresh));
    actions.add(
        Ui.button(
            "Clear shown",
            () ->
                Ui.work(
                    this,
                    () -> {
                      dismiss(user, current);
                      return true;
                    },
                    v -> refresh())));
    top.add(actions, BorderLayout.EAST);
    add(top, BorderLayout.NORTH);
    JPanel holder = Ui.panel(new BorderLayout());
    holder.add(items, BorderLayout.NORTH);
    add(Ui.scroll(holder));
    refresh();
  }

  static List<Map<String, Object>> read(String user) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      var u = Store.require(c, user, false);
      return Store.rows(
          c,
          "SELECT n.* FROM (SELECT"
              + " CONCAT('loan:',br.id,':',br.return_date,':',CASE WHEN br.return_date<CURDATE() THEN 'overdue' ELSE 'due' END)"
              + " AS event_key,b.title,CONCAT(CASE WHEN br.return_date<CURDATE() THEN 'Overdue since ' ELSE 'Due on"
              + " ' END,br.return_date) AS message FROM borrowings br JOIN books b ON b.id=br.book_id"
              + " WHERE br.user_id=? AND br.status<>'returned' AND"
              + " br.return_date<=CURRENT_DATE + INTERVAL '3' DAY UNION ALL SELECT"
              + " CONCAT('reservation:',r.id),b.title,'Your reserved copy is ready to borrow' FROM"
              + " reservations r JOIN books b ON b.id=r.book_id WHERE r.user_id=? AND"
              + " r.status='waiting' AND b.num_of_books>0 AND r.id=(SELECT MIN(q.id) FROM"
              + " reservations q WHERE q.book_id=r.book_id AND q.status='waiting')) n LEFT JOIN"
              + " notification_dismissals d ON d.user_id=? AND d.event_key=n.event_key WHERE"
              + " d.event_key IS NULL",
          u.id(),
          u.id(),
          u.id());
    }
  }

  static void dismiss(String user, List<Map<String, Object>> rows) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      var u = Store.require(c, user, false);
      for (var r : rows)
        Store.update(
            c,
            "INSERT IGNORE INTO notification_dismissals(user_id,event_key) VALUES (?,?)",
            u.id(),
            Store.str(r, "event_key"));
    }
  }

  void refresh() {
    Ui.work(
        this,
        () -> read(user),
        rows -> {
          current = rows;
          count.setText("Notifications (" + rows.size() + " unread)");
          items.removeAll();
          if (rows.isEmpty())
            items.add(
                Ui.muted("You're all caught up. Due-date and reservation alerts appear here."));
          for (var r : rows) {
            Ui.Card card = new Ui.Card(new BorderLayout(0, 8));
            card.add(Ui.title(Store.str(r, "title"), 18));
            card.add(Ui.muted(Store.str(r, "message")), BorderLayout.SOUTH);
            items.add(card);
          }
          items.revalidate();
          items.repaint();
        });
  }
}
