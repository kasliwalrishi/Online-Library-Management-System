package library;

import com.github.lgooddatepicker.components.*;
import java.awt.*;
import java.time.LocalDate;
import javax.swing.*;

public final class BorrowManager extends JFrame {
  private final DatePicker date = createDatePicker();
  private final JButton borrow = new JButton("Confirm borrowing");

  public BorrowManager(String username, int bookId, String title, String author) {
    super("Borrow a physical copy");
    setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    setSize(510, 340);
    setLocationRelativeTo(null);
    Ui.Card body = new Ui.Card(new BorderLayout(0, 18));
    body.add(Ui.title("Borrow a physical copy", 23), BorderLayout.NORTH);
    body.add(Ui.form("Title", new JLabel(title), "Author", new JLabel(author), "Return by", date));
    body.add(borrow, BorderLayout.SOUTH);
    setContentPane(body);
    borrow.setEnabled(false);
    Ui.work(
        this,
        Circulation::policy,
        p -> {
          date.getSettings()
              .setDateRangeLimits(LocalDate.now(), LocalDate.now().plusDays(p.days()));
          date.setDate(LocalDate.now().plusDays(p.days()));
          borrow.setEnabled(true);
        });
    borrow.addActionListener(
        e -> {
          borrow.setEnabled(false);
          LocalDate chosen = date.getDate();
          new SwingWorker<Void, Void>() {
            protected Void doInBackground() throws Exception {
              Circulation.borrow(username, bookId, chosen);
              return null;
            }

            protected void done() {
              borrow.setEnabled(true);
              try {
                get();
                JOptionPane.showMessageDialog(BorrowManager.this, "Book borrowed. Due " + chosen);
                dispose();
              } catch (Exception ex) {
                Ui.error(BorrowManager.this, ex);
              }
            }
          }.execute();
        });
    setVisible(true);
  }

  static DatePicker createDatePicker() {
    DatePickerSettings s = new DatePickerSettings();
    s.setAllowEmptyDates(false);
    DatePicker d = new DatePicker(s);
    s.setDateRangeLimits(LocalDate.now(), null);
    return d;
  }
}
