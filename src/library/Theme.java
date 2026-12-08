package library;

import java.awt.Color;
import java.awt.Font;
import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;

final class Theme {
  private Theme() {}

  static void dark() {
    com.formdev.flatlaf.FlatDarkLaf.setup();
    UIManager.put("Panel.background", new ColorUIResource(42, 42, 50));
    UIManager.put("Label.foreground", new ColorUIResource(235, 232, 242));
    UIManager.put("Table.background", new ColorUIResource(42, 42, 50));
    UIManager.put("Table.foreground", new ColorUIResource(235, 232, 242));
    UIManager.put("Table.alternateRowColor", new ColorUIResource(50, 48, 57));
    UIManager.put("Table.selectionBackground", new ColorUIResource(111, 85, 128));
    UIManager.put("Table.selectionForeground", new ColorUIResource(Color.WHITE));
  }

  static void install() {
    com.formdev.flatlaf.FlatLightLaf.setup();
    UIManager.put("Component.arc", 18);
    UIManager.put("Button.arc", 16);
    UIManager.put("TextComponent.arc", 12);
    UIManager.put("Panel.background", new ColorUIResource(255, 255, 255));
    UIManager.put("Button.background", new ColorUIResource(111, 85, 128));
    UIManager.put("Button.foreground", new ColorUIResource(Color.WHITE));
    UIManager.put("Button.hoverBackground", new ColorUIResource(126, 99, 143));
    UIManager.put("Button.focusedBackground", new ColorUIResource(111, 85, 128));
    UIManager.put("Button.pressedBackground", new ColorUIResource(87, 65, 104));
    UIManager.put("Label.foreground", new ColorUIResource(30, 41, 59));
    UIManager.put("Table.rowHeight", 34);
    UIManager.put("Table.background", new ColorUIResource(255, 255, 255));
    UIManager.put("Table.foreground", new ColorUIResource(30, 41, 59));
    UIManager.put("Table.alternateRowColor", new ColorUIResource(248, 246, 250));
    UIManager.put("Table.selectionBackground", new ColorUIResource(224, 231, 255));
    UIManager.put("Table.selectionForeground", new ColorUIResource(30, 41, 59));
    FontUIResource font = new FontUIResource("Segoe UI", Font.PLAIN, 14);
    for (String key :
        new String[] {
          "Label.font",
          "Button.font",
          "TextField.font",
          "PasswordField.font",
          "Table.font",
          "TableHeader.font"
        }) UIManager.put(key, font);
  }
}
