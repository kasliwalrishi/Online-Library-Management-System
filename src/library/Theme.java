package library;

import java.awt.Color;
import java.awt.Font;
import javax.swing.UIManager;
import javax.swing.plaf.ColorUIResource;
import javax.swing.plaf.FontUIResource;

final class Theme {
    private Theme() {}
    static void install() {
        com.formdev.flatlaf.FlatLightLaf.setup();
        UIManager.put("Component.arc", 14);
        UIManager.put("Button.arc", 14);
        UIManager.put("TextComponent.arc", 12);
        UIManager.put("Panel.background", new ColorUIResource(248, 250, 252));
        UIManager.put("Button.background", new ColorUIResource(79, 70, 229));
        UIManager.put("Button.foreground", new ColorUIResource(Color.WHITE));
        UIManager.put("Label.foreground", new ColorUIResource(30, 41, 59));
        UIManager.put("Table.rowHeight", 34);
        UIManager.put("Table.selectionBackground", new ColorUIResource(224, 231, 255));
        UIManager.put("Table.selectionForeground", new ColorUIResource(30, 41, 59));
        FontUIResource font = new FontUIResource("Segoe UI", Font.PLAIN, 14);
        for (String key : new String[] {"Label.font", "Button.font", "TextField.font", "PasswordField.font", "Table.font", "TableHeader.font"}) UIManager.put(key, font);
    }
}
