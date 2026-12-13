package library;

import com.github.lgooddatepicker.components.DatePicker;
import com.github.lgooddatepicker.components.DatePickerSettings;
import com.github.lgooddatepicker.components.DatePickerSettings.DateArea;
import java.awt.*;
import java.awt.event.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Locale;
import javax.swing.*;
import javax.swing.border.*;

public final class BorrowManager extends JDialog {
  private final String username;
  private final int bookId;
  private final LoanDateChooser loanDates = new LoanDateChooser();
  private final JButton confirm = new JButton("Confirm borrowing");
  private final JLabel maximumPeriod = new JLabel("Loading…");
  private final LocalDate borrowingDate = LocalDate.now();

  public BorrowManager(String username, int bookId, String title, String author) {
    this(null, username, bookId, title, author, "", "", 1);
  }

  public BorrowManager(
      Window owner,
      String username,
      int bookId,
      String title,
      String author,
      String genre,
      String coverUrl,
      int availableCopies) {
    super(owner, "Borrow a physical copy", Dialog.ModalityType.APPLICATION_MODAL);
    this.username = username;
    this.bookId = bookId;
    setDefaultCloseOperation(DISPOSE_ON_CLOSE);

    Ui.Card content = new Ui.Card(new BorderLayout(0, 16));
    content.add(header(), BorderLayout.NORTH);

    JPanel bookSummary = Ui.panel(new BorderLayout(0, 14));
    bookSummary.add(bookCard(title, author, genre, coverUrl, availableCopies), BorderLayout.NORTH);
    bookSummary.add(new JSeparator(), BorderLayout.SOUTH);
    JPanel dateDetails = Ui.panel(new BorderLayout(0, 12));
    dateDetails.add(borrowingSummary(), BorderLayout.NORTH);
    dateDetails.add(loanDates, BorderLayout.CENTER);
    JPanel details = Ui.panel(new BorderLayout(0, 14));
    details.add(bookSummary, BorderLayout.NORTH);
    details.add(dateDetails, BorderLayout.CENTER);
    content.add(details, BorderLayout.CENTER);
    content.add(actions(), BorderLayout.SOUTH);

    JScrollPane scroll = new JScrollPane(content);
    scroll.setBorder(null);
    scroll.setOpaque(false);
    scroll.getViewport().setOpaque(false);
    scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
    scroll.getVerticalScrollBar().setUnitIncrement(22);
    setContentPane(scroll);
    getRootPane().setDefaultButton(confirm);
    Ui.stylePrimary(confirm);
    confirm.setEnabled(false);
    fitPackedDialog(this, owner, new Dimension(560, 500));

    Ui.work(
        this,
        Circulation::policy,
        policy -> {
          loanDates.setPolicy(policy);
          maximumPeriod.setText(policy.days() + (policy.days() == 1 ? " day" : " days"));
          confirm.setEnabled(loanDates.isSelectionValid());
        });
    loanDates.addSelectionListener(() -> confirm.setEnabled(loanDates.isSelectionValid()));
    confirm.addActionListener(e -> borrow());
    setVisible(true);
  }

  private JComponent header() {
    JPanel row = Ui.panel(new BorderLayout(14, 0));
    JLabel icon = new JLabel(Ui.svgIcon("books", 34));
    icon.setBorder(new CompoundBorder(
        new RoundedBorder(new Color(Ui.PURPLE.getRed(), Ui.PURPLE.getGreen(), Ui.PURPLE.getBlue(), 35), 18),
        BorderFactory.createEmptyBorder(10, 10, 10, 10)));
    icon.setOpaque(true);
    icon.setBackground(Theme.workspace());
    row.add(icon, BorderLayout.WEST);
    JPanel words = Ui.panel(new GridLayout(0, 1, 0, 3));
    words.add(Ui.title("Borrow a physical copy", 23));
    words.add(Ui.muted("Review your book and select a return date."));
    row.add(words, BorderLayout.CENTER);
    return row;
  }

  private JComponent bookCard(
      String title, String author, String genre, String coverUrl, int availableCopies) {
    Ui.Card card = new Ui.Card(new BorderLayout(16, 0));
    card.setBackground(Theme.workspace());
    JComponent cover =
        coverUrl == null || coverUrl.isBlank()
            ? placeholderCover(title, author)
            : CoverViews.cover(title, coverUrl, "metadata", 84, 118);
    cover.setPreferredSize(new Dimension(84, 118));
    card.add(cover, BorderLayout.WEST);

    JPanel copy = Ui.panel(new GridBagLayout());
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = 0;
    c.gridy = 0;
    c.weightx = 1;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.anchor = GridBagConstraints.WEST;
    c.insets = new Insets(0, 0, 6, 0);
    JLabel titleLabel = new JLabel(
        "<html><div style='width: 350px'><b>" + Ui.escape(title) + "</b></div></html>");
    titleLabel.setFont(titleLabel.getFont().deriveFont(Font.BOLD, 19f));
    copy.add(titleLabel, c);
    c.gridy++;
    c.insets = new Insets(0, 0, 6, 0);
    copy.add(new JLabel(author), c);
    c.gridy++;
    c.insets = new Insets(0, 0, 8, 0);
    copy.add(Ui.muted((genre == null || genre.isBlank() ? "Physical edition" : genre + " · Physical edition")), c);
    c.gridy++;
    c.insets = new Insets(0, 0, 0, 0);
    JLabel availability = Ui.muted(availableCopies + (availableCopies == 1 ? " copy available" : " copies available"));
    availability.setForeground(new Color(34, 130, 101));
    copy.add(availability, c);
    card.add(copy, BorderLayout.CENTER);
    return card;
  }

  private JComponent borrowingSummary() {
    JPanel summary = Ui.panel(new GridLayout(1, 2, 20, 0));
    JPanel date = Ui.panel(new GridLayout(0, 1, 0, 3));
    date.add(Ui.muted("Borrowing date"));
    JLabel dateValue = new JLabel(LoanDateChooser.displayDate(borrowingDate));
    dateValue.setFont(dateValue.getFont().deriveFont(Font.BOLD, 16f));
    date.add(dateValue);
    JPanel limit = Ui.panel(new GridLayout(0, 1, 0, 3));
    limit.add(Ui.muted("Maximum loan period"));
    maximumPeriod.setFont(maximumPeriod.getFont().deriveFont(Font.BOLD, 16f));
    limit.add(maximumPeriod);
    summary.add(date);
    summary.add(limit);
    return summary;
  }

  private JComponent placeholderCover(String title, String author) {
    JPanel cover = new JPanel(new BorderLayout(0, 8)) {
      @Override
      protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Theme.isDark() ? new Color(72, 62, 83) : new Color(226, 218, 238));
        g.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
        g.dispose();
        super.paintComponent(graphics);
      }
    };
    cover.setOpaque(false);
    cover.setBorder(BorderFactory.createEmptyBorder(9, 8, 8, 8));
    JLabel mark = new JLabel(Ui.svgIcon("books", 25), SwingConstants.CENTER);
    JLabel words = new JLabel(
        "<html><center><b>" + Ui.escape(title) + "</b><br><small>" + Ui.escape(author) + "</small></center></html>",
        SwingConstants.CENTER);
    words.setForeground(Theme.isDark() ? new Color(235, 232, 242) : Ui.INK);
    words.setFont(words.getFont().deriveFont(10f));
    cover.add(mark, BorderLayout.NORTH);
    cover.add(words, BorderLayout.CENTER);
    return cover;
  }

  private JComponent actions() {
    JPanel actions = Ui.panel(new GridLayout(1, 2, 10, 0));
    JButton cancel = new JButton("Cancel");
    Ui.styleSecondary(cancel);
    cancel.addActionListener(e -> dispose());
    actions.add(cancel);
    actions.add(confirm);
    return actions;
  }

  private void borrow() {
    LocalDate chosen;
    try {
      chosen = loanDates.selectedDate();
    } catch (Exception invalid) {
      Ui.error(this, invalid);
      return;
    }
    confirm.setEnabled(false);
    new SwingWorker<Void, Void>() {
      @Override
      protected Void doInBackground() throws Exception {
        Circulation.borrow(username, bookId, chosen);
        return null;
      }

      @Override
      protected void done() {
        try {
          get();
          JOptionPane.showMessageDialog(BorrowManager.this, "Book borrowed. Due " + loanDates.displayDate(chosen));
          dispose();
        } catch (Exception ex) {
          Ui.error(BorrowManager.this, ex);
          confirm.setEnabled(loanDates.isSelectionValid());
        }
      }
    }.execute();
  }

  static DatePicker createDatePicker() {
    DatePickerSettings settings = new DatePickerSettings(Locale.getDefault());
    settings.setAllowEmptyDates(false);
    settings.setAllowKeyboardEditing(true);
    settings.setFormatForDatesCommonEra("dd MMM uuuu");
    settings.setFormatForTodayButton(DateTimeFormatter.ofPattern("dd MMM uuuu", Locale.getDefault()));
    ArrayList<DateTimeFormatter> formats = new ArrayList<>(settings.getFormatsForParsing());
    formats.add(DateTimeFormatter.ofPattern("d/M/uuuu", Locale.getDefault()));
    formats.add(DateTimeFormatter.ISO_LOCAL_DATE);
    settings.setFormatsForParsing(formats);
    styleCalendar(settings);
    DatePicker picker = new DatePicker(settings);
    settings.setDateRangeLimits(LocalDate.now(), null);
    picker.setDate(LocalDate.now());
    picker.setOpaque(false);
    picker.setPreferredSize(new Dimension(460, 44));
    JTextField dateField = picker.getComponentDateTextField();
    dateField.setPreferredSize(new Dimension(240, 42));
    dateField.setMargin(new Insets(0, 12, 0, 8));
    dateField.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 4));
    dateField.setCaretColor(Ui.PURPLE);
    dateField.getAccessibleContext().setAccessibleName("Return date");
    JButton calendar = picker.getComponentToggleCalendarButton();
    calendar.setText("");
    calendar.setIcon(Ui.svgIcon("calendar", 18));
    calendar.setToolTipText("Open calendar");
    calendar.getAccessibleContext().setAccessibleName("Open return date calendar");
    calendar.setMargin(new Insets(2, 2, 2, 2));
    calendar.setPreferredSize(new Dimension(34, 38));
    calendar.setMinimumSize(new Dimension(30, 34));
    calendar.setBackground(UIManager.getColor("TextField.background"));
    calendar.setForeground(Theme.isDark() ? new Color(225, 218, 233) : Ui.PURPLE);
    calendar.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 6));
    Color neutralBorder = Theme.isDark() ? new Color(105, 101, 115) : new Color(199, 195, 204);
    Border normal = new RoundedBorder(neutralBorder, 16);
    picker.setBorder(normal);
    dateField.addFocusListener(
        new FocusAdapter() {
          @Override public void focusGained(FocusEvent event) {
            picker.setBorder(new RoundedBorder(Ui.PURPLE, 16));
          }
          @Override public void focusLost(FocusEvent event) {
            picker.setBorder(normal);
          }
        });
    return picker;
  }

  private static void styleCalendar(DatePickerSettings settings) {
    boolean dark = Theme.isDark();
    Color panel = UIManager.getColor("Panel.background");
    Color field = UIManager.getColor("TextField.background");
    Color text = UIManager.getColor("Label.foreground");
    Color muted = Ui.mutedColor();
    Color accent = new Color(111, 85, 128);
    Color disabled = dark ? new Color(122, 119, 130) : new Color(181, 177, 187);
    settings.setColor(DateArea.BackgroundOverallCalendarPanel, panel);
    settings.setColor(DateArea.BackgroundTodayLabel, panel);
    settings.setColor(DateArea.BackgroundClearLabel, panel);
    settings.setColor(DateArea.BackgroundMonthAndYearMenuLabels, panel);
    settings.setColor(DateArea.BackgroundMonthAndYearNavigationButtons, panel);
    settings.setColor(DateArea.BackgroundCalendarPanelLabelsOnHover, dark ? new Color(62, 56, 70) : new Color(242, 238, 246));
    settings.setColor(DateArea.CalendarBackgroundNormalDates, panel);
    settings.setColor(DateArea.CalendarTextNormalDates, text);
    settings.setColor(
        DateArea.CalendarBackgroundSelectedDate,
        dark ? accent : new Color(226, 215, 233));
    settings.setColor(DateArea.CalendarBorderSelectedDate, accent);
    settings.setColor(DateArea.CalendarBackgroundVetoedDates, panel);
    settings.setColor(DateArea.CalendarDefaultBackgroundHighlightedDates, panel);
    settings.setColor(DateArea.CalendarDefaultTextHighlightedDates, accent);
    settings.setColor(DateArea.CalendarTextWeekdays, muted);
    settings.setColor(DateArea.CalendarTextWeekNumbers, muted);
    settings.setColor(DateArea.TextClearLabel, muted);
    settings.setColor(DateArea.TextMonthAndYearMenuLabels, text);
    settings.setColor(DateArea.TextMonthAndYearNavigationButtons, text);
    settings.setColor(DateArea.TextTodayLabel, accent);
    settings.setColor(DateArea.TextCalendarPanelLabelsOnHover, text);
    settings.setColor(DateArea.TextFieldBackgroundValidDate, field);
    settings.setColor(DateArea.DatePickerTextValidDate, text);
    settings.setColor(DateArea.TextFieldBackgroundInvalidDate, dark ? new Color(80, 45, 51) : new Color(255, 239, 239));
    settings.setColor(DateArea.DatePickerTextInvalidDate, dark ? new Color(255, 215, 215) : new Color(150, 40, 55));
    settings.setColor(DateArea.TextFieldBackgroundVetoedDate, dark ? new Color(70, 68, 75) : new Color(245, 243, 247));
    settings.setColor(DateArea.DatePickerTextVetoedDate, disabled);
    settings.setColor(DateArea.TextFieldBackgroundDisallowedEmptyDate, dark ? new Color(70, 68, 75) : new Color(245, 243, 247));
    settings.setColor(DateArea.TextFieldBackgroundDisabled, field);
    settings.setColor(DateArea.DatePickerTextDisabled, muted);
    settings.setColorBackgroundWeekdayLabels(dark ? new Color(52, 52, 60) : new Color(247, 245, 249), true);
    Font font = UIManager.getFont("Label.font");
    settings.setFontValidDate(font);
    settings.setFontInvalidDate(font);
    settings.setFontVetoedDate(font);
    settings.setFontCalendarDateLabels(font);
    settings.setFontCalendarWeekdayLabels(font.deriveFont(Font.PLAIN, Math.max(11f, font.getSize2D() - 1)));
    settings.setFontMonthAndYearMenuLabels(font);
    settings.setFontMonthAndYearNavigationButtons(font);
    settings.setBorderCalendarPopup(new LineBorder(dark ? new Color(78, 76, 85) : new Color(221, 217, 225), 1, true));
    settings.setSizeTextFieldMinimumWidth(220);
    settings.setSizeTextFieldMinimumWidthDefaultOverride(true);
    settings.setSizeDatePanelMinimumWidth(232);
    settings.setSizeDatePanelMinimumHeight(210);
    settings.setWeekNumbersDisplayed(false, false);
    settings.setVisibleTodayButton(true);
    settings.setEnableMonthMenu(true);
    settings.setEnableYearMenu(true);
  }

  static DatePicker createDatePicker(int loanDays) {
    DatePicker picker = createDatePicker();
    applyLoanWindow(picker, loanDays);
    return picker;
  }

  static LocalDate defaultDueDate(int loanDays) {
    return LocalDate.now().plusDays(Math.min(7, Math.max(0, loanDays)));
  }

  static void applyLoanWindow(DatePicker picker, int loanDays) {
    int days = Math.max(0, loanDays);
    LocalDate today = LocalDate.now();
    picker.getSettings().setDateRangeLimits(today, today.plusDays(days));
    picker.setDate(defaultDueDate(days));
  }

  static void fitPackedDialog(JDialog dialog, Window owner, Dimension minimum) {
    dialog.pack();
    Rectangle bounds = new Rectangle(Toolkit.getDefaultToolkit().getScreenSize());
    GraphicsConfiguration configuration = owner == null ? null : owner.getGraphicsConfiguration();
    if (configuration == null) configuration = dialog.getGraphicsConfiguration();
    if (configuration != null) {
      bounds = configuration.getBounds();
      Insets insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);
      bounds.x += insets.left;
      bounds.y += insets.top;
      bounds.width -= insets.left + insets.right;
      bounds.height -= insets.top + insets.bottom;
    }
    int maxWidth = Math.max(1, bounds.width - 24);
    int maxHeight = Math.max(1, bounds.height - 24);
    Dimension packed = dialog.getSize();
    int width = Math.min(packed.width, maxWidth);
    int height = Math.min(packed.height, maxHeight);
    dialog.setSize(width, height);
    dialog.setMinimumSize(new Dimension(Math.min(minimum.width, width), Math.min(minimum.height, height)));
    dialog.setLocationRelativeTo(owner);
  }

  private static final class RoundedBorder extends AbstractBorder {
    private final Color color;
    private final int arc;

    RoundedBorder(Color color, int arc) {
      this.color = color;
      this.arc = arc;
    }

    @Override
    public Insets getBorderInsets(Component component) {
      return new Insets(1, 1, 1, 1);
    }

    @Override
    public void paintBorder(Component component, Graphics graphics, int x, int y, int width, int height) {
      Graphics2D g = (Graphics2D) graphics.create();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setColor(color);
      g.drawRoundRect(x, y, width - 1, height - 1, arc, arc);
      g.dispose();
    }
  }
}
