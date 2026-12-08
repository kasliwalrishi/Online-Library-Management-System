package library;

import java.awt.*;
import javax.swing.*;
import javax.swing.table.*;

final class TablePage extends JPanel {
  private final JTable table;
  private final JLabel position = new JLabel();
  private int page;
  private TableRowSorter<TableModel> sorter;

  TablePage(JTable table) {
    super(new BorderLayout(0, 12));
    this.table = table;
    setOpaque(false);
    table.setRowHeight(34);
    table.setDefaultRenderer(
        Object.class,
        new DefaultTableCellRenderer() {
          public Component getTableCellRendererComponent(
              JTable t, Object value, boolean selected, boolean focus, int row, int column) {
            super.getTableCellRendererComponent(t, value, selected, focus, row, column);
            setToolTipText(value == null ? null : value.toString());
            if (!selected) {
              String status = String.valueOf(value);
              setForeground(UIManager.getColor("Table.foreground"));
              setBackground(
                  row % 2 == 0
                      ? UIManager.getColor("Table.background")
                      : UIManager.getColor("Table.alternateRowColor"));
              if (status.equals("overdue") || status.equals("cancelled"))
                setForeground(new Color(185, 62, 92));
              if (status.equals("returned") || status.equals("fulfilled"))
                setForeground(new Color(28, 135, 101));
            }
            setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            return this;
          }
        });
    add(Ui.scroll(table));
    JPanel footer = Ui.panel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    footer.add(
        Ui.button(
            "Previous",
            () -> {
              if (page > 0) {
                page--;
                filter();
              }
            }));
    footer.add(position);
    footer.add(
        Ui.button(
            "Next",
            () -> {
              if ((page + 1) * 25 < table.getModel().getRowCount()) {
                page++;
                filter();
              }
            }));
    add(footer, BorderLayout.SOUTH);
  }

  void model(DefaultTableModel model) {
    page = 0;
    table.setModel(model);
    sorter = new TableRowSorter<>(model);
    table.setRowSorter(sorter);
    filter();
  }

  private void filter() {
    int size = table.getModel().getRowCount();
    sorter.setRowFilter(
        new RowFilter<>() {
          public boolean include(Entry<? extends TableModel, ? extends Integer> e) {
            int i = e.getIdentifier();
            return i >= page * 25 && i < (page + 1) * 25;
          }
        });
    position.setText(
        size == 0
            ? "No records"
            : "Rows " + (page * 25 + 1) + " - " + Math.min(size, (page + 1) * 25) + " of " + size);
  }
}
