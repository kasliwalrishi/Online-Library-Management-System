package library;

import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.Properties;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/** The MySQL connection form used by the first-run onboarding flow. */
final class DatabaseWizard extends JPanel {
  final JTextField host = new JTextField("localhost"),
      port = new JTextField("3306"),
      database = new JTextField("library_one"),
      user = new JTextField();
  final JPasswordField password = new JPasswordField();
  private final char passwordEcho = password.getEchoChar();
  final JCheckBox remember = new JCheckBox("Remember on this Windows account (DPAPI)");
  final JButton connect = new JButton("Test connection");
  final JToggleButton showPassword = new JToggleButton("Show");
  final JLabel status = new JLabel("Not tested yet");
  private static final Path CONFIG = AppPaths.data().resolve("connection.properties");
  private static final Color SUCCESS = new Color(28, 132, 83), FAILURE = new Color(183, 64, 64);

  DatabaseWizard() {
    super(new BorderLayout(0, 8));
    setOpaque(false);
    load();
    add(buildFields(), BorderLayout.CENTER);
    add(buildStatus(), BorderLayout.NORTH);
    remember.setEnabled(WindowsCredentials.available());
    wireInputs();
  }

  private JPanel buildFields() {
    JPanel form = new JPanel(new GridBagLayout());
    form.setOpaque(false);
    form.setBorder(BorderFactory.createEmptyBorder(2, 0, 2, 0));
    GridBagConstraints c = new GridBagConstraints();
    c.insets = new Insets(2, 0, 2, 10);
    c.anchor = GridBagConstraints.WEST;
    c.fill = GridBagConstraints.HORIZONTAL;
    c.weightx = 0;
    int row = 0;
    addField(form, c, row++, "MySQL host", host);
    addField(form, c, row++, "Port", port);
    addField(form, c, row++, "Database name", database);
    addField(form, c, row++, "Username", user);
    JPanel secret = new JPanel(new BorderLayout(8, 0));
    secret.setOpaque(false);
    secret.add(password, BorderLayout.CENTER);
    showPassword.setToolTipText("Show or hide the password on screen");
    showPassword.getAccessibleContext().setAccessibleName("Show password");
    secret.add(showPassword, BorderLayout.EAST);
    addField(form, c, row++, "Password", secret);

    JPanel save = Ui.panel(new BorderLayout(8, 0));
    save.add(new JLabel(Ui.svgIcon("shield", 22)), BorderLayout.WEST);
    JPanel saveText = Ui.panel(new GridLayout(0, 1, 0, 4));
    saveText.add(remember);
    saveText.add(Ui.muted(WindowsCredentials.available()
        ? "If selected, Windows protects the saved password for this account."
        : "Password storage is unavailable; it will be requested each launch."));
    save.add(saveText);
    c.gridx = 1;
    c.gridy = row;
    c.gridwidth = 2;
    c.weightx = 1;
    form.add(save, c);
    c.gridx = 0;
    c.gridy = row + 1;
    c.gridwidth = 3;
    c.weighty = 1;
    c.fill = GridBagConstraints.VERTICAL;
    form.add(Box.createGlue(), c);
    return form;
  }

  private static void addField(JPanel form, GridBagConstraints c, int row, String label, JComponent field) {
    JLabel caption = new JLabel(label);
    caption.setFont(caption.getFont().deriveFont(Font.BOLD, 13f));
    caption.setLabelFor(field);
    c.gridx = 0;
    c.gridy = row;
    c.gridwidth = 1;
    c.weightx = 0;
    c.insets = new Insets(2, 0, 2, 12);
    form.add(caption, c);
    c.gridx = 1;
    c.weightx = 1;
    c.insets = new Insets(2, 0, 2, 0);
    field.setPreferredSize(new Dimension(280, 32));
    form.add(field, c);
  }

  private JPanel buildStatus() {
    JPanel bottom = Ui.panel(new BorderLayout(12, 0));
    bottom.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
    bottom.setBackground(Theme.workspace());
    JPanel left = Ui.panel(new BorderLayout(9, 0));
    JLabel dot = new JLabel("●");
    dot.setName("connectionStatusIcon");
    dot.setForeground(Ui.mutedColor());
    status.setName("connectionStatus");
    left.add(dot, BorderLayout.WEST);
    left.add(status);
    bottom.add(left, BorderLayout.CENTER);
    Ui.styleSecondary(connect);
    connect.addActionListener(e -> testConnection());
    return bottom;
  }

  private void wireInputs() {
    showPassword.addActionListener(e -> {
      password.setEchoChar(showPassword.isSelected() ? (char) 0 : passwordEcho);
      showPassword.setText(showPassword.isSelected() ? "Hide" : "Show");
    });
    DocumentListener changed = new DocumentListener() {
      private void reset() { status.setText("Connection details changed; test again before setup."); status.setForeground(Ui.mutedColor()); status.putClientProperty("connectionState", "idle"); }
      public void insertUpdate(DocumentEvent e) { reset(); }
      public void removeUpdate(DocumentEvent e) { reset(); }
      public void changedUpdate(DocumentEvent e) { reset(); }
    };
    for (JTextField field : new JTextField[] {host, port, database, user}) field.getDocument().addDocumentListener(changed);
    password.getDocument().addDocumentListener(changed);
  }

  private void setStatus(String text, Color color, String state) {
    status.setText(text);
    status.setForeground(color);
    status.putClientProperty("connectionState", state);
    Component parent = status.getParent();
    if (parent instanceof Container) {
      for (Component c : ((Container) parent).getComponents())
        if ("connectionStatusIcon".equals(c.getName())) {
          c.setForeground(color);
          if (c instanceof JLabel) ((JLabel) c).setText("success".equals(state) ? "✓" : "error".equals(state) ? "!" : "●");
        }
    }
  }

  void testConnection() {
    ConnectionInfo info;
    try {
      info = readForm();
    } catch (IllegalArgumentException ex) {
      setStatus(ex.getMessage(), FAILURE, "error");
      return;
    }
    connect.setEnabled(false);
    setStatus("Testing the database connection…", Ui.mutedColor(), "testing");
    new SwingWorker<Void, Void>() {
      protected Void doInBackground() throws Exception {
        try (Connection c = DriverManager.getConnection(info.url(), info.user(), info.password())) {
          if (!info.database().equalsIgnoreCase(c.getCatalog()))
            throw new SQLException("Connected to an unexpected database.");
        }
        return null;
      }

      protected void done() {
        connect.setEnabled(true);
        try {
          get();
          setStatus("Connection successful. Continue to initialize the library.", SUCCESS, "success");
        } catch (Exception ex) {
          setStatus("Connection failed. Check the host, database and account.", FAILURE, "error");
        }
      }
    }.execute();
  }

  void initializeAsync(Consumer<String> update, Consumer<Throwable> failure, Runnable success) {
    final ConnectionInfo info;
    try {
      info = readForm();
    } catch (IllegalArgumentException ex) {
      failure.accept(ex);
      return;
    }
    update.accept("Testing the MySQL connection…");
    connect.setEnabled(false);
    new SwingWorker<Void, String>() {
      protected Void doInBackground() throws Exception {
        DatabaseManager.configure(info.url(), info.user(), info.password());
        try (Connection c = DatabaseManager.getConnection()) {
          if (!info.database().equalsIgnoreCase(c.getCatalog()))
            throw new SQLException("Connected to an unexpected database.");
        }
        publish("Preparing additive database tables…");
        Setup.initialize();
        publish("Saving the selected connection settings…");
        saveSettings(info);
        ModeSelection.save("mysql");
        return null;
      }

      protected void process(java.util.List<String> messages) {
        if (!messages.isEmpty()) update.accept(messages.get(messages.size() - 1));
      }

      protected void done() {
        connect.setEnabled(true);
        try {
          get();
          password.setText("");
          success.run();
        } catch (Exception ex) {
          DatabaseManager.configure(null, null, null);
          Throwable root = ex;
          while (root.getCause() != null) root = root.getCause();
          setStatus("Connection failed. Review the details and try again.", FAILURE, "error");
          failure.accept(root);
        }
      }
    }.execute();
  }

  private ConnectionInfo readForm() {
    String h = host.getText().trim(), p = port.getText().trim(), db = database.getText().trim(), u = user.getText().trim();
    if (!h.matches("[a-zA-Z0-9.:-]{1,253}") || !p.matches("[0-9]{1,5}")
        || Integer.parseInt(p) < 1 || Integer.parseInt(p) > 65535
        || !db.matches("[a-zA-Z0-9_]{1,64}") || u.isBlank())
      throw new IllegalArgumentException("Enter a valid host, port, database name and username.");
    if (db.equalsIgnoreCase("proj2_lms"))
      throw new IllegalArgumentException("The original proj2_lms database is protected. Choose another database.");
    String url = "jdbc:mysql://" + h + ":" + p + "/" + db + "?connectTimeout=5000&socketTimeout=12000";
    return new ConnectionInfo(h, p, db, u, new String(password.getPassword()), url);
  }

  private void saveSettings(ConnectionInfo info) throws IOException {
    Properties p = new Properties();
    p.setProperty("host", info.host());
    p.setProperty("port", info.port());
    p.setProperty("database", info.database());
    p.setProperty("user", info.user());
    if (remember.isSelected() && WindowsCredentials.available())
      p.setProperty("protectedPassword", WindowsCredentials.protect(info.password()));
    Files.createDirectories(CONFIG.getParent());
    Path temp = Files.createTempFile(CONFIG.getParent(), "connection-", ".tmp");
    try {
      try (OutputStream out = Files.newOutputStream(temp)) {
        p.store(out, "Library One connection");
      }
      try {
        Files.move(temp, CONFIG, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
      } catch (AtomicMoveNotSupportedException ex) {
        Files.move(temp, CONFIG, StandardCopyOption.REPLACE_EXISTING);
      }
    } finally {
      Files.deleteIfExists(temp);
    }
  }

  private void load() {
    Path source = Files.isRegularFile(CONFIG) ? CONFIG : AppPaths.legacy().resolve("connection.properties");
    if (!Files.isRegularFile(source)) return;
    Properties p = new Properties();
    try (InputStream in = Files.newInputStream(source)) {
      p.load(in);
      host.setText(p.getProperty("host", "localhost"));
      port.setText(p.getProperty("port", "3306"));
      database.setText(p.getProperty("database", "library_one"));
      user.setText(p.getProperty("user", ""));
      String saved = p.getProperty("protectedPassword");
      if (saved != null && WindowsCredentials.available()) {
        try { password.setText(WindowsCredentials.unprotect(saved)); }
        catch (RuntimeException ex) { status.setText("Saved password could not be unlocked. Enter it again."); }
      }
    } catch (IOException ignored) {
      status.setText("Saved settings could not be loaded. Enter them again.");
    }
  }

  void clearPassword() { password.setText(""); showPassword.setSelected(false); showPassword.setText("Show"); }

  private record ConnectionInfo(String host, String port, String database, String user, String password, String url) {}
}
