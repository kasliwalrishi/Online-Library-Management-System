package library;

import com.github.lgooddatepicker.components.DatePicker;
import java.awt.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** Shared return-date selector for member borrowing and admin issuance. */
final class LoanDateChooser extends JPanel {
  private static final int[] QUICK_DAYS = {3, 7, 14};
  private static final DateTimeFormatter DISPLAY =
      DateTimeFormatter.ofPattern("dd MMM uuuu", Locale.getDefault());

  private final DatePicker picker = BorrowManager.createDatePicker();
  private final JLabel duration = new JLabel("—"), deadline = new JLabel("—"), overdueFee = new JLabel("—");
  private final ButtonGroup quickGroup = new ButtonGroup();
  private final List<JToggleButton> quickButtons = new ArrayList<>();
  private final List<Runnable> selectionListeners = new ArrayList<>();
  private Circulation.Policy policy;

  LoanDateChooser() {
    super(new GridBagLayout());
    setOpaque(false);
    JLabel label = new JLabel("Choose return date");
    label.setFont(label.getFont().deriveFont(Font.BOLD));
    addRow(label, 0, 5);
    addRow(picker, 1, 9);

    JPanel quick = Ui.panel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    for (int days : QUICK_DAYS) {
      JToggleButton button = new JToggleButton(days + (days == 1 ? " day" : " days"));
      button.setFocusable(false);
      button.setFocusPainted(false);
      button.setMargin(new Insets(7, 13, 7, 13));
      button.addActionListener(e -> {
        if (policy != null && days <= policy.days()) {
          picker.setDate(LocalDate.now().plusDays(days));
          updateSummary();
          notifySelectionChanged();
        }
      });
      quickGroup.add(button);
      quickButtons.add(button);
      quick.add(button);
    }
    addRow(quick, 2, 9);
    styleQuickButtons();

    Ui.Card summary = new Ui.Card(new GridBagLayout());
    summary.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
    addSummaryRow(summary, 0, "Borrowing duration", duration);
    addSummaryRow(summary, 1, "Return deadline", deadline);
    addSummaryRow(summary, 2, "Overdue fee", overdueFee);
    addRow(summary, 3, 8);

    picker.addDateChangeListener(event -> {
      updateSummary();
      notifySelectionChanged();
    });
    picker.getComponentDateTextField().getDocument().addDocumentListener(new DocumentListener() {
      @Override public void insertUpdate(DocumentEvent event) { manualTextChanged(); }
      @Override public void removeUpdate(DocumentEvent event) { manualTextChanged(); }
      @Override public void changedUpdate(DocumentEvent event) { manualTextChanged(); }
    });
    updateSummary();
  }

  void setPolicy(Circulation.Policy policy) {
    this.policy = policy;
    BorrowManager.applyLoanWindow(picker, Math.max(0, policy.days()));
    for (int i = 0; i < QUICK_DAYS.length; i++) {
      JToggleButton button = quickButtons.get(i);
      boolean available = QUICK_DAYS[i] <= policy.days();
      button.setEnabled(available);
      button.setToolTipText(available ? "Return in " + QUICK_DAYS[i] + " days" : "The current loan policy is shorter than " + QUICK_DAYS[i] + " days");
    }
    updateSummary();
    notifySelectionChanged();
  }

  void addSelectionListener(Runnable listener) {
    selectionListeners.add(listener);
  }

  boolean isSelectionValid() {
    if (policy == null || !picker.isTextFieldValid()) return false;
    LocalDate chosen = picker.getDate();
    return chosen != null
        && picker.getSettings().isDateAllowed(chosen)
        && chosen.compareTo(LocalDate.now()) >= 0
        && chosen.compareTo(LocalDate.now().plusDays(policy.days())) <= 0;
  }

  LocalDate selectedDate() throws java.sql.SQLException {
    if (!picker.isTextFieldValid())
      throw new java.sql.SQLException("Enter a valid return date, such as 16 Dec 2026 or 2026-12-16.");
    LocalDate chosen = picker.getDate();
    if (policy == null) throw new java.sql.SQLException("The current borrowing policy is still loading.");
    Circulation.validateDueDate(chosen, policy, LocalDate.now());
    if (!picker.getSettings().isDateAllowed(chosen))
      throw new java.sql.SQLException("Choose a return date within the current loan period.");
    return chosen;
  }

  static String displayDate(LocalDate date) {
    return DISPLAY.format(date);
  }

  private void manualTextChanged() {
    SwingUtilities.invokeLater(() -> {
      updateSummary();
      notifySelectionChanged();
    });
  }

  private void updateSummary() {
    LocalDate chosen = picker.getDate();
    boolean valid = isSelectionValid();
    if (valid && chosen != null) {
      long days = ChronoUnit.DAYS.between(LocalDate.now(), chosen);
      duration.setText(days + (days == 1 ? " day" : " days"));
      deadline.setText(displayDate(chosen));
      Integer quick = Math.toIntExact(days);
      int match = -1;
      for (int i = 0; i < QUICK_DAYS.length; i++) if (QUICK_DAYS[i] == quick) match = i;
      if (match < 0) quickGroup.clearSelection();
      else quickButtons.get(match).setSelected(true);
    } else {
      duration.setText("—");
      deadline.setText("—");
      quickGroup.clearSelection();
    }
    styleQuickButtons();
    if (policy == null) overdueFee.setText("Loading policy…");
    else if (policy.fee() == null || policy.fee().signum() == 0) overdueFee.setText("No overdue fee configured");
    else overdueFee.setText(policy.fee().stripTrailingZeros().toPlainString() + " per overdue day");
    revalidate();
    repaint();
  }

  private void notifySelectionChanged() {
    for (Runnable listener : List.copyOf(selectionListeners)) listener.run();
  }

  private static void addSummaryRow(JPanel panel, int row, String caption, JLabel value) {
    GridBagConstraints left = new GridBagConstraints();
    left.gridx = 0;
    left.gridy = row;
    left.weightx = 1;
    left.fill = GridBagConstraints.HORIZONTAL;
    left.anchor = GridBagConstraints.WEST;
    left.insets = new Insets(row == 0 ? 0 : 6, 0, 0, 14);
    panel.add(Ui.muted(caption), left);
    GridBagConstraints right = new GridBagConstraints();
    right.gridx = 1;
    right.gridy = row;
    right.anchor = GridBagConstraints.EAST;
    right.insets = new Insets(row == 0 ? 0 : 6, 0, 0, 0);
    value.setFont(value.getFont().deriveFont(Font.BOLD));
    panel.add(value, right);
  }

  private void styleQuickButtons() {
    Color panel = UIManager.getColor("Panel.background");
    Color text = UIManager.getColor("Label.foreground");
    Color border = Theme.isDark() ? new Color(92, 89, 101) : new Color(218, 214, 223);
    for (JToggleButton button : quickButtons) {
      boolean selected = button.isSelected();
      button.setBackground(selected ? Ui.PURPLE : panel);
      button.setForeground(selected ? Color.WHITE : text);
      button.setBorder(BorderFactory.createCompoundBorder(
          BorderFactory.createLineBorder(selected ? Ui.PURPLE : border, 1, true),
          BorderFactory.createEmptyBorder(5, 11, 5, 11)));
      button.setOpaque(true);
    }
  }

  private void addRow(Component component, int row, int bottom) {
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 0;
    c.gridy = row;
    c.weightx = 1;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.anchor = GridBagConstraints.WEST;
    c.insets = new Insets(row == 0 ? 0 : 0, 0, bottom, 0);
    add(component, c);
  }
}
