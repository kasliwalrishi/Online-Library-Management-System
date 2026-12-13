package library;

import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import javax.swing.*;

/** Three-step, asynchronous first-launch database setup. */
final class ModeSelection extends JDialog {
  private static final Path MODE = AppPaths.data().resolve("database-mode.txt");
  private static final String CHOOSE = "choose", CONFIGURE = "configure", PROGRESS = "progress", READY = "ready";

  final SelectionCard standalone = new SelectionCard(
      "Standalone mode", "Recommended", "Everything you need, on your computer.", "laptop",
      new String[] {"No additional software", "Works offline", "Automatic database setup"});
  final SelectionCard mysql = new SelectionCard(
      "MySQL Server", "", "Connect to a shared institutional library.", "database",
      new String[] {"Centralized database", "Multiple workstations", "Use existing MySQL infrastructure"});
  final JButton back = new JButton("Back"), next = new JButton("Continue"), finish = new JButton("Finish");
  final DatabaseWizard databaseForm = new DatabaseWizard();
  final JLabel progressText = new JLabel("Preparing your library…");
  final JLabel readyTitle = Ui.title("Your library is ready", 25);
  private final JLabel readyDescription = Ui.muted("Your library is initialized. Sign in to start managing books and loans.");
  private JLabel footerPrivacy;

  private final CardLayout pageLayout = new CardLayout();
  private final JPanel pages = new JPanel(pageLayout);
  private JScrollPane pagesScroll;
  private JLabel step1, step2, step3;
  private final JPanel configurePage;
  private final JPanel configureCards = new JPanel(new CardLayout());
  private boolean busy;
  private int step;
  private String selectedMode = "standalone";

  ModeSelection() {
    super((Frame) null, "Set up Library One", true);
    setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
    JPanel root = new JPanel(new BorderLayout(0, 0));
    root.setBackground(Theme.workspace());
    root.add(buildHeader(), BorderLayout.NORTH);

    JPanel main = new JPanel(new BorderLayout(0, 10));
    main.setOpaque(false);
    JPanel stepper = buildStepper();
    main.add(stepper, BorderLayout.NORTH);
    pages.setOpaque(false);
    pages.add(buildChoosePage(), CHOOSE);
    configurePage = buildConfigurePage();
    pages.add(configurePage, CONFIGURE);
    pages.add(buildProgressPage(), PROGRESS);
    pages.add(buildReadyPage(), READY);
    pagesScroll = Ui.scroll(pages);
    pagesScroll.setBorder(null);
    pagesScroll.getVerticalScrollBar().setUnitIncrement(18);
    main.add(pagesScroll, BorderLayout.CENTER);
    root.add(main, BorderLayout.CENTER);
    root.add(buildFooter(), BorderLayout.SOUTH);
    setContentPane(root);
    wireActions();
    showPage(CHOOSE);
    Ui.fitWindow(this, new Dimension(900, 730), new Dimension(680, 560));
    setLocationRelativeTo(null);
    addWindowListener(new WindowAdapter() {
      public void windowOpened(WindowEvent e) {
        pagesScroll.getViewport().setViewPosition(new Point(0, 0));
        next.requestFocusInWindow();
      }
      public void windowClosing(WindowEvent e) {
        if (busy) return;
        if (step == 0 || Ui.confirm(ModeSelection.this, "Leave setup?",
            "Your library has not been opened yet. You can return to setup next time.", "Keep setting up", "Leave setup"))
          dispose();
      }
    });
  }

  private JPanel buildHeader() {
    JPanel header = new JPanel(new BorderLayout(16, 0));
    header.setOpaque(false);
    header.setBorder(BorderFactory.createEmptyBorder(17, 34, 12, 34));
    JPanel branding = Ui.panel(new BorderLayout(12, 0));
    branding.add(new JLabel(Ui.svgIcon("books", 40)), BorderLayout.WEST);
    JPanel text = Ui.panel(new GridLayout(0, 1, 0, 3));
    text.add(Ui.title("LIBRARY / ONE", 16));
    text.add(Ui.muted("Physical & digital library management"));
    branding.add(text);
    header.add(branding, BorderLayout.WEST);
    JLabel version = Ui.muted("Version 2.0.1");
    header.add(version, BorderLayout.EAST);
    return header;
  }

  private JPanel buildStepper() {
    JPanel bar = new JPanel(new GridBagLayout());
    bar.setOpaque(false);
    bar.setBorder(BorderFactory.createEmptyBorder(0, 34, 0, 34));
    step1 = stepLabel("1", "Choose Mode");
    step2 = stepLabel("2", "Configure");
    step3 = stepLabel("3", "Ready");
    addStep(bar, step1, 0);
    addConnector(bar, 1);
    addStep(bar, step2, 2);
    addConnector(bar, 3);
    addStep(bar, step3, 4);
    return bar;
  }

  private JLabel stepLabel(String number, String label) {
    JLabel result = new JLabel("  " + number + "   " + label + "  ");
    result.setFont(result.getFont().deriveFont(Font.BOLD, 13f));
    result.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
    result.setOpaque(true);
    result.setBackground(Theme.isDark() ? new Color(53, 49, 60) : new Color(246, 243, 249));
    result.setForeground(Ui.mutedColor());
    return result;
  }

  private void addStep(JPanel bar, Component label, int x) {
    GridBagConstraints c = new GridBagConstraints();
    c.gridx = x;
    c.gridy = 0;
    c.weightx = x % 2 == 0 ? 0 : 1;
    c.fill = x % 2 == 0 ? GridBagConstraints.NONE : GridBagConstraints.HORIZONTAL;
    c.anchor = GridBagConstraints.CENTER;
    bar.add(label, c);
  }

  private void addConnector(JPanel bar, int x) {
    JSeparator line = new JSeparator(SwingConstants.HORIZONTAL);
    line.setForeground(Theme.isDark() ? new Color(83, 78, 91) : new Color(220, 214, 226));
    addStep(bar, line, x);
  }

  private JPanel buildChoosePage() {
    JPanel page = new JPanel(new BorderLayout(0, 18));
    page.setOpaque(false);
    page.setBorder(BorderFactory.createEmptyBorder(5, 34, 10, 34));
    JPanel title = Ui.panel(new GridLayout(0, 1, 0, 6));
    title.add(Ui.title("Let’s set up your library.", 27));
    title.add(Ui.muted("Choose where your library data will be stored."));
    page.add(title, BorderLayout.NORTH);
    JPanel choices = new JPanel(new GridLayout(2, 1, 0, 14));
    choices.setOpaque(false);
    choices.add(standalone);
    choices.add(mysql);
    page.add(choices, BorderLayout.CENTER);
    return page;
  }

  private JPanel buildConfigurePage() {
    JPanel page = new JPanel(new BorderLayout(0, 16));
    page.setOpaque(false);
    page.setBorder(BorderFactory.createEmptyBorder(4, 34, 6, 34));
    JPanel intro = Ui.panel(new GridLayout(0, 1, 0, 6));
    page.add(intro, BorderLayout.NORTH);
    configureCards.setOpaque(false);
    configureCards.add(buildStandaloneConfigure(), "standalone");
    configureCards.add(buildMysqlConfigure(), "mysql");
    page.add(configureCards, BorderLayout.CENTER);
    return page;
  }

  private JPanel buildStandaloneConfigure() {
    JPanel wrapper = new JPanel(new BorderLayout(0, 15));
    wrapper.setOpaque(false);
    JPanel intro = Ui.panel(new GridLayout(0, 1, 0, 6));
    intro.add(Ui.title("A local library, ready in a moment", 23));
    intro.add(Ui.muted("Library One will create and initialize its embedded H2 database automatically."));
    wrapper.add(intro, BorderLayout.NORTH);
    Ui.Card details = new Ui.Card(new BorderLayout(16, 0));
    details.add(new JLabel(Ui.svgIcon("laptop", 38)), BorderLayout.WEST);
    JPanel info = Ui.panel(new GridLayout(0, 1, 0, 7));
    info.add(Ui.title("Stored on this computer", 16));
    info.add(Ui.muted("Works offline after setup. No MySQL server or additional software is required."));
    info.add(Ui.muted("Your database and uploaded books stay in your Windows user data folder."));
    details.add(info);
    wrapper.add(details, BorderLayout.CENTER);
    JPanel privacy = Ui.panel(new BorderLayout(10, 0));
    privacy.add(new JLabel(Ui.svgIcon("shield", 20)), BorderLayout.WEST);
    privacy.add(Ui.muted("Only this Windows account can access these local library files."));
    wrapper.add(privacy, BorderLayout.SOUTH);
    return wrapper;
  }

  private JPanel buildMysqlConfigure() {
    JPanel wrapper = new JPanel(new BorderLayout(0, 12));
    wrapper.setOpaque(false);
    JPanel intro = Ui.panel(new GridLayout(0, 1, 0, 5));
    intro.add(Ui.title("Connect to your MySQL library", 23));
    intro.add(Ui.muted("Use an existing MySQL database and an account allowed to create or update its tables."));
    wrapper.add(intro, BorderLayout.NORTH);
    wrapper.add(databaseForm, BorderLayout.CENTER);
    return wrapper;
  }

  private JPanel buildProgressPage() {
    JPanel page = new JPanel(new GridBagLayout());
    page.setOpaque(false);
    Ui.Card card = new Ui.Card(new BorderLayout(0, 18));
    card.setPreferredSize(new Dimension(540, 250));
    JPanel center = Ui.panel(new BorderLayout(0, 14));
    center.add(new JLabel(Ui.svgIcon("database", 42)), BorderLayout.NORTH);
    progressText.setHorizontalAlignment(SwingConstants.CENTER);
    progressText.setFont(progressText.getFont().deriveFont(Font.BOLD, 18f));
    center.add(progressText, BorderLayout.CENTER);
    JProgressBar progress = new JProgressBar();
    progress.setIndeterminate(true);
    center.add(progress, BorderLayout.SOUTH);
    card.add(center);
    JLabel note = Ui.muted("This step runs in the background. You can keep using Windows while it finishes.");
    card.add(note, BorderLayout.SOUTH);
    page.add(card);
    return page;
  }

  private JPanel buildReadyPage() {
    JPanel page = new JPanel(new GridBagLayout());
    page.setOpaque(false);
    Ui.Card card = new Ui.Card(new BorderLayout(0, 20));
    card.setPreferredSize(new Dimension(560, 310));
    JPanel center = Ui.panel(new BorderLayout(0, 14));
    JLabel icon = new JLabel(Ui.svgIcon("check", 54));
    icon.setHorizontalAlignment(SwingConstants.CENTER);
    center.add(icon, BorderLayout.NORTH);
    readyTitle.setHorizontalAlignment(SwingConstants.CENTER);
    center.add(readyTitle, BorderLayout.CENTER);
    readyDescription.setHorizontalAlignment(SwingConstants.CENTER);
    center.add(readyDescription, BorderLayout.SOUTH);
    card.add(center);
    JLabel data = Ui.muted("Library One 2.0.1  ·  First sign-in will ask you to set a new password.");
    data.setHorizontalAlignment(SwingConstants.CENTER);
    card.add(data, BorderLayout.SOUTH);
    page.add(card);
    return page;
  }

  private JPanel buildFooter() {
    JPanel footer = new JPanel(new BorderLayout(12, 0));
    footer.setOpaque(false);
    footer.setBorder(BorderFactory.createCompoundBorder(
        BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.isDark() ? new Color(73, 68, 81) : new Color(225, 220, 230)),
        BorderFactory.createEmptyBorder(15, 34, 18, 34)));
    footerPrivacy = Ui.muted("Your library data stays on this PC  ·  Version 2.0.1");
    footer.add(footerPrivacy, BorderLayout.WEST);
    JPanel actions = Ui.panel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
    Ui.styleSecondary(back);
    Ui.stylePrimary(next);
    Ui.stylePrimary(finish);
    next.setPreferredSize(new Dimension(240, 44));
    finish.setPreferredSize(new Dimension(180, 44));
    actions.add(back);
    actions.add(databaseForm.connect);
    actions.add(next);
    actions.add(finish);
    footer.add(actions, BorderLayout.EAST);
    return footer;
  }

  private void wireActions() {
    standalone.setSelected(true);
    mysql.setSelected(false);
    standalone.setOnChoose(() -> selectedMode = "standalone");
    mysql.setOnChoose(() -> selectedMode = "mysql");
    next.addActionListener(e -> {
      if (step == 0) {
        showPage(CONFIGURE);
        ((CardLayout) configureCards.getLayout()).show(configureCards, selectedMode);
      } else if (step == 1) {
        if ("standalone".equals(selectedMode)) startStandalone();
        else startMysql();
      }
    });
    back.addActionListener(e -> { if (!busy) showPage(CHOOSE); });
    finish.addActionListener(e -> {
      if (step == 2) {
        databaseForm.clearPassword();
        dispose();
        Login.open();
      }
    });
  }

  private void showPage(String page) {
    if (CHOOSE.equals(page)) {
      step = 0;
      pageLayout.show(pages, CHOOSE);
      back.setVisible(false);
      databaseForm.connect.setVisible(false);
      next.setVisible(true);
      finish.setVisible(false);
      next.setText("Continue with " + ("standalone".equals(selectedMode) ? "Standalone" : "MySQL") + "  →");
      next.setEnabled(true);
      updatePrivacyCopy();
    } else if (CONFIGURE.equals(page)) {
      step = 1;
      pageLayout.show(pages, CONFIGURE);
      back.setVisible(true);
      databaseForm.connect.setVisible("mysql".equals(selectedMode));
      next.setVisible(true);
      finish.setVisible(false);
      next.setText("Create local library  →");
      if ("mysql".equals(selectedMode)) next.setText("Connect and initialize  →");
      next.setEnabled(true);
      updatePrivacyCopy();
    } else if (PROGRESS.equals(page)) {
      busy = true;
      pageLayout.show(pages, PROGRESS);
      back.setVisible(false);
      databaseForm.connect.setVisible(false);
      next.setVisible(false);
      finish.setVisible(false);
    } else if (READY.equals(page)) {
      busy = false;
      step = 2;
      readyDescription.setText("standalone".equals(selectedMode)
          ? "Standalone database initialized under %LOCALAPPDATA%\\LibraryOne."
          : "Connected to " + databaseForm.host.getText().trim() + " / " + databaseForm.database.getText().trim() + ".");
      pageLayout.show(pages, READY);
      back.setVisible(false);
      databaseForm.connect.setVisible(false);
      next.setVisible(false);
      finish.setVisible(true);
      finish.requestFocusInWindow();
    }
    updateSteps();
    revalidate();
    repaint();
  }

  private JPanel pageHost() { return pages; }

  private void updatePrivacyCopy() {
    if (footerPrivacy != null)
      footerPrivacy.setText(("standalone".equals(selectedMode)
          ? "Your library data stays on this PC"
          : "Optional DPAPI password save") + "  ·  Version 2.0.1");
  }

  private void updateSteps() {
    JLabel[] labels = {step1, step2, step3};
    for (int i = 0; i < labels.length; i++) {
      boolean active = i == step;
      labels[i].setForeground(active ? Color.WHITE : Ui.mutedColor());
      labels[i].setBackground(active ? Ui.PURPLE : Theme.isDark() ? new Color(53, 49, 60) : new Color(246, 243, 249));
    }
  }

  private void startStandalone() {
    showPage(PROGRESS);
    progressText.setText("Creating your local H2 database…");
    new SwingWorker<Void, String>() {
      protected Void doInBackground() throws Exception {
        DatabaseManager.standalone();
        publish("Preparing library tables and sample titles…");
        Setup.initialize();
        publish("Saving your standalone selection…");
        save("standalone");
        return null;
      }
      protected void process(java.util.List<String> messages) {
        if (!messages.isEmpty()) progressText.setText(messages.get(messages.size() - 1));
      }
      protected void done() {
        try { get(); showPage(READY); }
        catch (Exception ex) {
          busy = false;
          DatabaseManager.configure(null, null, null);
          showPage(CONFIGURE);
          Ui.message(ModeSelection.this, "Setup did not finish", message(ex), JOptionPane.ERROR_MESSAGE);
        }
      }
    }.execute();
  }

  private void startMysql() {
    showPage(PROGRESS);
    progressText.setText("Testing the MySQL connection…");
    databaseForm.initializeAsync(
        text -> progressText.setText(text),
        error -> {
          busy = false;
          showPage(CONFIGURE);
          ((CardLayout) configureCards.getLayout()).show(configureCards, "mysql");
          databaseForm.status.setText("Connection failed. Check the details and try again.");
          databaseForm.status.setForeground(new Color(183, 64, 64));
        },
        () -> showPage(READY));
  }

  private static String message(Throwable e) {
    Throwable root = e;
    while (root.getCause() != null) root = root.getCause();
    return root.getMessage();
  }

  static boolean savedMysql() { return saved("mysql"); }
  static boolean savedStandalone() { return saved("standalone"); }
  private static boolean saved(String mode) {
    try { return Files.isRegularFile(MODE) && Files.readString(MODE).trim().equals(mode); }
    catch (Exception e) { return false; }
  }

  static void save(String mode) throws Exception {
    Files.createDirectories(MODE.getParent());
    Path temp = Files.createTempFile(MODE.getParent(), "database-mode-", ".tmp");
    try {
      Files.writeString(temp, mode);
      try { Files.move(temp, MODE, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
      catch (AtomicMoveNotSupportedException e) { Files.move(temp, MODE, StandardCopyOption.REPLACE_EXISTING); }
    } finally { Files.deleteIfExists(temp); }
  }

  static void initializeStandalone() {
    JWindow splash = Ui.splash();
    splash.setVisible(true);
    new SwingWorker<Void, Void>() {
      protected Void doInBackground() throws Exception {
        DatabaseManager.standalone();
        Setup.initialize();
        return null;
      }
      protected void done() {
        splash.dispose();
        try { get(); Login.open(); }
        catch (Exception ex) {
          DatabaseManager.configure(null, null, null);
          Ui.message(null, "Library startup failed", message(ex), JOptionPane.ERROR_MESSAGE);
          new ModeSelection().setVisible(true);
        }
      }
    }.execute();
  }

  static void openMysqlSetup() {
    ModeSelection wizard = new ModeSelection();
    wizard.selectedMode = "mysql";
    wizard.standalone.setSelected(false);
    wizard.mysql.setSelected(true);
    wizard.showPage(CONFIGURE);
    ((CardLayout) wizard.configureCards.getLayout()).show(wizard.configureCards, "mysql");
    wizard.setVisible(true);
  }

  final class SelectionCard extends JPanel {
    private final String label;
    private boolean selected;
    private boolean hovered;
    private Runnable onChoose = () -> {};
    private final JLabel selectionMark = new JLabel(Ui.svgIcon("check", 20));

    SelectionCard(String label, String badge, String description, String icon, String[] benefits) {
      super(new BorderLayout(0, 10));
      this.label = label;
      setOpaque(false);
      setFocusable(true);
      setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
      setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));
      getAccessibleContext().setAccessibleName(label + (badge.isEmpty() ? "" : ", " + badge));
      getAccessibleContext().setAccessibleDescription(description + " " + String.join(", ", benefits));
      setToolTipText(description);

      JPanel head = Ui.panel(new BorderLayout(16, 0));
      JPanel iconBox = new JPanel(new GridBagLayout());
      iconBox.setOpaque(true);
      iconBox.setBackground(Theme.isDark() ? new Color(60, 52, 68) : new Color(244, 238, 249));
      iconBox.setPreferredSize(new Dimension(54, 54));
      iconBox.add(new JLabel(Ui.svgIcon(icon, 30)));
      head.add(iconBox, BorderLayout.WEST);

      JPanel words = Ui.panel(new BorderLayout(0, 5));
      JPanel titleRow = Ui.panel(new FlowLayout(FlowLayout.LEFT, 8, 0));
      JLabel title = Ui.title(label, 18);
      titleRow.add(title);
      if (!badge.isEmpty()) {
        JLabel recommended = new JLabel(badge);
        recommended.setOpaque(true);
        recommended.setForeground(Theme.isDark() ? new Color(235, 224, 242) : Ui.PURPLE);
        recommended.setBackground(Theme.isDark() ? new Color(72, 62, 82) : new Color(244, 238, 249));
        recommended.setBorder(BorderFactory.createEmptyBorder(4, 9, 4, 9));
        titleRow.add(recommended);
      }
      words.add(titleRow, BorderLayout.NORTH);
      words.add(Ui.muted(description), BorderLayout.CENTER);
      head.add(words, BorderLayout.CENTER);
      selectionMark.setHorizontalAlignment(SwingConstants.RIGHT);
      head.add(selectionMark, BorderLayout.EAST);
      add(head, BorderLayout.NORTH);

      JPanel rows = Ui.panel(new GridLayout(0, 1, 0, 5));
      for (String benefit : benefits) {
        JPanel row = Ui.panel(new BorderLayout(10, 0));
        row.add(new JLabel(Ui.svgIcon("check", 15)), BorderLayout.WEST);
        row.add(new JLabel(benefit));
        rows.add(row);
      }
      add(rows, BorderLayout.CENTER);
      addMouseListener(new MouseAdapter() {
        public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
        public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
        public void mouseClicked(MouseEvent e) { choose(); }
      });
      installClickHandlers(this);
      getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "select");
      getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "select");
      getActionMap().put("select", new AbstractAction() { public void actionPerformed(ActionEvent e) { choose(); } });
      setSelected(false);
    }

    void setOnChoose(Runnable action) { onChoose = action; }
    boolean isSelected() { return selected; }
    void setSelected(boolean value) { selected = value; selectionMark.setVisible(value); repaint(); }
    private void choose() {
      standalone.setSelected(this == standalone);
      mysql.setSelected(this == mysql);
      if (this == standalone) selectedMode = "standalone"; else selectedMode = "mysql";
      next.setText("Continue with " + ("standalone".equals(selectedMode) ? "Standalone" : "MySQL") + "  →");
      onChoose.run();
      repaint();
    }

    private void installClickHandlers(Component component) {
      if (component != this) component.addMouseListener(new MouseAdapter() {
        public void mouseEntered(MouseEvent e) { hovered = true; repaint(); }
        public void mouseExited(MouseEvent e) { hovered = false; repaint(); }
        public void mouseClicked(MouseEvent e) { choose(); }
      });
      if (component instanceof Container) for (Component child : ((Container) component).getComponents()) installClickHandlers(child);
    }

    protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics.create();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      Color fill = UIManager.getColor("Panel.background");
      if (hovered && !selected) fill = Theme.isDark() ? new Color(49, 48, 57) : new Color(251, 249, 253);
      g.setColor(Theme.isDark() ? new Color(14, 12, 20, 60) : new Color(57, 32, 75, 14));
      g.fillRoundRect(1, 4, getWidth() - 2, getHeight() - 5, 24, 24);
      g.setColor(fill);
      g.fillRoundRect(0, 0, getWidth() - 2, getHeight() - 6, 24, 24);
      g.setColor(selected ? Ui.PURPLE : Theme.isDark() ? new Color(77, 72, 84) : new Color(223, 216, 231));
      g.setStroke(new BasicStroke(selected ? 2f : hovered ? 1.5f : 1f));
      g.drawRoundRect(1, 1, getWidth() - 4, getHeight() - 8, 23, 23);
      if (hasFocus()) {
        g.setColor(Theme.isDark() ? new Color(190, 158, 212) : new Color(135, 101, 156));
        g.setStroke(new BasicStroke(1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[] {4f, 4f}, 0f));
        g.drawRoundRect(4, 4, getWidth() - 10, getHeight() - 14, 20, 20);
      }
      g.dispose();
      super.paintComponent(graphics);
    }
  }
}
