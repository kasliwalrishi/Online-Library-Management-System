package library;

import java.awt.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.table.*;

final class AdminPanel extends JPanel {
  private final String user, mode;
  private final JTable table = new JTable();
  private final TablePage paged = new TablePage(table);
  private List<Map<String, Object>> rows = List.of();
  private final JComboBox<String> report =
      new JComboBox<>(new String[] {"Audit log", "Physical loans", "Digital sessions"});

  AdminPanel(String user, String mode) {
    super(new BorderLayout(0, 16));
    this.user = user;
    this.mode = mode;
    setOpaque(false);
    JPanel head = Ui.panel(new BorderLayout());
    head.add(Ui.title(mode.equals("Content") ? "Digital content" : mode, 24));
    head.add(Ui.button("Refresh", this::refresh), BorderLayout.EAST);
    add(head, BorderLayout.NORTH);
    table.setRowHeight(36);
    table.setAutoCreateRowSorter(true);
    table.setFillsViewportHeight(true);
    table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
    Ui.Card card = new Ui.Card(new BorderLayout());
    card.add(paged);
    add(card);
    JPanel actions = Ui.panel(new FlowLayout(FlowLayout.LEFT, 8, 8));
    if (mode.equals("Members")) {
      actions.add(Ui.button("Add member", () -> member(null)));
      actions.add(
          Ui.button(
              "Edit member",
              () -> {
                var r = selected();
                if (r != null) member(r);
              }));
      actions.add(Ui.button("Activate / deactivate", this::toggleMember));
      actions.add(Ui.button("Reset password", this::resetPassword));
    } else if (mode.equals("Content")) {
      actions.add(Ui.button("Upload ebook", this::upload));
      actions.add(Ui.button("Edit metadata", this::editAsset));
      actions.add(Ui.button("Activate / deactivate", this::toggleAsset));
      actions.add(
          Ui.button(
              "Read",
              () -> {
                var r = selected();
                if (r != null) EbookReader.open(this, user, ReadingStore.map(r));
              }));
    } else {
      actions.add(report);
      report.addActionListener(e -> refresh());
      actions.add(Ui.button("Backup data", () -> backup(false)));
      actions.add(Ui.button("Restore missing records", () -> backup(true)));
    }
    actions.add(Ui.button("Export CSV", () -> export(false)));
    actions.add(Ui.button("Export PDF", () -> export(true)));
    add(actions, BorderLayout.SOUTH);
    refresh();
  }

  void refresh() {
    String selected = Objects.toString(report.getSelectedItem());
    Ui.work(
        this,
        () -> {
          try (Connection c = DatabaseManager.getConnection()) {
            Store.require(c, user, true);
            return Store.rows(
                c,
                mode.equals("Members")
                    ? "SELECT id,username,full_name,email,contact,is_admin,active FROM users ORDER"
                          + " BY username"
                    : mode.equals("Content")
                        ? "SELECT * FROM digital_assets ORDER BY id DESC"
                        : selected.equals("Physical loans")
                            ? "SELECT"
                                  + " br.*,u.username,b.title,GREATEST(0," + Store.overdueDays(c,"CASE WHEN status='returned' THEN COALESCE(returned_at,return_date) ELSE CURRENT_DATE END","return_date") + ")*fee_rate"
                                  + " AS late_fee FROM borrowings br JOIN users u ON"
                                  + " u.id=br.user_id JOIN books b ON b.id=br.book_id ORDER BY"
                                  + " br.id DESC"
                            : selected.equals("Digital sessions")
                                ? "SELECT s.id,u.username,a.title,s.started_at,s.seconds_read FROM"
                                      + " reading_sessions s JOIN users u ON u.id=s.user_id JOIN"
                                      + " digital_assets a ON a.id=s.asset_id ORDER BY s.started_at"
                                      + " DESC"
                                : "SELECT * FROM audit_log ORDER BY id DESC LIMIT 2000");
          }
        },
        data -> {
          rows = data;
          DefaultTableModel m =
              new DefaultTableModel() {
                public boolean isCellEditable(int r, int c) {
                  return false;
                }
              };
          if (!rows.isEmpty()) {
            var columns = new ArrayList<>(rows.get(0).keySet());
            if (mode.equals("Content")) {
              columns.remove("external_id");
              columns.remove("text_url");
            }
            for (String key : columns) m.addColumn(key.replace('_', ' '));
            for (var r : rows) {
              Object[] values = new Object[columns.size()];
              for (int i = 0; i < values.length; i++) {
                String key = columns.get(i);
                values[i] =
                    key.equals("active")
                        ? (Store.bool(r, key) ? "Active" : "Inactive")
                        : key.equals("is_admin")
                            ? (Store.bool(r, key) ? "Admin" : "Member")
                            : r.get(key);
              }
              m.addRow(values);
            }
          }
          paged.model(m);
        });
  }

  private Map<String, Object> selected() {
    int row = table.getSelectedRow();
    if (row < 0) {
      JOptionPane.showMessageDialog(this, "Select a record.");
      return null;
    }
    return rows.get(table.convertRowIndexToModel(row));
  }

  private void toggleMember() {
    var r = selected();
    if (r == null) return;
    Ui.work(
        this,
        () -> {
          MemberAccounts.toggle(user, Store.num(r, "id"));
          return true;
        },
        v -> refresh());
  }

  private void member(Map<String, Object> r) {
    JTextField name = new JTextField(r == null ? "" : Store.str(r, "username")),
        email = new JTextField(r == null ? "" : Store.str(r, "email")),
        full = new JTextField(r == null ? "" : Store.str(r, "full_name"));
    JPasswordField password = new JPasswordField();
    name.setEditable(r == null);
    JPanel form = Ui.form("Username", name, "Full name", full, "Email", email);
    if (r == null) {
      form.add(new JLabel("Initial password (8+ characters)"));
      form.add(password);
    }
    if (JOptionPane.showConfirmDialog(this, form, "Member account", JOptionPane.OK_CANCEL_OPTION)
        != JOptionPane.OK_OPTION) return;
    String n = name.getText().trim(),
        e = email.getText().trim(),
        pw = new String(password.getPassword());
    if (n.isBlank()
        || !e.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
        || (r == null && pw.length() < 8)) {
      Ui.error(
          this,
          new Exception("Enter a username, valid email and password of at least 8 characters."));
      return;
    }
    Ui.work(
        this,
        () -> {
          try (Connection c = DatabaseManager.getConnection()) {
            Store.require(c, user, true);
            if (r == null)
              Store.update(
                  c,
                  "INSERT INTO"
                      + " users(username,email,full_name,password,is_admin,must_change_password)"
                      + " VALUES (?,?,?,?,FALSE,TRUE)",
                  n,
                  e,
                  full.getText().trim(),
                  Passwords.hash(pw));
            else
              Store.update(
                  c,
                  "UPDATE users SET email=?,full_name=? WHERE id=?",
                  e,
                  full.getText().trim(),
                  r.get("id"));
            Store.audit(c, user, "Save member", n);
            return true;
          }
        },
        v -> refresh());
  }

  private void resetPassword() {
    var r = selected();
    if (r == null) return;
    JPasswordField field = new JPasswordField();
    if (JOptionPane.showConfirmDialog(
            this,
            Ui.form("Temporary password (8+ characters)", field),
            "Reset member password",
            JOptionPane.OK_CANCEL_OPTION)
        != JOptionPane.OK_OPTION) return;
    String pw = new String(field.getPassword());
    if (pw.length() < 8) {
      Ui.error(this, new Exception("Use at least eight characters."));
      return;
    }
    Ui.work(
        this,
        () -> {
          try (Connection c = DatabaseManager.getConnection()) {
            Store.require(c, user, true);
            if (Store.update(
                    c,
                    "UPDATE users SET password=?,must_change_password=TRUE WHERE id=? AND"
                        + " is_admin=FALSE",
                    Passwords.hash(pw),
                    r.get("id"))
                != 1) throw new SQLException("Only member passwords may be reset here.");
            Store.audit(c, user, "Reset member password", Store.str(r, "username"));
            return true;
          }
        },
        v ->
            JOptionPane.showMessageDialog(
                this, "Password reset. A change is required on next login."));
  }

  private void upload() {
    JFileChooser chooser = new JFileChooser();
    chooser.setFileFilter(
        new javax.swing.filechooser.FileNameExtensionFilter(
            "Ebooks (PDF, EPUB, HTML, TXT)", "pdf", "epub", "html", "htm", "txt"));
    if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
    Path file = chooser.getSelectedFile().toPath();
    JTextField title = new JTextField(file.getFileName().toString()),
        author = new JTextField(),
        rights = new JTextField();
    JCheckBox confirm = new JCheckBox("I am authorized to make this file available to members");
    if (JOptionPane.showConfirmDialog(
                this,
                Ui.form("Title", title, "Author", author, "License / permission", rights, confirm),
                "Upload authorized content",
                JOptionPane.OK_CANCEL_OPTION)
            != JOptionPane.OK_OPTION
        || !confirm.isSelected()) return;
    Ui.work(
        this,
        () ->
            ReadingStore.upload(
                user,
                file,
                title.getText().trim(),
                author.getText().trim(),
                rights.getText().trim()),
        a -> refresh());
  }

  private void editAsset() {
    var r = selected();
    if (r == null) return;
    JTextField title = new JTextField(Store.str(r, "title")),
        author = new JTextField(Store.str(r, "author")),
        rights = new JTextField(Store.str(r, "license_info"));
    if (JOptionPane.showConfirmDialog(
            this,
            Ui.form("Title", title, "Author", author, "License / rights", rights),
            "Edit digital title",
            JOptionPane.OK_CANCEL_OPTION)
        != JOptionPane.OK_OPTION) return;
    if (title.getText().isBlank() || rights.getText().isBlank()) {
      Ui.error(this, new Exception("Title and rights statement are required."));
      return;
    }
    Ui.work(
        this,
        () -> {
          try (Connection c = DatabaseManager.getConnection()) {
            Store.require(c, user, true);
            Store.update(
                c,
                "UPDATE digital_assets SET title=?,author=?,license_info=? WHERE id=?",
                title.getText().trim(),
                author.getText().trim(),
                rights.getText().trim(),
                r.get("id"));
            Store.audit(c, user, "Edit digital content", Store.str(r, "id"));
            return true;
          }
        },
        v -> refresh());
  }

  private void toggleAsset() {
    var r = selected();
    if (r == null) return;
    Ui.work(
        this,
        () -> {
          try (Connection c = DatabaseManager.getConnection()) {
            Store.require(c, user, true);
            Store.update(c, "UPDATE digital_assets SET active=NOT active WHERE id=?", r.get("id"));
            Store.audit(c, user, "Toggle digital content", Store.str(r, "id"));
            return true;
          }
        },
        v -> refresh());
  }

  private void export(boolean pdf) {
    if (rows.isEmpty()) {
      JOptionPane.showMessageDialog(this, "No records to export.");
      return;
    }
    JFileChooser chooser = new JFileChooser();
    chooser.setSelectedFile(new java.io.File(pdf ? "library-report.pdf" : "library-report.csv"));
    if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
    Path path = chooser.getSelectedFile().toPath();
    if (Files.exists(path)
        && !Ui.confirm(this, "Replace export?", "A file with this name already exists. Replace it?", "Keep existing", "Replace file")) return;
    var snapshot = new ArrayList<>(rows);
    Ui.work(
        this,
        () -> {
          Reports.write(snapshot, path, pdf);
          return true;
        },
        v -> JOptionPane.showMessageDialog(this, "Report exported."));
  }

  private void backup(boolean restore) {
    JFileChooser chooser;
    try {
      Path folder = AppPaths.data().resolve("backups");
      Files.createDirectories(folder);
      chooser = new JFileChooser(folder.toFile());
    } catch (java.io.IOException e) {
      Ui.error(this, e);
      return;
    }
    chooser.setSelectedFile(new java.io.File("library-backup.zip"));
    int result = restore ? chooser.showOpenDialog(this) : chooser.showSaveDialog(this);
    if (result != JFileChooser.APPROVE_OPTION) return;
    Path path = chooser.getSelectedFile().toPath();
    if (restore
        && !Ui.confirm(
            this,
            "Restore from backup?",
            "Restore missing records only. Existing IDs will not be overwritten. ZIP backups include uploaded ebooks; legacy JSON backups need their original files.",
            "Cancel",
            "Restore")) return;
    if (!restore
        && Files.exists(path)
        && !Ui.confirm(this, "Replace backup?", "A backup file with this name already exists. Replace it?", "Keep existing", "Replace file")) return;
    Ui.work(
        this,
        () -> {
          if (path.toString().toLowerCase().endsWith(".zip")) {
            if (restore) BackupArchive.restore(user, path);
            else BackupArchive.save(user, path);
          } else {
            if (restore) Backup.restore(user, path);
            else Backup.save(user, path);
          }
          return true;
        },
        v -> {
          JOptionPane.showMessageDialog(
              this,
              restore
                  ? "Missing records restored."
                  : "Backup written. Keep it private; it contains account hashes.");
          refresh();
        });
  }
}
