package library;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import java.awt.Color;
import java.awt.Font;
import java.awt.Window;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;

final class Theme {
  private static boolean dark;

  private Theme() {}

  static boolean isDark() {
    return dark;
  }

  static Color workspace() {
    return dark ? new Color(29, 29, 35) : new Color(242, 240, 246);
  }

  static void install() {
    apply(false);
  }

  static void dark() {
    apply(true);
  }

  private static void apply(boolean useDark) {
    if (!SwingUtilities.isEventDispatchThread())
      throw new IllegalStateException("Theme changes must run on the event dispatch thread.");
    dark = useDark;
    if (dark) FlatDarkLaf.setup();
    else FlatLightLaf.setup();

    Color panel = dark ? new Color(42, 42, 50) : Color.WHITE;
    Color field = dark ? new Color(58, 59, 64) : Color.WHITE;
    Color text = dark ? new Color(235, 232, 242) : new Color(30, 41, 59);
    Color muted = dark ? new Color(195, 188, 204) : new Color(100, 92, 111);
    UIManager.put("Component.arc", 18);
    UIManager.put("Button.arc", 16);
    UIManager.put("TextComponent.arc", 12);
    color("Panel.background", panel);
    color("Label.foreground", text);
    color("Button.background", new Color(111, 85, 128));
    color("Button.foreground", Color.WHITE);
    color("Button.hoverBackground", new Color(126, 99, 143));
    color("Button.focusedBackground", new Color(111, 85, 128));
    color("Button.pressedBackground", new Color(87, 65, 104));
    for (String type :
        new String[] {
          "TextField", "PasswordField", "TextArea", "TextPane", "EditorPane", "ComboBox"
        }) {
      color(type + ".background", field);
      color(type + ".foreground", text);
      color(type + ".inactiveForeground", muted);
    }
    color("ComboBox.disabledForeground", muted);
    color("ComboBox.selectionBackground", new Color(111, 85, 128));
    color("ComboBox.selectionForeground", Color.WHITE);
    color("Table.background", panel);
    color("Table.foreground", text);
    color("Table.alternateRowColor", dark ? new Color(50, 48, 57) : new Color(248, 246, 250));
    color("Table.selectionBackground", dark ? new Color(111, 85, 128) : new Color(224, 231, 255));
    color("Table.selectionForeground", dark ? Color.WHITE : text);
    color("TableHeader.background", panel);
    color("TableHeader.foreground", text);
    color("OptionPane.background", panel);
    color("OptionPane.messageForeground", text);
    UIManager.put("Table.rowHeight", 34);
    FontUIResource font = new FontUIResource("Segoe UI", Font.PLAIN, 14);
    for (String key :
        new String[] {
          "Label.font",
          "Button.font",
          "TextField.font",
          "PasswordField.font",
          "ComboBox.font",
          "Table.font",
          "TableHeader.font",
          "OptionPane.messageFont"
        }) UIManager.put(key, font);
    for (Window window : Window.getWindows()) {
      if (window.isDisplayable()) {
        SwingUtilities.updateComponentTreeUI(window);
        window.invalidate();
        window.validate();
        window.repaint();
      }
    }
  }

  private static void color(String key, Color value) {
    UIManager.put(key, new ColorUIResource(value));
  }
}
