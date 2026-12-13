package library;

import java.awt.*;
import java.math.BigDecimal;
import java.sql.*;
import javax.swing.*;

final class PolicyPanel extends JPanel {
  PolicyPanel(String actor) {
    super(new BorderLayout());
    setOpaque(false);
    JSpinner limit = new JSpinner(new SpinnerNumberModel(3, 1, 100, 1)),
        days = new JSpinner(new SpinnerNumberModel(14, 1, 365, 1)),
        renew = new JSpinner(new SpinnerNumberModel(2, 0, 20, 1));
    JTextField fee = new JTextField("1.00");
    Ui.Card card = new Ui.Card(new BorderLayout(0, 18));
    card.add(Ui.title("Borrowing policies", 25), BorderLayout.NORTH);
    card.add(
        Ui.form(
            "Maximum active physical loans",
            limit,
            "Maximum borrowing period (days)",
            days,
            "Renewals allowed (+7 days each)",
            renew,
            "Daily late fee (library currency units)",
            fee));
    card.add(
        Ui.button(
            "Save policy",
            () -> {
              BigDecimal rate;
              try {
                rate =
                    new BigDecimal(fee.getText()).setScale(2, java.math.RoundingMode.UNNECESSARY);
                if (rate.signum() < 0 || rate.compareTo(new BigDecimal("9999")) > 0)
                  throw new Exception();
              } catch (Exception e) {
                Ui.error(
                    this, new Exception("Enter a fee from 0 to 9999 with at most two decimals."));
                return;
              }
              Ui.work(
                  this,
                  () -> {
                    try (Connection c = DatabaseManager.getConnection()) {
                      Store.require(c, actor, true);
                      Store.update(
                          c,
                          "UPDATE library_policy SET"
                              + " borrow_limit=?,loan_days=?,renewal_limit=?,daily_fee=? WHERE"
                              + " id=1",
                          limit.getValue(),
                          days.getValue(),
                          renew.getValue(),
                          rate);
                      Store.audit(c, actor, "Update policy", "Borrowing limits and fees");
                      return true;
                    }
                  },
                  v ->
                      JOptionPane.showMessageDialog(
                          this, "Policy saved. Existing loans retain their original fee rate."));
            }),
        BorderLayout.SOUTH);
    add(card, BorderLayout.NORTH);
    Ui.work(
        this,
        Circulation::policy,
        p -> {
          limit.setValue(p.limit());
          days.setValue(p.days());
          renew.setValue(p.renewals());
          fee.setText(p.fee().toPlainString());
        });
  }
}
