package library;

import java.sql.SQLException;
import javax.swing.*;

final class Startup {
  static void start() {
    Theme.install();
    JWindow splash = Ui.splash();
    splash.setVisible(true);
    new SwingWorker<Void, Void>() {
      protected Void doInBackground() throws Exception {
        if (DatabaseManager.configured()) {
          try (var c = DatabaseManager.getConnection()) {
            if ("proj2_lms".equalsIgnoreCase(c.getCatalog()))
              throw new SQLException("The original proj2_lms database is protected. Select a development or new database.");
          }
        }
        return null;
      }

      protected void done() {
        splash.dispose();
        try {
          get();
          if (DatabaseManager.configured()) Login.open();
          else if (ModeSelection.savedStandalone()) ModeSelection.initializeStandalone();
          else if (ModeSelection.savedMysql()) ModeSelection.openMysqlSetup();
          else new ModeSelection().setVisible(true);
        } catch (Exception ex) {
          DatabaseManager.configure(null, null, null);
          Throwable root = ex;
          while (root.getCause() != null) root = root.getCause();
          Ui.message(null, "Library startup failed", root.getMessage(), JOptionPane.ERROR_MESSAGE);
          new ModeSelection().setVisible(true);
        }
      }
    }.execute();
  }
}
