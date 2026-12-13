package library;

import com.github.lgooddatepicker.components.CalendarPanel;
import com.github.lgooddatepicker.components.DatePicker;
import java.awt.*;
import java.awt.event.MouseListener;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.YearMonth;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.table.TableModel;

/** End-to-end Admin creation and Member borrow/return flow on an isolated H2 database. */
public final class StandaloneWorkflowUiTest {
  private static int checks;

  private static <T> T edt(Callable<T> task) throws Exception {
    FutureTask<T> future = new FutureTask<>(task);
    SwingUtilities.invokeAndWait(future);
    return future.get();
  }

  private static Object field(Object object, String name) throws Exception {
    Field f = object.getClass().getDeclaredField(name);
    f.setAccessible(true);
    return f.get(object);
  }

  private static void check(boolean condition, String message) {
    if (!condition) throw new AssertionError(message);
    checks++;
  }

  private static void capture(Window window, Path destination) throws Exception {
    Files.createDirectories(destination.getParent());
    BufferedImage image = edt(() -> {
      if (!(window instanceof RootPaneContainer root)) throw new AssertionError("Expected a Swing root window");
      window.validate();
      Container content = root.getContentPane();
      content.validate();
      Dimension size = content.getSize();
      BufferedImage captured = new BufferedImage(size.width, size.height, BufferedImage.TYPE_INT_RGB);
      Graphics2D graphics = captured.createGraphics();
      content.paintAll(graphics);
      graphics.dispose();
      return captured;
    });
    ImageIO.write(image, "png", destination.toFile());
  }

  private static void clickComponent(Component component) throws Exception {
    edt(() -> {
      long when = System.currentTimeMillis();
      int x = Math.max(1, component.getWidth() / 2), y = Math.max(1, component.getHeight() / 2);
      MouseEvent pressed = new MouseEvent(
          component,
          MouseEvent.MOUSE_PRESSED,
          when,
          MouseEvent.BUTTON1_DOWN_MASK,
          x,
          y,
          1,
          false,
          MouseEvent.BUTTON1);
      for (MouseListener listener : component.getMouseListeners()) listener.mousePressed(pressed);
      MouseEvent released = new MouseEvent(
          component,
          MouseEvent.MOUSE_RELEASED,
          when + 1,
          0,
          x,
          y,
          1,
          false,
          MouseEvent.BUTTON1);
      for (MouseListener listener : component.getMouseListeners()) listener.mouseReleased(released);
      return null;
    });
  }

  private static void typeIsoDate(JTextField field, LocalDate date) throws Exception {
    edt(() -> { field.setText(date.toString()); field.postActionEvent(); return null; });
  }

  private static void verifyDatePickerUi(BorrowManager dialog, LocalDate calendarDate, String screenshotName) throws Exception {
    DatePicker picker = find(dialog, DatePicker.class, null);
    if (picker == null) throw new AssertionError("Return date picker missing");
    JButton calendarButton = picker.getComponentToggleCalendarButton();
    check(calendarButton.isShowing() && calendarButton.getWidth() >= 28, "Calendar icon button is clipped");
    check(calendarDate.equals(LocalDate.now().plusDays(7)) || calendarDate.isAfter(LocalDate.now()), "Unexpected calendar test date");

    edt(() -> { picker.openPopup(); return null; });
    waitFor(picker::isPopupOpen, "calendar popup opening");
    CalendarPanel calendar = (CalendarPanel) field(picker, "calendarPanel");
    if (calendar == null) throw new AssertionError("Calendar popup did not attach its calendar panel");
    Window popup = SwingUtilities.getWindowAncestor(calendar);
    if (popup == null || !popup.isShowing()) throw new AssertionError("Calendar popup window is not visible");
    Rectangle area = popup.getGraphicsConfiguration().getBounds();
    Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(popup.getGraphicsConfiguration());
    area.x += insets.left;
    area.y += insets.top;
    area.width -= insets.left + insets.right;
    area.height -= insets.top + insets.bottom;
    check(area.contains(popup.getBounds()), "Calendar popup is outside the usable screen area: " + popup.getBounds());
    capture(popup, Path.of("screenshots-verification", screenshotName));

    YearMonth shown = edt(calendar::getDisplayedYearMonth);
    edt(() -> { calendar.getNextMonthButton().doClick(); return null; });
    check(shown.plusMonths(1).equals(edt(calendar::getDisplayedYearMonth)), "Next-month navigation failed");
    edt(() -> { calendar.getPreviousMonthButton().doClick(); return null; });
    check(shown.equals(edt(calendar::getDisplayedYearMonth)), "Previous-month navigation failed");
    edt(() -> { calendar.getNextYearButton().doClick(); return null; });
    check(shown.plusYears(1).equals(edt(calendar::getDisplayedYearMonth)), "Next-year navigation failed");
    edt(() -> { calendar.getPreviousYearButton().doClick(); return null; });
    check(shown.equals(edt(calendar::getDisplayedYearMonth)), "Previous-year navigation failed");

    edt(() -> { calendar.setDisplayedYearMonth(YearMonth.from(calendarDate)); return null; });
    @SuppressWarnings("unchecked")
    ArrayList<JLabel> dateLabels = (ArrayList<JLabel>) field(calendar, "dateLabels");
    LocalDate monthStart = calendarDate.withDayOfMonth(1);
    int offset = Math.floorMod(
        monthStart.getDayOfWeek().getValue()
            - calendar.getSettings().getFirstDayOfWeekDisplayedOnCalendar().getValue(),
        7);
    int index = offset + calendarDate.getDayOfMonth() - 1;
    JLabel day = dateLabels.get(index);
    if (!Integer.toString(calendarDate.getDayOfMonth()).equals(day.getText()))
      throw new AssertionError("Could not locate calendar date label for " + calendarDate);
    clickComponent(day);
    waitFor(() -> calendarDate.equals(picker.getDate()) && !picker.isPopupOpen(), "calendar date selection");
    check(picker.getSettings().isDateAllowed(calendarDate), "Calendar selected a date outside the policy range");

    Dimension packed = edt(dialog::getSize);
    edt(() -> { dialog.setSize(dialog.getMinimumSize()); dialog.validate(); return null; });
    check(calendarButton.isShowing() && picker.getComponentDateTextField().getWidth() >= 180,
        "Date field or calendar icon clipped at the dialog minimum size");
    edt(() -> { picker.openPopup(); return null; });
    waitFor(picker::isPopupOpen, "calendar popup after dialog resize");
    Window resizedPopup = SwingUtilities.getWindowAncestor((CalendarPanel) field(picker, "calendarPanel"));
    Rectangle resizedArea = resizedPopup.getGraphicsConfiguration().getBounds();
    Insets resizedInsets = Toolkit.getDefaultToolkit().getScreenInsets(resizedPopup.getGraphicsConfiguration());
    resizedArea.x += resizedInsets.left;
    resizedArea.y += resizedInsets.top;
    resizedArea.width -= resizedInsets.left + resizedInsets.right;
    resizedArea.height -= resizedInsets.top + resizedInsets.bottom;
    check(resizedArea.contains(resizedPopup.getBounds()), "Calendar popup moved outside the screen after resizing");
    edt(() -> { picker.closePopup(); dialog.setSize(packed); dialog.validate(); return null; });
  }

  private static <T extends Component> T find(Container root, Class<T> type, String text) {
    for (Component c : root.getComponents()) {
      if (type.isInstance(c)) {
        String value = c instanceof AbstractButton b ? b.getText() : c instanceof JLabel l ? l.getText() : "";
        if (text == null || Objects.toString(value, "").contains(text)) return type.cast(c);
      }
      if (c instanceof Container child) {
        T found = find(child, type, text);
        if (found != null) return found;
      }
    }
    return null;
  }

  private static JButton button(Container root, String text) {
    JButton found = find(root, JButton.class, text);
    if (found == null) throw new AssertionError("Button not found: " + text);
    return found;
  }

  private static boolean containsText(Container root, String text) {
    for (Component c : root.getComponents()) {
      if (c instanceof JLabel label && Objects.toString(label.getText(), "").contains(text)) return true;
      if (c instanceof Container child && containsText(child, text)) return true;
    }
    return false;
  }

  private static Container card(Container root, String title, String action) {
    for (Component c : root.getComponents()) {
      if (c instanceof Container child) {
        Container found = card(child, title, action);
        if (found != null) return found;
      }
    }
    return containsText(root, title) && find(root, JButton.class, action) != null ? root : null;
  }

  private static void waitFor(Callable<Boolean> predicate, String description) throws Exception {
    for (int i = 0; i < 200; i++) {
      if (edt(predicate)) return;
      Thread.sleep(50);
    }
    throw new AssertionError("Timed out waiting for " + description);
  }

  private static java.util.List<JTextField> fields(Container root) {
    java.util.List<JTextField> result = new ArrayList<>();
    collectFields(root, result);
    return result;
  }

  private static void collectFields(Container root, java.util.List<JTextField> result) {
    for (Component c : root.getComponents()) {
      if (c instanceof JTextField text) result.add(text);
      else if (c instanceof Container child) collectFields(child, result);
    }
  }

  private static void collectAreas(Container root, java.util.List<JTextArea> result) {
    for (Component c : root.getComponents()) {
      if (c instanceof JTextArea text) result.add(text);
      else if (c instanceof Container child) collectAreas(child, result);
    }
  }

  private static void checkDialogLayout(JDialog dialog) {
    dialog.validate();
    Rectangle usable = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
    check(dialog.getWidth() <= usable.width && dialog.getHeight() <= usable.height, "Dialog exceeds available screen: " + dialog.getTitle());
    for (Component c : all(dialog)) {
      if (c instanceof JLabel label && label.isShowing() && !Objects.toString(label.getText(), "").startsWith("<html>"))
        check(label.getPreferredSize().width <= label.getWidth() + 8, "Clipped dialog label: " + label.getText());
    }
  }

  private static java.util.List<Component> all(Container root) {
    java.util.List<Component> result = new ArrayList<>();
    for (Component c : root.getComponents()) {
      result.add(c);
      if (c instanceof Container child) result.addAll(all(child));
    }
    return result;
  }

  private static void dialog(String title, Consumer<JDialog> fill, Runnable trigger) throws Exception {
    AtomicReference<Throwable> failure = new AtomicReference<>();
    edt(() -> {
      int[] attempts = {0};
      javax.swing.Timer timer = new javax.swing.Timer(50, null);
      timer.addActionListener(e -> {
        for (Window w : Window.getWindows())
          if (w instanceof JDialog d && d.isShowing() && title.equals(d.getTitle())) {
            try {
              checkDialogLayout(d);
              fill.accept(d);
              JButton accept = find(d, JButton.class, "OK");
              if (accept == null) accept = button(d, "Set password");
              accept.doClick();
            } catch (Throwable ex) { failure.set(ex); d.dispose(); }
            timer.stop();
            return;
          }
        if (++attempts[0] > 200) {
          failure.set(new AssertionError("Dialog did not open: " + title));
          timer.stop();
        }
      });
      timer.start();
      trigger.run();
      return null;
    });
    if (failure.get() != null) throw new AssertionError(failure.get());
  }

  private static void dismissMessage(String text, Runnable trigger) throws Exception {
    AtomicReference<Throwable> failure = new AtomicReference<>();
    edt(() -> {
      int[] attempts = {0};
      javax.swing.Timer timer = new javax.swing.Timer(50, null);
      timer.addActionListener(e -> {
        for (Window w : Window.getWindows())
          if (w instanceof JDialog d && d.isShowing() && containsText(d, text)) {
            try { button(d, "OK").doClick(); }
            catch (Throwable ex) { failure.set(ex); }
            timer.stop();
            return;
          }
        if (++attempts[0] > 200) {
          failure.set(new AssertionError("Message dialog did not appear: " + text));
          timer.stop();
        }
      });
      timer.start();
      trigger.run();
      return null;
    });
    if (failure.get() != null) throw new AssertionError(failure.get());
  }

  private static void addPhysicalBook(ModernDashboard admin, String title) throws Exception {
    edt(() -> { admin.showPage("Physical Library"); return null; });
    waitFor(() -> find(admin, JButton.class, "Add book") != null, "Admin physical catalog");
    dialog("Add physical book", d -> {
      var input = fields(d);
      input.get(0).setText(title);
      input.get(1).setText("Library QA Author");
      input.get(2).setText("QA");
      input.get(3).setText("");
      @SuppressWarnings("unchecked") JSpinner copies = find(d, JSpinner.class, null);
      copies.setValue(2);
      java.util.List<JTextArea> descriptions = new ArrayList<>();
      collectAreas(d, descriptions);
      descriptions.get(0).setText("Isolated UI workflow fixture.");
    }, () -> button(admin, "Add book").doClick());
  }

  private static String addMember(ModernDashboard admin) throws Exception {
    String username = "qa_ui_" + Long.toString(System.currentTimeMillis(), 36);
    edt(() -> { admin.showPage("Members"); return null; });
    waitFor(() -> find(admin, JButton.class, "Add member") != null, "Admin member page");
    dialog("Member account", d -> {
      var input = fields(d);
      input.get(0).setText(username);
      input.get(1).setText("Workflow QA member");
      input.get(2).setText(username + "@example.invalid");
      input.get(3).setText("qa-initial-7788");
    }, () -> button(admin, "Add member").doClick());
    waitFor(() -> !Store.query("SELECT id FROM users WHERE username=?", username).isEmpty(), "Admin-created member");
    check(Auth.login(username, "qa-initial-7788", false) == 2, "New member should require a first-login password change");
    return username;
  }

  private static void memberFirstLogin(String username) throws Exception {
    edt(() -> { Login.open(); return null; });
    Login login = null;
    for (int i = 0; i < 200 && login == null; i++) {
      login = edt(() -> {
        for (Window w : Window.getWindows()) if (w instanceof Login l && l.isShowing()) return l;
        return null;
      });
      if (login == null) Thread.sleep(50);
    }
    if (login == null) throw new AssertionError("Login window missing");
    Login target = login;
    waitFor(() -> ((JButton) field(target, "submit")).isEnabled(), "Login setup");
    edt(() -> {
      ((JTextField) field(target, "user")).setText(username);
      ((JPasswordField) field(target, "password")).setText("qa-initial-7788");
      ((JComboBox<?>) field(target, "role")).setSelectedIndex(0);
      return null;
    });
    dialog("Choose a new password", d -> fields(d).get(0).setText("qa-updated-8899"), () -> button(target, "Sign in").doClick());
    waitFor(() -> Auth.login(username, "qa-updated-8899", false) == 1, "Member first-login password update");
    waitFor(() -> {
      for (Window w : Window.getWindows()) if (w instanceof ModernDashboard d && d.isShowing() && "Library One | Member".equals(d.getTitle())) return true;
      return false;
    }, "Member dashboard after sign-in");
    check(Auth.login(username, "qa-initial-7788", false) == 0, "Initial member password was not replaced");
  }

  private static void borrowAndReturn(String username, String title) throws Exception {
    ModernDashboard member = null;
    for (Window w : Window.getWindows()) if (w instanceof ModernDashboard d && d.isShowing() && "Library One | Member".equals(d.getTitle())) member = d;
    if (member == null) throw new AssertionError("Member dashboard missing");
    ModernDashboard target = member;
    edt(() -> { target.showPage("Physical Library"); return null; });
    waitFor(() -> card(target, title, "Borrow") != null, "member book card");
    Container bookCard = edt(() -> card(target, title, "Borrow"));
    SwingUtilities.invokeLater(() -> button(bookCard, "Borrow").doClick());
    BorrowManager borrow = null;
    for (int i = 0; i < 200 && borrow == null; i++) {
      borrow = edt(() -> {
        for (Window w : Window.getWindows()) if (w instanceof BorrowManager b && b.isShowing()) return b;
        return null;
      });
      if (borrow == null) Thread.sleep(50);
    }
    if (borrow == null) throw new AssertionError("Borrow dialog missing");
    BorrowManager lightDialog = borrow;
    waitFor(() -> ((JButton) field(lightDialog, "confirm")).isEnabled(), "borrow policy/date setup");
    LoanDateChooser lightChooser = find(lightDialog, LoanDateChooser.class, null);
    check(lightChooser != null, "Shared loan date selector missing");
    DatePicker lightPicker = find(lightDialog, DatePicker.class, null);
    check(LocalDate.now().plusDays(7).equals(lightPicker.getDate()), "Default date should be editable and start at day seven");
    capture(lightDialog, Path.of("screenshots-verification", "physical-borrow-light.png"));
    verifyDatePickerUi(lightDialog, LocalDate.now().plusDays(2), "physical-borrow-calendar-light.png");
    edt(() -> { button(lightDialog, "Cancel").doClick(); return null; });
    waitFor(() -> !lightDialog.isDisplayable(), "light borrow dialog closing");

    edt(() -> { Theme.dark(); return null; });
    SwingUtilities.invokeLater(() -> button(bookCard, "Borrow").doClick());
    BorrowManager darkDialog = null;
    for (int i = 0; i < 200 && darkDialog == null; i++) {
      darkDialog = edt(() -> {
        for (Window w : Window.getWindows()) if (w instanceof BorrowManager b && b.isShowing()) return b;
        return null;
      });
      if (darkDialog == null) Thread.sleep(50);
    }
    if (darkDialog == null) throw new AssertionError("Dark-theme borrow dialog missing");
    BorrowManager flow = darkDialog;
    waitFor(() -> ((JButton) field(flow, "confirm")).isEnabled(), "dark-theme borrow policy/date setup");
    LoanDateChooser chooser = find(flow, LoanDateChooser.class, null);
    DatePicker picker = find(flow, DatePicker.class, null);
    check(picker.getSettings().getColor(com.github.lgooddatepicker.components.DatePickerSettings.DateArea.CalendarBorderSelectedDate).equals(Ui.PURPLE), "Dark dialog calendar lost the purple accent");
    capture(flow, Path.of("screenshots-verification", "physical-borrow-dark.png"));
    verifyDatePickerUi(flow, LocalDate.now().plusDays(3), "physical-borrow-calendar-dark.png");
    LocalDate expectedDue = LocalDate.now().plusDays(5);
    typeIsoDate(picker.getComponentDateTextField(), expectedDue);
    waitFor(() -> expectedDue.equals(picker.getDate()) && chooser.isSelectionValid(), "manual return-date entry");
    check(containsText(flow, "5 days"), "Selected loan duration did not update");
    dismissMessage("Book borrowed", () -> button(flow, "Confirm borrowing").doClick());
    edt(() -> { Theme.install(); return null; });
    int bookId = Store.num(Store.query("SELECT id FROM books WHERE title=?", title).get(0), "id");
    waitFor(() -> !Store.query("SELECT br.id FROM borrowings br JOIN users u ON u.id=br.user_id WHERE u.username=? AND br.book_id=? AND br.status<>'returned'", username, bookId).isEmpty(), "borrowed loan");
    var issued = Store.query("SELECT br.return_date FROM borrowings br JOIN users u ON u.id=br.user_id WHERE u.username=? AND br.book_id=? AND br.status<>'returned' ORDER BY br.id DESC", username, bookId);
    check(java.sql.Date.valueOf(expectedDue).equals(issued.get(0).get("return_date")), "Manual date was not persisted as the loan deadline");
    check(Circulation.policy().days() > 0, "Borrowing policy unavailable");

    edt(() -> { target.showPage("My Borrows"); return null; });
    waitFor(() -> find(target, JTable.class, null) != null, "member loans table");
    JTable table = edt(() -> find(target, JTable.class, null));
    waitFor(() -> {
      TableModel model = table.getModel();
      for (int r = 0; r < model.getRowCount(); r++) if (title.equals(model.getValueAt(r, 1))) return true;
      return false;
    }, "member loan table");
    edt(() -> {
      for (int r = 0; r < table.getRowCount(); r++) if (title.equals(table.getValueAt(r, 1))) { table.setRowSelectionInterval(r, r); break; }
      return null;
    });
    dismissMessage("Record updated", () -> button(target, "Return").doClick());
    waitFor(() -> Store.query("SELECT br.id FROM borrowings br JOIN users u ON u.id=br.user_id WHERE u.username=? AND br.book_id=? AND br.status='returned'", username, bookId).size() == 1, "returned loan");
    check(true, "Member completed borrow and return in the UI");
  }

  private static void issueAsAdmin(ModernDashboard admin, String title) throws Exception {
    edt(() -> { admin.showPage("Circulation"); return null; });
    waitFor(() -> find(admin, JButton.class, "Issue book") != null, "Admin circulation page");
    SwingUtilities.invokeLater(() -> button(admin, "Issue book").doClick());
    JDialog issue = null;
    for (int i = 0; i < 200 && issue == null; i++) {
      issue = edt(() -> {
        for (Window w : Window.getWindows()) if (w instanceof JDialog d && d.isShowing() && "Issue physical book".equals(d.getTitle())) return d;
        return null;
      });
      if (issue == null) Thread.sleep(50);
    }
    if (issue == null) throw new AssertionError("Admin issue dialog missing");
    JDialog dialog = issue;
    java.util.List<JComboBox> choices = all(dialog).stream()
        .filter(JComboBox.class::isInstance).map(JComboBox.class::cast).toList();
    edt(() -> { choices.get(0).setSelectedItem("user"); choices.get(1).setSelectedItem(title); return null; });
    check("user".equals(choices.get(0).getSelectedItem()) && title.equals(choices.get(1).getSelectedItem()),
        "Admin issue member or book selection did not update");
    LoanDateChooser dates = find(dialog, LoanDateChooser.class, null);
    check(dates != null && dates.isSelectionValid(), "Admin issue dialog has no valid date selector");
    JToggleButton threeDays = find(dialog, JToggleButton.class, "3 days");
    check(threeDays != null && threeDays.isEnabled(), "Admin issue quick date is not available");
    edt(() -> { threeDays.doClick(); return null; });
    LocalDate expected = LocalDate.now().plusDays(3);
    DatePicker picker = find(dialog, DatePicker.class, null);
    check(expected.equals(picker.getDate()), "Admin issue quick date did not update the deadline");
    capture(dialog, Path.of("screenshots-verification", "admin-issue-date-dialog.png"));
    edt(() -> { button(dialog, "Confirm issuance").doClick(); return null; });
    waitFor(() -> Store.query(
        "SELECT br.id FROM borrowings br JOIN users u ON u.id=br.user_id JOIN books b ON b.id=br.book_id WHERE u.username='user' AND b.title=? AND br.status='borrowed' AND br.return_date=?",
        title, java.sql.Date.valueOf(expected)).size() == 1, "admin-issued loan");
    check(true, "Admin issuance applied the selected return date");
  }

  private static void configureLoanPeriod(ModernDashboard admin) throws Exception {
    int original = Circulation.policy().days();
    // A fresh panel displays 14 before its SwingWorker loads the stored policy.
    // Use a distinct fixture value so the wait observes the completed load,
    // rather than letting a slow runner overwrite our edit with that load.
    int loadedDays = original == 15 ? 16 : 15;
    try (var connection = DatabaseManager.getConnection()) {
      Store.update(connection, "UPDATE library_policy SET loan_days=? WHERE id=1", loadedDays);
    }
    edt(() -> { admin.showPage("Settings"); return null; });
    waitFor(() -> find(admin, JButton.class, "Save policy") != null, "Admin borrowing settings");
    java.util.List<JSpinner> spinners = all(admin).stream()
        .filter(JSpinner.class::isInstance).map(JSpinner.class::cast).toList();
    waitFor(() -> spinners.size() >= 3 && Integer.valueOf(loadedDays).equals(spinners.get(1).getValue()),
        "loaded maximum loan period");
    JSpinner maxPeriod = spinners.get(1);
    int changed = loadedDays + 1;
    edt(() -> { maxPeriod.setValue(changed); return null; });
    dismissMessage("Policy saved", () -> button(admin, "Save policy").doClick());
    waitFor(() -> Circulation.policy().days() == changed, "saved maximum loan period");
    edt(() -> { maxPeriod.setValue(original); return null; });
    dismissMessage("Policy saved", () -> button(admin, "Save policy").doClick());
    waitFor(() -> Circulation.policy().days() == original, "restored maximum loan period");
    check(true, "Administrator changed and restored the maximum loan period through Settings");
  }

  public static void main(String[] args) throws Exception {
    String base = System.getenv("LIBRARY_TEST_DIR");
    if (base == null || base.isBlank()) throw new AssertionError("Test directory required");
    Path data = Path.of(base).resolve("workflow-ui");
    System.setProperty("library.one.dataDir", data.toString());
    DatabaseManager.standalone();
    Setup.initialize();
    String suffix = Long.toString(System.currentTimeMillis(), 36);
    String title = "QA workflow book " + suffix;
    try {
      edt(() -> { Theme.install(); new ModernDashboard("admin", true); return null; });
      ModernDashboard admin = null;
      for (int i = 0; i < 200 && admin == null; i++) {
        admin = edt(() -> {
          for (Window w : Window.getWindows()) if (w instanceof ModernDashboard d && d.isShowing() && "Library One | Admin".equals(d.getTitle())) return d;
          return null;
        });
        if (admin == null) Thread.sleep(50);
      }
      if (admin == null) throw new AssertionError("Admin dashboard missing");
      addPhysicalBook(admin, title);
      String member = addMember(admin);
      memberFirstLogin(member);
      configureLoanPeriod(admin);
      issueAsAdmin(admin, title);
      borrowAndReturn(member, title);
      System.out.println("PASS " + checks + " Admin/Member UI workflow checks: book/member creation, first-login password change, borrow and return.");
    } finally {
      edt(() -> { for (Window w : Window.getWindows()) w.dispose(); return null; });
    }
    System.exit(0);
  }
}
