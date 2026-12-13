package library;

import java.awt.*;
import java.sql.*;
import javax.swing.*;

public final class Login extends JFrame {
  private final JTextField user = new JTextField();
  private final JPasswordField password = new JPasswordField();
  private final JComboBox<String> role = new JComboBox<>(new String[] {"Member", "Admin"});
  private final JButton submit = new JButton("Sign in");
  private final JButton fillFirstRun = new JButton("Use first-run Admin");
  private final JLabel message = new JLabel(" ");

  static void open() {
    if (!SwingUtilities.isEventDispatchThread()) {
      SwingUtilities.invokeLater(Login::open);
      return;
    }
    Theme.install();
    new Login();
  }

  private Login() {
    super("Library | Sign in");
    setDefaultCloseOperation(EXIT_ON_CLOSE);
    setMinimumSize(new Dimension(800, 580));
    setSize(980, 680);
    setLocationRelativeTo(null);
    JPanel shell = new JPanel(new GridLayout(1, 2));
    JPanel brand = new JPanel();
    brand.setBackground(Ui.PURPLE);
    brand.setLayout(new BoxLayout(brand, BoxLayout.Y_AXIS));
    brand.setBorder(BorderFactory.createEmptyBorder(90, 55, 70, 55));
    JLabel name = new JLabel("LIBRARY / ONE");
    name.setForeground(new Color(165, 180, 252));
    name.setFont(name.getFont().deriveFont(Font.BOLD, 16f));
    JLabel headline = new JLabel("<html>Your library,<br>beautifully organised.</html>");
    headline.setForeground(Color.WHITE);
    headline.setFont(headline.getFont().deriveFont(Font.BOLD, 36f));
    JLabel caption =
        new JLabel(
            "<html>Discover books, manage loans and keep your<br>community connected in one"
                + " place.</html>");
    caption.setForeground(new Color(203, 213, 225));
    caption.setFont(caption.getFont().deriveFont(15f));
    brand.add(name);
    brand.add(Box.createVerticalStrut(90));
    brand.add(headline);
    brand.add(Box.createVerticalStrut(22));
    brand.add(caption);
    JPanel area = new JPanel(new GridBagLayout());
    area.setBackground(UIManager.getColor("Panel.background"));
    JPanel form = new JPanel();
    form.setOpaque(false);
    form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
    form.setPreferredSize(new Dimension(360, 520));
    JLabel title = new JLabel("Welcome back");
    title.setFont(title.getFont().deriveFont(Font.BOLD, 29f));
    JLabel sub = Ui.muted("Sign in to continue to your library");
    for (JComponent comp : new JComponent[] {title, sub, user, password, role, submit, message})
      comp.setAlignmentX(Component.LEFT_ALIGNMENT);
    form.add(title);
    form.add(Box.createVerticalStrut(8));
    form.add(sub);
    form.add(Box.createVerticalStrut(27));
    addField(form, "Username", user);
    addField(form, "Password", password);
    addField(form, "Sign in as", role);
    Ui.Card firstRun = new Ui.Card(new BorderLayout(10, 6));
    firstRun.setBorder(BorderFactory.createEmptyBorder(11, 13, 11, 13));
    firstRun.add(new JLabel(Ui.svgIcon("shield", 22)), BorderLayout.WEST);
    JPanel tip = Ui.panel(new GridLayout(0, 1, 0, 4));
    tip.add(new JLabel("New library? Admin sign-in: admin / admin123"));
    tip.add(Ui.muted("Choose a new password at first sign-in."));
    firstRun.add(tip, BorderLayout.CENTER);
    fillFirstRun.addActionListener(e -> {
      user.setText("admin");
      password.setText("admin123");
      role.setSelectedIndex(1);
      password.requestFocusInWindow();
    });
    fillFirstRun.setAlignmentX(Component.LEFT_ALIGNMENT);
    Ui.styleSecondary(fillFirstRun);
    firstRun.add(fillFirstRun, BorderLayout.SOUTH);
    firstRun.setAlignmentX(Component.LEFT_ALIGNMENT);
    form.add(Box.createVerticalStrut(4));
    form.add(firstRun);
    form.add(Box.createVerticalStrut(10));
    submit.setAlignmentX(Component.LEFT_ALIGNMENT);
    submit.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
    submit.setBackground(Ui.PURPLE);
    submit.setForeground(Color.WHITE);
    form.add(Box.createVerticalStrut(5));
    form.add(submit);
    form.add(Box.createVerticalStrut(8));
    message.setForeground(new Color(185, 28, 28));
    form.add(message);
    JButton register = new JButton("Create a member account");
    register.setAlignmentX(Component.LEFT_ALIGNMENT);
    register.addActionListener(e -> registration());
    form.add(register);
    submit.addActionListener(e -> authenticate());
    password.addActionListener(e -> authenticate());
    area.add(form);
    shell.add(brand);
    shell.add(area);
    setContentPane(shell);
    Ui.fitWindow(this, new Dimension(980, 680), new Dimension(800, 580));
    setLocationRelativeTo(null);
    setVisible(true);
    submit.setEnabled(false);
    message.setText("Preparing database…");
    new SwingWorker<Void, Void>() {
      protected Void doInBackground() throws Exception {
        Setup.initialize();
        return null;
      }

      protected void done() {
        try {
          get();
          message.setText(" ");
          submit.setEnabled(true);
        } catch (Exception ex) {
          message.setText("Database setup failed");
          Ui.message(Login.this, "Database setup failed", root(ex), JOptionPane.ERROR_MESSAGE);
        }
      }
    }.execute();
  }

  private static void addField(JPanel p, String label, JComponent field) {
    JLabel l = new JLabel(label);
    l.setAlignmentX(Component.LEFT_ALIGNMENT);
    p.add(l);
    p.add(Box.createVerticalStrut(5));
    field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
    p.add(field);
    p.add(Box.createVerticalStrut(12));
  }

  private static String root(Throwable t) {
    while (t.getCause() != null) t = t.getCause();
    return t.getMessage();
  }

  private void authenticate() {
    String name = user.getText().trim(), pass = new String(password.getPassword());
    boolean admin = role.getSelectedIndex() == 1;
    if (name.isEmpty() || pass.isEmpty()) {
      message.setText("Enter your username and password.");
      return;
    }
    submit.setEnabled(false);
    message.setText("Signing in…");
    new SwingWorker<Integer, Void>() {
      protected Integer doInBackground() throws Exception {
        return Auth.login(name, pass, admin);
      }

      protected void done() {
        submit.setEnabled(true);
        try {
          int result = get();
          if (result == 0) {
            message.setText("Incorrect credentials or role.");
            return;
          }
          if (result == 2) {
            changePassword(name, pass, admin);
            return;
          }
          dispose();
          new ModernDashboard(name, admin);
        } catch (Exception ex) {
          message.setText("Sign in failed.");
          Ui.message(Login.this, "Sign-in failed", root(ex), JOptionPane.ERROR_MESSAGE);
        }
      }
    }.execute();
  }

  private void changePassword(String name, String old, boolean admin) {
    String next = Ui.promptPassword(
        this, "Choose a new password", "Use 8 or more characters. You’ll use it to sign in next time.", "Set password");
    if (next == null) {
      message.setText("Password change required.");
      return;
    }
    Ui.work(
        this,
        () -> {
          Auth.changePassword(name, old, next);
          return true;
        },
        v -> {
          dispose();
          new ModernDashboard(name, admin);
        });
  }

  private void registration() {
    JTextField name = new JTextField(), email = new JTextField();
    JPasswordField pass = new JPasswordField();
    Object[] fields = {"Username", name, "Email", email, "Password (at least 8 characters)", pass};
    if (JOptionPane.showConfirmDialog(
            this, fields, "Create member account", JOptionPane.OK_CANCEL_OPTION)
        != JOptionPane.OK_OPTION) return;
    String n = name.getText().trim(),
        e = email.getText().trim(),
        p = new String(pass.getPassword());
    if (n.isEmpty()
        || !e.matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        || p.length() < 8) {
      JOptionPane.showMessageDialog(
          this, "Enter a username, valid email and password of at least 8 characters.");
      return;
    }
    Ui.work(
        this,
        () -> {
          Auth.register(n, e, p);
          return true;
        },
        v -> JOptionPane.showMessageDialog(this, "Account created. Sign in as a member."));
  }
}
