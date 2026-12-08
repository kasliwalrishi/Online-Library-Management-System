package library;

import java.awt.*;
import javax.swing.*;

final class MetadataPanel extends JPanel {
  private final String user;
  private final boolean admin;
  private final Ui.Grid grid = new Ui.Grid(220, 450);
  private final JTextField query = new JTextField();
  private final JComboBox<String> source =
      new JComboBox<>(new String[] {"Open Library", "Google Books"});
  private final JLabel status =
      Ui.muted(
          "Search titles, authors or ISBNs. Preview availability is controlled by the provider.");

  MetadataPanel(String user, boolean admin) {
    super(new BorderLayout(0, 16));
    this.user = user;
    this.admin = admin;
    setOpaque(false);
    JPanel top = Ui.panel(new BorderLayout(10, 0));
    query.putClientProperty("JTextField.placeholderText", "Title, author or ISBN");
    top.add(query);
    JPanel right = Ui.panel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    right.add(source);
    right.add(Ui.button("Search", this::search));
    top.add(right, BorderLayout.EAST);
    query.addActionListener(e -> search());
    add(top, BorderLayout.NORTH);
    add(Ui.scroll(grid));
    add(status, BorderLayout.SOUTH);
  }

  private void search() {
    String term = query.getText().trim(), selected = (String) source.getSelectedItem();
    if (term.isEmpty()) return;
    status.setText("Loading metadata...");
    Ui.work(
        this,
        () -> MetadataService.search(term, selected),
        result -> {
          grid.removeAll();
          for (var e : result.entries()) {
            Ui.Card card = new Ui.Card(new BorderLayout(0, 10));
            JTextArea detail =
                new JTextArea(
                    e.title()
                        + "\n\n"
                        + e.author()
                        + "\nISBN: "
                        + e.isbn()
                        + "\n\n"
                        + e.description());
            detail.setEditable(false);
            detail.setLineWrap(true);
            detail.setWrapStyleWord(true);
            detail.setOpaque(false);
            card.add(
                CoverViews.cover(e.title(), e.cover(), "metadata", 140, 180), BorderLayout.NORTH);
            card.add(Ui.scroll(detail));
            JPanel buttons = Ui.panel(new GridLayout(0, 1, 0, 6));
            if (!e.preview().isBlank())
              buttons.add(
                  Ui.button(
                      e.source().equals("Google Books")
                          ? "Authorized preview"
                          : "View source details",
                      () -> {
                        try {
                          MetadataService.openPreview(e.preview());
                        } catch (Exception ex) {
                          Ui.error(this, ex);
                        }
                      }));
            if (admin)
              buttons.add(
                  Ui.button(
                      "Import physical title",
                      () -> {
                        JSpinner copies = new JSpinner(new SpinnerNumberModel(1, 0, 10000, 1));
                        if (JOptionPane.showConfirmDialog(
                                this,
                                Ui.form("Number of physical copies", copies),
                                "Import title",
                                JOptionPane.OK_CANCEL_OPTION)
                            != JOptionPane.OK_OPTION) return;
                        Ui.work(
                            this,
                            () -> {
                              MetadataService.importPhysical(user, e, (int) copies.getValue());
                              return true;
                            },
                            v ->
                                JOptionPane.showMessageDialog(
                                    this, "Title imported into Physical Library."));
                      }));
            card.add(buttons, BorderLayout.SOUTH);
            grid.add(card);
          }
          grid.revalidate();
          grid.repaint();
          status.setText(
              result.entries().size()
                  + " results from "
                  + result.source()
                  + (result.cached() ? " (cached)" : "")
                  + (!result.source().equals(selected)
                      ? " - fallback; Google Books requires a working API key"
                      : ""));
        });
  }
}
