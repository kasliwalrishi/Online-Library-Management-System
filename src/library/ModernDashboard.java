package library;

import java.awt.*;
import java.util.*;
import javax.swing.*;

final class ModernDashboard extends JFrame {
  private final String username;
  private final boolean admin;
  private final CardLayout layout = new CardLayout();
  private final JPanel pages = Ui.panel(layout);
  private final JPanel sidebar = new Ui.Card(new BorderLayout());
  private final JPanel nav = Ui.panel(new GridLayout(0, 1, 0, 6));
  private final Map<String, JButton> buttons = new LinkedHashMap<>();
  private final Map<String, JComponent> loaded = new HashMap<>();
  private final JLabel heading = Ui.title("Overview", 22);
  private final JTextField search = new JTextField();
  private final JPanel root = new JPanel(new BorderLayout(20, 0));

  ModernDashboard(String username, boolean admin) {
    super("Library One | " + (admin ? "Admin" : "Member"));
    this.username = username;
    this.admin = admin;
    setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    Ui.fitWindow(this, new Dimension(1440, 900), new Dimension(900, 620));
    root.setBackground(Theme.workspace());
    root.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
    sidebar.setPreferredSize(new Dimension(245, 0));
    JPanel brand = Ui.panel(new GridLayout(0, 1, 0, 8));
    brand.add(Ui.title("LIBRARY / ONE", 20));
    brand.add(Ui.muted(admin ? "Administration" : "Your reading space"));
    brand.setBorder(BorderFactory.createEmptyBorder(8, 4, 28, 4));
    sidebar.add(brand, BorderLayout.NORTH);
    JPanel mid = Ui.panel(new BorderLayout());
    mid.add(nav, BorderLayout.NORTH);
    sidebar.add(Ui.scroll(mid));
    root.add(sidebar, BorderLayout.WEST);
    addNav("Overview", "home");
    addNav("Physical Library", "book");
    addNav("Digital Library", "book");
    addNav("Library Ebooks", "book");
    addNav("Book Discovery", "book");
    addNav("Continue Reading", "book");
    addNav("Favourites", "heart");
    addNav("Reading History", "chart");
    addNav("Recommendations", "book");
    addNav(admin ? "Circulation" : "My Borrows", "book");
    addNav("Reservations", "book");
    addNav("Notifications", "book");
    if (admin) {
      addNav("Authors", "user");
      addNav("Genres", "book");
      addNav("Members", "user");
      addNav("Content Management", "book");
      addNav("Overdue Books", "chart");
      addNav("Reports & Audit", "chart");
      addNav("Settings", "book");
    }
    addNav("Profile", "user");
    JButton logout = Ui.button("Log out", this::logout);
    sidebar.add(logout, BorderLayout.SOUTH);
    JPanel content = Ui.panel(new BorderLayout(0, 20));
    Ui.Card top = new Ui.Card(new BorderLayout(20, 0));
    JPanel left = Ui.panel(new BorderLayout(15, 0));
    JPanel titleArea = Ui.panel(new FlowLayout(FlowLayout.LEFT, 8, 0));
    JButton collapse =
        Ui.button(
            "Menu",
            () -> {
              sidebar.setVisible(!sidebar.isVisible());
              root.revalidate();
            });
    titleArea.add(collapse);
    titleArea.add(heading);
    left.add(titleArea, BorderLayout.WEST);
    search.putClientProperty("JTextField.placeholderText", "Search the physical catalog...");
    search.setPreferredSize(new Dimension(300, 36));
    search.addActionListener(
        e -> {
          showPage("Physical Library");
          ((PhysicalCatalog) loaded.get("Physical Library")).search(search.getText());
        });
    left.add(search);
    top.add(left);
    JButton profile = Ui.button(username + "  v", () -> {});
    profile.setIcon(Ui.icon("user"));
    JPopupMenu menu = new JPopupMenu();
    JMenuItem my = new JMenuItem("My profile"),
        theme = new JMenuItem("Switch light / dark"),
        out = new JMenuItem("Log out");
    my.addActionListener(e -> showPage("Profile"));
    theme.addActionListener(e -> switchTheme());
    out.addActionListener(e -> logout());
    JMenuItem about = new JMenuItem("About Library One");
    about.addActionListener(e -> Ui.about(this));
    menu.add(my);
    menu.add(theme);
    menu.add(about);
    menu.addSeparator();
    menu.add(out);
    profile.addActionListener(e -> menu.show(profile, 0, profile.getHeight()));
    top.add(profile, BorderLayout.EAST);
    content.add(top, BorderLayout.NORTH);
    content.add(pages);
    root.add(content);
    setContentPane(root);
    showPage("Overview");
    setVisible(true);
  }

  private void addNav(String title, String icon) {
    JButton b = Ui.button(title, () -> showPage(title));
    b.setIcon(Ui.icon(icon));
    b.setHorizontalAlignment(SwingConstants.LEFT);
    b.setMargin(new Insets(7, 10, 7, 10));
    b.setBorderPainted(false);
    b.setBackground(new Color(UIManager.getColor("Panel.background").getRGB()));
    b.setForeground(Ui.MUTED);
    buttons.put(title, b);
    nav.add(b);
  }

  void showPage(String name) {
    for (var e : buttons.entrySet()) {
      boolean selected = e.getKey().equals(name);
      e.getValue()
          .setBackground(
              selected ? Ui.PURPLE : new Color(UIManager.getColor("Panel.background").getRGB()));
      e.getValue()
          .setForeground(
              selected ? Color.WHITE : Theme.isDark() ? new Color(205, 198, 216) : Ui.MUTED);
      e.getValue()
          .putClientProperty(
              "FlatLaf.style",
              selected
                  ? "hoverBackground:#7E638F;focusedBackground:#6F5580"
                  : Theme.isDark()
                      ? "hoverBackground:#48424D;focusedBackground:#48424D"
                      : "hoverBackground:#EEEAF3;focusedBackground:#EEEAF3");
    }
    heading.setText(name);
    JComponent page = loaded.get(name);
    if (page == null) {
      switch (name) {
        case "Overview":
          page = new OverviewPanel(username, admin);
          break;
        case "Physical Library":
          page = new PhysicalCatalog(username, admin);
          break;
        case "Digital Library":
          page = new DigitalLibrary(username);
          break;
        case "Book Discovery":
          page = new MetadataPanel(username, admin);
          break;
        case "Library Ebooks":
        case "Recommendations":
        case "Continue Reading":
        case "Favourites":
          page = new ShelfPanel(username, name);
          break;
        case "Reading History":
          page = new ShelfPanel(username, "History");
          break;
        case "Notifications":
          page = new NotificationPanel(username);
          break;
        case "Profile":
          page = new ProfilePanel(username);
          break;
        case "Settings":
          page = new PolicyPanel(username);
          break;
        case "Authors":
          page = new TaxonomyPanel(username, true);
          break;
        case "Genres":
          page = new TaxonomyPanel(username, false);
          break;
        case "Members":
          page = new AdminPanel(username, "Members");
          break;
        case "Content Management":
          page = new AdminPanel(username, "Content");
          break;
        case "Reports & Audit":
          page = new AdminPanel(username, "Reports");
          break;
        default:
          page = new ActivityPanel(username, admin, name);
      }
      loaded.put(name, page);
      pages.add(page, name);
    } else {
      if (page instanceof OverviewPanel p) p.refresh();
      if (page instanceof PhysicalCatalog p) p.refresh();
      if (page instanceof ShelfPanel p) p.refresh();
      if (page instanceof ActivityPanel p) p.refresh();
      if (page instanceof AdminPanel p) p.refresh();
      if (page instanceof NotificationPanel p) p.refresh();
    }
    layout.show(pages, name);
  }

  void switchTheme() {
    if (Theme.isDark()) Theme.install();
    else Theme.dark();
    root.setBackground(Theme.workspace());
    showPage(heading.getText());
    root.revalidate();
    root.repaint();
  }

  void logout() {
    if (!SwingUtilities.isEventDispatchThread()) {
      SwingUtilities.invokeLater(this::logout);
      return;
    }
    for (Window w : getOwnedWindows())
      w.dispatchEvent(new java.awt.event.WindowEvent(w, java.awt.event.WindowEvent.WINDOW_CLOSING));
    dispose();
    Login.open();
  }
}
