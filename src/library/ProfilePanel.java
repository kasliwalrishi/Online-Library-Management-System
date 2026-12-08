package library;

import java.awt.*;
import java.sql.*;
import java.util.*;
import javax.swing.*;

final class ProfilePanel extends JPanel {
  private final String username;
  private final JSpinner goal = new JSpinner(new SpinnerNumberModel(12, 1, 1000, 1));
  private final JLabel identity = Ui.muted(""), stats = Ui.muted("");
  private final JTextField name = new JTextField(),
      email = new JTextField(),
      contact = new JTextField();

  ProfilePanel(String username) {
    super(new BorderLayout());
    this.username = username;
    setOpaque(false);
    Ui.Card card = new Ui.Card(new BorderLayout(0, 22));
    card.add(Ui.title("Your profile", 26), BorderLayout.NORTH);
    JPanel fields =
        Ui.form(
            "Full name",
            name,
            "Email",
            email,
            "Contact",
            contact,
            "Annual reading goal (books)",
            goal,
            identity,
            stats);
    card.add(fields);
    JPanel actions = Ui.panel(new FlowLayout(FlowLayout.LEFT));
    actions.add(Ui.button("Save details", this::save));
    actions.add(Ui.button("Change password", this::password));
    card.add(actions, BorderLayout.SOUTH);
    JPanel holder = Ui.panel(new BorderLayout());
    holder.add(card, BorderLayout.NORTH);
    add(holder);
    Ui.work(
        this,
        () ->
            Store.query(
                "SELECT u.*,(SELECT COUNT(*) FROM digital_reading_progress p WHERE p.user_id=u.id"
                    + " AND p.completed=TRUE AND YEAR(p.updated_at)=YEAR(CURDATE())) AS"
                    + " completed,(SELECT COALESCE(SUM(seconds_read),0) FROM reading_sessions s"
                    + " WHERE s.user_id=u.id) AS seconds FROM users u WHERE username=?",
                username),
        rows -> {
          if (!rows.isEmpty()) {
            var r = rows.get(0);
            goal.setValue(Store.num(r, "reading_goal"));
            identity.setText(
                "ID "
                    + Store.num(r, "id")
                    + " | "
                    + username
                    + " | "
                    + (Store.bool(r, "is_admin") ? "Admin" : "Member")
                    + " | Joined "
                    + Store.str(r, "joined_at"));
            stats.setText(
                Store.num(r, "completed")
                    + " / "
                    + Store.num(r, "reading_goal")
                    + " books completed this year | "
                    + Store.num(r, "seconds") / 60
                    + " minutes read");
            name.setText(Store.str(rows.get(0), "full_name"));
            email.setText(Store.str(rows.get(0), "email"));
            contact.setText(Store.str(rows.get(0), "contact"));
          }
        });
  }

  private void save() {
    String n = name.getText().trim(), e = email.getText().trim(), co = contact.getText().trim();
    if (!e.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+") || n.length() > 255 || co.length() > 80) {
      Ui.error(this, new Exception("Enter a valid email and profile details."));
      return;
    }
    int target = (int) goal.getValue();
    Ui.work(
        this,
        () -> {
          try (Connection c = DatabaseManager.getConnection()) {
            var u = Store.require(c, username, false);
            Store.update(
                c,
                "UPDATE users SET full_name=?,email=?,contact=?,reading_goal=? WHERE id=?",
                n,
                e,
                co,
                target,
                u.id());
            return true;
          }
        },
        v -> JOptionPane.showMessageDialog(this, "Profile saved."));
  }

  private void password() {
    JPasswordField current = new JPasswordField(),
        next = new JPasswordField(),
        confirm = new JPasswordField();
    if (JOptionPane.showConfirmDialog(
            this,
            Ui.form(
                "Current password",
                current,
                "New password (8+ characters)",
                next,
                "Confirm password",
                confirm),
            "Change password",
            JOptionPane.OK_CANCEL_OPTION)
        != JOptionPane.OK_OPTION) return;
    String old = new String(current.getPassword()), value = new String(next.getPassword());
    if (value.length() < 8
        || value.equals(old)
        || !value.equals(new String(confirm.getPassword()))) {
      Ui.error(
          this,
          new Exception(
              "Choose a different password of at least eight characters and confirm it."));
      return;
    }
    Ui.work(
        this,
        () -> {
          try (Connection c = DatabaseManager.getConnection()) {
            var u = Store.require(c, username, false);
            var r = Store.rows(c, "SELECT password FROM users WHERE id=?", u.id()).get(0);
            String stored = Store.str(r, "password");
            if (!Passwords.verify(old, stored))
              throw new SQLException("Current password is incorrect.");
            if (Store.update(
                    c,
                    "UPDATE users SET password=?,must_change_password=FALSE WHERE id=? AND BINARY"
                        + " password=BINARY ?",
                    Passwords.hash(value),
                    u.id(),
                    stored)
                != 1) throw new SQLException("Account changed. Try again.");
            return true;
          }
        },
        v -> JOptionPane.showMessageDialog(this, "Password changed."));
  }
}
