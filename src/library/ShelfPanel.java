package library;

import java.awt.*;
import java.util.*;
import javax.swing.*;

final class ShelfPanel extends JPanel {
  private final String user, mode;
  private final Ui.Grid grid = new Ui.Grid(210, 340);
  private final JLabel status = Ui.muted("Loading...");

  ShelfPanel(String user, String mode) {
    super(new BorderLayout(0, 18));
    this.user = user;
    this.mode = mode;
    setOpaque(false);
    JPanel header = Ui.panel(new BorderLayout());
    header.add(Ui.title(mode, 24));
    header.add(Ui.button("Refresh", this::refresh), BorderLayout.EAST);
    add(header, BorderLayout.NORTH);
    add(Ui.scroll(grid));
    add(status, BorderLayout.SOUTH);
    refresh();
  }

  void refresh() {
    Ui.work(
        this,
        () -> ReadingStore.shelf(user, mode),
        rows -> {
          grid.removeAll();
          for (var r : rows) grid.add(card(r));
          status.setText(
              rows.isEmpty()
                  ? "No books here yet. Explore the Digital Library to get started."
                  : rows.size() + " titles");
          grid.revalidate();
          grid.repaint();
        });
  }

  private JPanel card(Map<String, Object> r) {
    var a = ReadingStore.map(r);
    Ui.Card card = new Ui.Card(new BorderLayout(0, 12));
    JLabel cover = CoverViews.cover(a.title(), a.externalId(), a.source(), 140, 175);
    card.add(cover, BorderLayout.NORTH);
    JPanel info = Ui.panel(new GridLayout(0, 1, 0, 5));
    info.add(new JLabel("<html><b>" + Ui.escape(a.title()) + "</b></html>"));
    info.add(Ui.muted(a.author()));
    int total = Store.num(r, "total_units"), offset = Store.num(r, "character_offset");
    JProgressBar bar = new JProgressBar(0, 100);
    bar.setValue(
        Store.bool(r, "completed")
            ? 100
            : total == 0 ? 0 : (int) Math.min(99, (long) offset * 100 / total));
    bar.setStringPainted(true);
    info.add(bar);
    card.add(info);
    JPanel actions = Ui.panel(new GridLayout(1, 2, 8, 0));
    actions.add(Ui.button("Read", () -> EbookReader.open(this, user, a)));
    actions.add(
        Ui.button(
            r.get("favourite") != null ? "Unfavourite" : "Favourite",
            () ->
                Ui.work(
                    this,
                    () -> {
                      ReadingStore.favourite(user, a.id());
                      return true;
                    },
                    v -> refresh())));
    card.add(actions, BorderLayout.SOUTH);
    return card;
  }
}
