package library;

import java.awt.*;
import java.awt.event.*;
import javax.swing.*;

final class DigitalLibrary extends JPanel {
  private final String username;
  private final JTextField query = new JTextField();
  private final JLabel status = new JLabel("Search public-domain books to begin.");
  private final Ui.Grid results = new Ui.Grid(210, 350);
  private final JButton previous = new JButton("Previous"),
      next = new JButton("Next"),
      find = new JButton("Search");
  private int page = 1;
  private String term = "";
  private String provider = "Project Gutenberg OPDS";
  private static final java.util.concurrent.ExecutorService COVER_DOWNLOADS =
      java.util.concurrent.Executors.newFixedThreadPool(
          3,
          task -> {
            Thread thread = new Thread(task, "library-covers");
            thread.setDaemon(true);
            return thread;
          });

  DigitalLibrary(String username) {
    super(new BorderLayout(0, 16));
    this.username = username;
    setOpaque(false);
    JPanel header = new JPanel(new BorderLayout(10, 10));
    header.setOpaque(false);
    JLabel intro =
        new JLabel(
            "<html><b>Digital Library</b><br>Search Gutenberg and Gutendex. Check rights in your"
                + " location.</html>");
    header.add(intro, BorderLayout.NORTH);
    JPanel search = new JPanel(new BorderLayout(8, 0));
    search.setOpaque(false);
    query.putClientProperty("JTextField.placeholderText", "Search by title or author");
    search.add(query);
    JPanel searchActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    searchActions.setOpaque(false);
    searchActions.add(find);
    JButton byId = new JButton("Open Gutenberg ID");
    byId.addActionListener(e -> openById());
    searchActions.add(byId);
    search.add(searchActions, BorderLayout.EAST);
    header.add(search);
    add(header, BorderLayout.NORTH);
    results.setOpaque(false);
    JScrollPane scroll = new JScrollPane(results);
    scroll.setBorder(null);
    scroll.getViewport().setOpaque(false);
    scroll.setOpaque(false);
    add(scroll);
    JPanel footer = new JPanel(new BorderLayout());
    footer.setOpaque(false);
    footer.add(status);
    JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT));
    controls.setOpaque(false);
    controls.add(previous);
    controls.add(next);
    footer.add(controls, BorderLayout.EAST);
    add(footer, BorderLayout.SOUTH);
    previous.setEnabled(false);
    next.setEnabled(false);
    find.addActionListener(
        e -> {
          term = query.getText().trim();
          page = 1;
          provider = "Project Gutenberg OPDS";
          load();
        });
    query.addActionListener(e -> find.doClick());
    previous.addActionListener(
        e -> {
          if (page > 1) {
            page--;
            load();
          }
        });
    next.addActionListener(
        e -> {
          page++;
          load();
        });
    search("");
  }

  private void load() {
    find.setEnabled(false);
    previous.setEnabled(false);
    next.setEnabled(false);
    status.setText("Loading books…");
    final int requestedPage = page;
    final String requestedTerm = term;
    final String requestedProvider = provider;
    new SwingWorker<DigitalService.Page, Void>() {
      protected DigitalService.Page doInBackground() throws Exception {
        return DigitalService.search(requestedTerm, requestedPage, requestedProvider);
      }

      protected void done() {
        find.setEnabled(true);
        try {
          DigitalService.Page data = get();
          provider = data.source();
          results.removeAll();
          for (DigitalService.Book b : data.books()) results.add(bookCard(b));
          results.revalidate();
          results.repaint();
          previous.setEnabled(page > 1);
          next.setEnabled(data.hasNext());
          status.setText(
              "Page "
                  + page
                  + " · "
                  + data.books().size()
                  + " titles - "
                  + data.source()
                  + (data.cached() ? " · offline cache" : ""));
        } catch (Exception ex) {
          previous.setEnabled(page > 1);
          status.setText("Could not load this page. Try again or search a cached page.");
          JOptionPane.showMessageDialog(
              DigitalLibrary.this, root(ex), "Digital library", JOptionPane.ERROR_MESSAGE);
        }
      }
    }.execute();
  }

  private JPanel bookCard(DigitalService.Book b) {
    Ui.Card card = new Ui.Card(new BorderLayout(0, 10));
    card.add(CoverViews.cover(b.title(), b.id(), "gutenberg", 140, 180), BorderLayout.NORTH);
    JPanel info = Ui.panel(new GridLayout(0, 1, 0, 4));
    info.add(new JLabel("<html><b>" + Ui.escape(b.title()) + "</b></html>"));
    info.add(Ui.muted(b.author()));
    info.add(Ui.muted("Gutenberg text edition"));
    card.add(info);
    JPanel buttons = Ui.panel(new GridLayout(1, 2, 8, 0));
    buttons.add(Ui.button("Read", () -> open(b)));
    buttons.add(
        Ui.button(
            "Favourite",
            () ->
                Ui.work(
                    this,
                    () -> {
                      var a = ReadingStore.register(username, b);
                      ReadingStore.favourite(username, a.id());
                      return true;
                    },
                    v -> status.setText("Favourites updated"))));
    card.add(buttons, BorderLayout.SOUTH);
    return card;
  }

  void search(String text) {
    query.setText(text);
    term = text;
    page = 1;
    provider = "Project Gutenberg OPDS";
    load();
  }

  private void openById() {
    String id = JOptionPane.showInputDialog(this, "Project Gutenberg book ID (for example, 1342):");
    if (id == null) return;
    id = id.trim();
    if (!id.matches("[1-9][0-9]{0,7}")) {
      JOptionPane.showMessageDialog(this, "Enter a numeric Gutenberg book ID.");
      return;
    }
    open(
        new DigitalService.Book(
            id,
            "Gutenberg #" + id,
            "Project Gutenberg",
            "https://www.gutenberg.org/ebooks/" + id + ".txt.utf-8"));
  }

  private void open(DigitalService.Book b) {
    Ui.work(
        this, () -> ReadingStore.register(username, b), a -> EbookReader.open(this, username, a));
  }

  private static String root(Throwable e) {
    while (e.getCause() != null) e = e.getCause();
    return e.getMessage();
  }
}
