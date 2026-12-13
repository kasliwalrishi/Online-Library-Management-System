package library;

import com.github.lgooddatepicker.components.CalendarPanel;
import com.github.lgooddatepicker.components.DatePicker;
import java.awt.Container;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.concurrent.Callable;
import javax.swing.*;

public final class DatePolicyTest {
  private static <T> T edt(Callable<T> task) throws Exception {
    java.util.concurrent.FutureTask<T> future = new java.util.concurrent.FutureTask<>(task);
    SwingUtilities.invokeAndWait(future);
    return future.get();
  }

  private static void check(boolean condition, String message) {
    if (!condition) throw new AssertionError(message);
  }

  public static void main(String[] args) throws Exception {
    LocalDate today = LocalDate.now();
    edt(() -> {
      Theme.install();
      DatePicker lightPicker = BorrowManager.createDatePicker(14);
      check(lightPicker.getSettings().isDateAllowed(today), "Today should be selectable");
      check(!lightPicker.getSettings().isDateAllowed(today.minusDays(1)), "Past date should be disabled");
      check(!lightPicker.getSettings().isDateAllowed(today.plusDays(15)), "Date after policy max should be disabled");
      for (int day = 0; day <= 14; day++) {
        LocalDate chosen = today.plusDays(day);
        check(lightPicker.getSettings().isDateAllowed(chosen), "Valid date disabled: " + chosen);
        lightPicker.setDate(chosen);
        check(chosen.equals(lightPicker.getDate()), "Calendar selection was not retained: " + chosen);
      }
      check(today.plusDays(7).equals(BorrowManager.defaultDueDate(14)), "Default date should remain editable at day 7");

      DatePicker manual = BorrowManager.createDatePicker(14);
      LocalDate manuallyEntered = today.plusDays(11);
      manual.getComponentDateTextField().setText(manuallyEntered.toString());
      check(manual.isTextFieldValid(), "ISO manual date entry should be accepted");
      check(manuallyEntered.equals(manual.getDate()), "Manual date entry did not update the selected date");
      manual.getComponentDateTextField().setText("not-a-date");
      check(!manual.isTextFieldValid(), "Invalid manual entry should be rejected");
      manual.getComponentDateTextField().setText(today.minusDays(1).toString());
      check(!manual.isTextFieldValid(), "Past manual entry should be rejected");

      CalendarPanel calendar = new CalendarPanel();
      YearMonth first = calendar.getDisplayedYearMonth();
      calendar.getNextMonthButton().doClick();
      check(first.plusMonths(1).equals(calendar.getDisplayedYearMonth()), "Calendar month navigation failed");
      calendar.getPreviousMonthButton().doClick();
      calendar.getNextYearButton().doClick();
      check(first.plusYears(1).equals(calendar.getDisplayedYearMonth()), "Calendar year navigation failed");
      calendar.getPreviousYearButton().doClick();
      LocalDate calendarChoice = today.plusDays(5);
      calendar.setDisplayedYearMonth(YearMonth.from(calendarChoice));
      calendar.setSelectedDate(calendarChoice);
      check(calendarChoice.equals(calendar.getSelectedDate()), "Calendar selection was not retained");

      LoanDateChooser chooser = new LoanDateChooser();
      chooser.setPolicy(new Circulation.Policy(3, 7, 2, new BigDecimal("1.25")));
      var quick = java.util.Arrays.stream(chooser.getComponents())
          .filter(Container.class::isInstance)
          .map(Container.class::cast)
          .flatMap(container -> java.util.Arrays.stream(container.getComponents()))
          .filter(JToggleButton.class::isInstance)
          .map(JToggleButton.class::cast)
          .toList();
      check(quick.size() == 3, "Expected 3, 7 and 14 day quick choices");
      check(quick.get(0).isEnabled() && quick.get(1).isEnabled(), "Valid quick choices should be enabled");
      check(!quick.get(2).isEnabled(), "Choice beyond current policy should be disabled");
      quick.get(0).doClick();
      check(today.plusDays(3).equals(chooser.selectedDate()), "Quick selection did not update the return date");
      check(chooser.isSelectionValid(), "Valid quick selection should pass UI validation");
      chooser.setPolicy(new Circulation.Policy(3, 14, 2, new BigDecimal("0.00")));
      check(quick.get(2).isEnabled(), "Quick choices should follow the updated policy");
      check(chooser.selectedDate().equals(today.plusDays(7)), "Policy update should refresh the editable default date");
      check(chooser.isSelectionValid(), "Updated policy range should remain valid");

      Circulation.Policy policy = new Circulation.Policy(3, 14, 2, new BigDecimal("1.25"));
      Circulation.validateDueDate(today, policy, today);
      Circulation.validateDueDate(today.plusDays(14), policy, today);
      rejects(() -> Circulation.validateDueDate(today.minusDays(1), policy, today), "Service accepted a past date");
      rejects(() -> Circulation.validateDueDate(today.plusDays(15), policy, today), "Service accepted a date after the policy limit");
      rejects(() -> Circulation.validateDueDate(null, policy, today), "Service accepted an empty date");

      Theme.dark();
      DatePicker darkPicker = BorrowManager.createDatePicker(14);
      var selectedArea = com.github.lgooddatepicker.components.DatePickerSettings.DateArea.CalendarBackgroundSelectedDate;
      var borderArea = com.github.lgooddatepicker.components.DatePickerSettings.DateArea.CalendarBorderSelectedDate;
      check(darkPicker.getSettings().getColor(selectedArea).equals(Ui.PURPLE)
          && darkPicker.getSettings().getColor(borderArea).equals(Ui.PURPLE),
          "Dark calendar did not use the purple selected-date accent");
      Theme.install();
      DatePicker restored = BorrowManager.createDatePicker(14);
      check(!restored.getSettings().getColor(selectedArea).equals(UIManager.getColor("Panel.background"))
          && restored.getSettings().getColor(borderArea).equals(Ui.PURPLE),
          "Light calendar did not use the purple selected-date accent");
      return null;
    });
    System.out.println("PASS date bounds, manual entry, month/year navigation, quick choices, policy changes, both themes, and service validation");
  }

  private static void rejects(Checked task, String message) throws Exception {
    try {
      task.run();
    } catch (java.sql.SQLException expected) {
      return;
    }
    throw new AssertionError(message);
  }

  @FunctionalInterface private interface Checked { void run() throws Exception; }
}
