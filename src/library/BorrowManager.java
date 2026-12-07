package library;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.sql.*;
import com.github.lgooddatepicker.components.DatePicker;
import com.github.lgooddatepicker.components.DatePickerSettings;
import java.time.LocalDate;

public class BorrowManager extends JFrame {
    
    private JTextField bookTitleField, bookAuthorField;
    private DatePicker dueDateField; 
    private JButton borrowButton; 
    private String username; 
    private int bookId; 

    public BorrowManager(String username, int bookId, String bookTitle, String bookAuthor) {
        this.username = username; 
        this.bookId = bookId; 

        setTitle("Borrow Book"); 
        setSize(400, 250); 
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(new GridLayout(4, 2, 10, 10));

        JLabel titleLabel = new JLabel("Book Title:");
        bookTitleField = new JTextField(bookTitle);
        bookTitleField.setEditable(false);

        JLabel authorLabel = new JLabel("Book Author:");
        bookAuthorField = new JTextField(bookAuthor);
        bookAuthorField.setEditable(false);

        JLabel dueDateLabel = new JLabel("Due Date (YYYY-MM-DD):");
        dueDateField = createDatePicker();
        dueDateField.setDate(LocalDate.now().plusDays(14));

        borrowButton = new JButton("Borrow Book");
        borrowButton.addActionListener(new BorrowBookAction());

        add(titleLabel);
        add(bookTitleField);
        add(authorLabel);
        add(bookAuthorField);
        add(dueDateLabel);
        add(dueDateField);
        add(new JLabel());
        add(borrowButton);

        setLocationRelativeTo(null);
        setVisible(true);
    }

    static DatePicker createDatePicker() {
        DatePickerSettings settings = new DatePickerSettings();
        settings.setAllowEmptyDates(false);
        DatePicker picker = new DatePicker(settings);
        settings.setDateRangeLimits(LocalDate.now(), null);
        return picker;
    }

    private class BorrowBookAction implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            LocalDate dueDate = dueDateField.getDate();
            if (dueDate == null || dueDate.isBefore(LocalDate.now())) {
                JOptionPane.showMessageDialog(BorrowManager.this, "Select a valid due date on or after today.", "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            String dueDateText = dueDate.toString();

            try (Connection conn = DatabaseManager.getConnection()) {
                conn.setAutoCommit(false);
                String checkUserQuery = "SELECT id FROM users WHERE username = ? FOR UPDATE";
                int userId;

                try (PreparedStatement userStmt = conn.prepareStatement(checkUserQuery)) {
                    userStmt.setString(1, username);
                    try (ResultSet userRs = userStmt.executeQuery()) {
                        if (userRs.next()) {
                            userId = userRs.getInt("id");
                        } else {
                            JOptionPane.showMessageDialog(BorrowManager.this, "Username not found. Please log in again.", "Error", JOptionPane.ERROR_MESSAGE);
                            return;
                        }
                    }
                }

                String checkAvailabilityQuery = "SELECT num_of_books FROM books WHERE id = ?";
                try (PreparedStatement bookStmt = conn.prepareStatement(checkAvailabilityQuery)) {
                    bookStmt.setInt(1, bookId);

                    try (ResultSet bookRs = bookStmt.executeQuery()) {
                        if (bookRs.next()) {
                            int availableCopies = bookRs.getInt("num_of_books");
                            if (availableCopies <= 0) {
                                JOptionPane.showMessageDialog(BorrowManager.this, "Sorry, this book is not available right now!", "Error", JOptionPane.ERROR_MESSAGE);
                                return;
                            }

                            borrowBook(conn, userId, dueDateText);
                        } else {
                            JOptionPane.showMessageDialog(BorrowManager.this, "Book not found in the database!", "Error", JOptionPane.ERROR_MESSAGE);
                        }
                    }
                }
            } catch (SQLException ex) {
                JOptionPane.showMessageDialog(BorrowManager.this, "Database error: " + ex.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            }
        }

        private void borrowBook(Connection conn, int userId, String dueDateText) throws SQLException {
            try (PreparedStatement check = conn.prepareStatement("SELECT COUNT(*) FROM borrowings WHERE user_id = ? AND status IN ('borrowed','overdue')")) {
                check.setInt(1, userId);
                try (ResultSet rs = check.executeQuery()) {
                    rs.next();
                    if (rs.getInt(1) >= 3) throw new SQLException("Maximum of 3 active borrowings reached.");
                }
            }
            try (PreparedStatement check = conn.prepareStatement("SELECT COUNT(*) FROM borrowings WHERE user_id = ? AND book_id = ? AND status IN ('borrowed','overdue')")) {
                check.setInt(1, userId); check.setInt(2, bookId);
                try (ResultSet rs = check.executeQuery()) {
                    rs.next();
                    if (rs.getInt(1) != 0) throw new SQLException("You already borrowed this book.");
                }
            }
            try (PreparedStatement decrement = conn.prepareStatement("UPDATE books SET num_of_books = num_of_books - 1 WHERE id = ? AND num_of_books > 0 AND availability = 1")) {
                decrement.setInt(1, bookId);
                if (decrement.executeUpdate() != 1) throw new SQLException("This book is no longer available.");
            }
            String borrowQuery = "INSERT INTO borrowings (user_id, book_id, borrow_date, return_date, status) VALUES (?, ?, CURDATE(), ?, 'borrowed')";
            try (PreparedStatement borrowStmt = conn.prepareStatement(borrowQuery)) {
                borrowStmt.setInt(1, userId);
                borrowStmt.setInt(2, bookId);
                borrowStmt.setString(3, dueDateText);
                borrowStmt.executeUpdate();
            }

            String updateAvailabilityQuery = "UPDATE books SET availability = IF(num_of_books > 0, 1, 0) WHERE id = ?";
            try (PreparedStatement updateStmt = conn.prepareStatement(updateAvailabilityQuery)) {
                updateStmt.setInt(1, bookId);
                updateStmt.executeUpdate();
            }

            conn.commit();
            JOptionPane.showMessageDialog(BorrowManager.this, "Book borrowed successfully! Please return it by " + dueDateText);
            dispose();
        }
    }
}