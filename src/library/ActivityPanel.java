package library;

import java.awt.*;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.*;

final class ActivityPanel extends JPanel {
  private final String user, mode;
  private final boolean admin;
  private final JTable table = new JTable();
  private final TablePage paged = new TablePage(table);
  private List<Map<String, Object>> data = List.of();

  ActivityPanel(String user, boolean admin, String mode) {
    super(new BorderLayout(0, 16));
    this.user = user;
    this.admin = admin;
    this.mode = mode;
    setOpaque(false);
    JPanel head = Ui.panel(new BorderLayout());
    head.add(Ui.title(mode, 24));
    head.add(Ui.button("Refresh", this::refresh), BorderLayout.EAST);
    add(head, BorderLayout.NORTH);
    table.setRowHeight(36);
    table.setAutoCreateRowSorter(true);
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    table.setFillsViewportHeight(true);
    Ui.Card body = new Ui.Card(new BorderLayout());
    body.add(paged);
    add(body);
    JPanel actions = Ui.panel(new FlowLayout(FlowLayout.LEFT));
    if (admin && !mode.equals("Reservations")) actions.add(Ui.button("Issue book", this::issue));
    if (mode.equals("Reservations"))
      actions.add(Ui.button("Cancel reservation", () -> action("cancel")));
    else {
      actions.add(Ui.button("Return", () -> action("return")));
      actions.add(Ui.button("Renew +7 days", () -> action("renew")));
      actions.add(Ui.button("Receipt", this::receipt));
    }
    add(actions, BorderLayout.SOUTH);
    refresh();
  }

  void refresh() {
    Ui.work(
        this,
        () -> {
          try (Connection c = DatabaseManager.getConnection()) {
            var u = Store.require(c, user, admin);
            if (mode.equals("Reservations"))
              return Store.rows(
                  c,
                  "SELECT r.id,b.title,u.username,r.created_at,r.status,(SELECT COUNT(*) FROM"
                      + " reservations q WHERE q.book_id=r.book_id AND q.status='waiting' AND"
                      + " q.id<=r.id) AS queue_position FROM reservations r JOIN books b ON"
                      + " b.id=r.book_id JOIN users u ON u.id=r.user_id WHERE (?=TRUE OR"
                      + " r.user_id=?) ORDER BY r.id DESC",
                  admin,
                  u.id());
            String endDate = "CASE WHEN br.status='returned' THEN COALESCE(br.returned_at,br.return_date) ELSE CURRENT_DATE END";
            String sql = "SELECT br.id,b.title,u.username,br.borrow_date,br.return_date,br.returned_at,br.status,br.renewals,GREATEST(0,"
                + Store.overdueDays(c,endDate,"br.return_date")
                + ")*br.fee_rate AS late_fee FROM borrowings br JOIN books b ON b.id=br.book_id JOIN users u ON u.id=br.user_id WHERE 1=1"
                + (admin ? "" : " AND u.id=?") + (mode.equals("Overdue Books") ? " AND br.status<>'returned' AND br.return_date<CURRENT_DATE" : "") + " ORDER BY br.id DESC";
            return Store.rows(c, sql, admin ? new Object[0] : new Object[] {u.id()});
          }
        },
        rows -> {
          data = rows;
          DefaultTableModel m =
              new DefaultTableModel() {
                public boolean isCellEditable(int r, int col) {
                  return false;
                }
              };
          String[] cols =
              mode.equals("Reservations")
                  ? new String[] {
                    "id", "title", "username", "created_at", "status", "queue_position"
                  }
                  : new String[] {
                    "id",
                    "title",
                    "username",
                    "borrow_date",
                    "return_date",
                    "returned_at",
                    "status",
                    "renewals",
                    "late_fee"
                  };
          for (String col : cols) m.addColumn(col.replace('_', ' '));
          for (var r : rows) {
            Object[] values = new Object[cols.length];
            for (int i = 0; i < cols.length; i++) values[i] = r.get(cols[i]);
            m.addRow(values);
          }
          paged.model(m);
        });
  }

  private Map<String, Object> selected() {
    int n = table.getSelectedRow();
    if (n < 0) {
      JOptionPane.showMessageDialog(this, "Select a record first.");
      return null;
    }
    return data.get(table.convertRowIndexToModel(n));
  }

  private void action(String action) {
    var r = selected();
    if (r == null) return;
    int id = Store.num(r, "id");
    Ui.work(
        this,
        () -> {
          switch (action) {
            case "return":
              Circulation.returnLoan(user, id);
              break;
            case "renew":
              Circulation.renew(user, id);
              break;
            default:
              Circulation.cancel(user, id);
          }
          return true;
        },
        v -> {
          JOptionPane.showMessageDialog(this, "Record updated.");
          refresh();
        });
  }

  private void issue() {
    Ui.work(
        this,
        () ->
            new Object[] {
              Store.query(
                  "SELECT username FROM users WHERE active=TRUE AND is_admin=FALSE ORDER BY"
                      + " username"),
              Store.query(
                  "SELECT id,title FROM books WHERE archived=FALSE AND availability=TRUE AND"
                      + " num_of_books>0 ORDER BY title"),
              Circulation.policy()
            },
        values -> {
          @SuppressWarnings("unchecked")
          var members = (java.util.List<Map<String, Object>>) values[0];
          @SuppressWarnings("unchecked")
          var books = (java.util.List<Map<String, Object>>) values[1];
          if (members.isEmpty() || books.isEmpty()) {
            JOptionPane.showMessageDialog(
                this, "An active member and available book are required.");
            return;
          }
          showIssueDialog(
              members, books, (Circulation.Policy) values[2]);
        });
  }

  private void showIssueDialog(
      List<Map<String, Object>> members,
      List<Map<String, Object>> books,
      Circulation.Policy policy) {
    Window owner = SwingUtilities.getWindowAncestor(this);
    JDialog dialog = new JDialog(owner, "Issue physical book", Dialog.ModalityType.APPLICATION_MODAL);
    JComboBox<String> member = new JComboBox<>(
        members.stream().map(r -> Store.str(r, "username")).toArray(String[]::new));
    JComboBox<String> book = new JComboBox<>(
        books.stream().map(r -> Store.str(r, "title")).toArray(String[]::new));
    member.setPreferredSize(new Dimension(420, 38));
    book.setPreferredSize(new Dimension(420, 38));
    LoanDateChooser dates = new LoanDateChooser();
    dates.setPolicy(policy);

    Ui.Card content = new Ui.Card(new BorderLayout(0, 15));
    content.add(Ui.title("Issue physical book", 22), BorderLayout.NORTH);
    JPanel fields = new JPanel(new GridBagLayout());
    fields.setOpaque(false);
    addIssueField(fields, 0, "Member", member);
    addIssueField(fields, 1, "Book", book);
    GridBagConstraints dateConstraints = new GridBagConstraints();
    dateConstraints.gridx = 0;
    dateConstraints.gridy = 2;
    dateConstraints.gridwidth = 2;
    dateConstraints.weightx = 1;
    dateConstraints.fill = GridBagConstraints.HORIZONTAL;
    dateConstraints.insets = new Insets(12, 0, 0, 0);
    fields.add(dates, dateConstraints);
    content.add(fields, BorderLayout.CENTER);

    JButton cancel = new JButton("Cancel"), issue = new JButton("Confirm issuance");
    Ui.styleSecondary(cancel);
    Ui.stylePrimary(issue);
    issue.setEnabled(dates.isSelectionValid());
    dates.addSelectionListener(() -> issue.setEnabled(dates.isSelectionValid()));
    cancel.addActionListener(e -> dialog.dispose());
    issue.addActionListener(e -> {
      LocalDate due;
      try {
        due = dates.selectedDate();
      } catch (Exception invalid) {
        Ui.error(dialog, invalid);
        return;
      }
      String selectedMember = (String) member.getSelectedItem();
      int bookId = Store.num(books.get(book.getSelectedIndex()), "id");
      dialog.dispose();
      Ui.work(
          this,
          () -> {
            Circulation.issue(user, selectedMember, bookId, due);
            return true;
          },
          v -> refresh());
    });
    JPanel buttons = Ui.panel(new GridLayout(1, 2, 10, 0));
    buttons.add(cancel);
    buttons.add(issue);
    content.add(buttons, BorderLayout.SOUTH);
    dialog.setContentPane(new JScrollPane(content));
    dialog.getRootPane().setDefaultButton(issue);
    BorrowManager.fitPackedDialog(dialog, owner, new Dimension(540, 500));
    dialog.setVisible(true);
  }

  private static void addIssueField(JPanel panel, int row, String caption, JComponent field) {
    GridBagConstraints label = new GridBagConstraints();
    label.gridx = 0;
    label.gridy = row;
    label.anchor = GridBagConstraints.WEST;
    label.insets = new Insets(row == 0 ? 0 : 10, 0, 0, 14);
    panel.add(Ui.muted(caption), label);
    GridBagConstraints value = new GridBagConstraints();
    value.gridx = 1;
    value.gridy = row;
    value.weightx = 1;
    value.fill = GridBagConstraints.HORIZONTAL;
    value.insets = new Insets(row == 0 ? 0 : 10, 0, 0, 0);
    panel.add(field, value);
  }

  private void receipt() {
    var r = selected();
    if (r == null) return;
    JTextArea text =
        new JTextArea(
            "LIBRARY / ONE\nBorrowing receipt\n\n"
                + r.entrySet().stream()
                    .map(e -> e.getKey().replace('_', ' ') + ": " + e.getValue())
                    .collect(java.util.stream.Collectors.joining("\n")),
            15,
            50);
    text.setEditable(false);
    if (JOptionPane.showOptionDialog(
            this,
            Ui.scroll(text),
            "Receipt",
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.PLAIN_MESSAGE,
            null,
            new String[] {"Save receipt", "Close"},
            "Close")
        == 0) {
      JFileChooser chooser = new JFileChooser();
      chooser.setSelectedFile(new java.io.File("Receipt_" + Store.num(r, "id") + ".txt"));
      if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
        var path = chooser.getSelectedFile().toPath();
        if (java.nio.file.Files.exists(path)
            && !Ui.confirm(this, "Replace receipt?", "A file with this name already exists. Replace it?", "Keep existing", "Replace file")) return;
        Ui.work(
            this,
            () -> {
              java.nio.file.Files.writeString(path, text.getText());
              return true;
            },
            v -> {});
      }
    }
  }
}
