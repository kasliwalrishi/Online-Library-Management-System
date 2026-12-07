package library;

public class Library {
    public static void main(String[] args) {
     javax.swing.SwingUtilities.invokeLater(() -> { Theme.install(); new Login(); });
    }
}


