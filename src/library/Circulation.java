package library;

import java.math.BigDecimal;
import java.sql.*;
import java.time.*;
import java.util.*;

final class Circulation {
  record Policy(int limit, int days, int renewals, BigDecimal fee) {}

  static Policy policy(Connection c) throws SQLException {
    var r = Store.rows(c, "SELECT * FROM library_policy WHERE id=1").get(0);
    return new Policy(
        Store.num(r, "borrow_limit"),
        Store.num(r, "loan_days"),
        Store.num(r, "renewal_limit"),
        (BigDecimal) r.get("daily_fee"));
  }

  static Policy policy() throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      return policy(c);
    }
  }

  static void validateDueDate(LocalDate due, Policy policy, LocalDate today) throws SQLException {
    if (due == null) throw new SQLException("Choose a return date.");
    if (policy == null || policy.days < 0)
      throw new SQLException("The library borrowing period is not configured correctly.");
    if (due.isBefore(today) || due.isAfter(today.plusDays(policy.days)))
      throw new SQLException(
          "Choose a return date from today through "
              + today.plusDays(policy.days)
              + " (the current maximum is "
              + policy.days
              + " days).");
  }

  static void borrow(String username, int book, LocalDate due) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
      c.setAutoCommit(false);
      try {
        var user = Store.require(c, username, false);
        Store.rows(c, "SELECT id FROM users WHERE id=? FOR UPDATE", user.id());
        Policy policy = policy(c);
        validateDueDate(due, policy, LocalDate.now());
        var b = Store.rows(c, "SELECT * FROM books WHERE id=? FOR UPDATE", book);
        if (b.isEmpty()
            || Store.bool(b.get(0), "archived")
            || !Store.bool(b.get(0), "availability")
            || Store.num(b.get(0), "num_of_books") < 1)
          throw new SQLException("This book is unavailable.");
        var active =
            Store.rows(
                c,
                "SELECT book_id FROM borrowings WHERE user_id=? AND status IN"
                    + " ('borrowed','overdue')",
                user.id());
        if (active.size() >= policy.limit) throw new SQLException("Borrowing limit reached.");
        for (var a : active)
          if (Store.num(a, "book_id") == book)
            throw new SQLException("You already have this book.");
        var queue =
            Store.rows(
                c,
                "SELECT id,user_id FROM reservations WHERE book_id=? AND status='waiting' ORDER BY"
                    + " id LIMIT 1 FOR UPDATE",
                book);
        if (!queue.isEmpty() && Store.num(queue.get(0), "user_id") != user.id())
          throw new SQLException("A member ahead of you has reserved this book.");
        Store.update(c, "UPDATE books SET num_of_books=num_of_books-1 WHERE id=?", book);
        Store.update(c, "UPDATE books SET availability=(num_of_books>0) WHERE id=?", book);
        Store.update(
            c,
            "INSERT INTO borrowings(user_id,book_id,borrow_date,return_date,status,fee_rate) VALUES"
                + " (?,?,CURDATE(),?,'borrowed',?)",
            user.id(),
            book,
            java.sql.Date.valueOf(due),
            policy.fee);
        Store.update(
            c,
            "UPDATE reservations SET status='fulfilled' WHERE user_id=? AND book_id=? AND"
                + " status='waiting'",
            user.id(),
            book);
        Store.audit(c, username, "Borrow", Integer.toString(book));
        c.commit();
      } catch (Exception e) {
        c.rollback();
        if (e instanceof SQLException) throw (SQLException) e;
        throw new SQLException(e);
      }
    }
  }

  static void issue(String admin, String member, int book, LocalDate due) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      Store.require(c, admin, true);
    }
    borrow(member, book, due);
    try (Connection c = DatabaseManager.getConnection()) {
      Store.audit(c, admin, "Issue on behalf", member + ": " + book);
    }
  }

  static void returnLoan(String username, int loan) throws SQLException {
    loanAction(username, loan, false);
  }

  static void renew(String username, int loan) throws SQLException {
    loanAction(username, loan, true);
  }

  private static void loanAction(String username, int loan, boolean renew) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
      c.setAutoCommit(false);
      try {
        var user = Store.require(c, username, false);
        var initial = Store.rows(c, "SELECT book_id,user_id FROM borrowings WHERE id=?", loan);
        if (initial.isEmpty()) throw new SQLException("Loan not found.");
        int owner = Store.num(initial.get(0), "user_id"),
            book = Store.num(initial.get(0), "book_id");
        if (!user.admin() && owner != user.id())
          throw new SQLException("This loan belongs to another member.");
        Store.rows(c, "SELECT id FROM users WHERE id=? FOR UPDATE", owner);
        Store.rows(c, "SELECT id FROM books WHERE id=? FOR UPDATE", book);
        var r = Store.rows(c, "SELECT * FROM borrowings WHERE id=? FOR UPDATE", loan).get(0);
        if ("returned".equals(Store.str(r, "status")))
          throw new SQLException("This loan is already returned.");
        if (renew) {
          Policy p = policy(c);
          if (((java.sql.Date) r.get("return_date")).toLocalDate().isBefore(LocalDate.now()))
            throw new SQLException("Overdue loans cannot be renewed.");
          if (Store.num(r, "renewals") >= p.renewals)
            throw new SQLException("Renewal limit reached.");
          if (!Store.rows(
                  c, "SELECT id FROM reservations WHERE book_id=? AND status='waiting'", book)
              .isEmpty()) throw new SQLException("This book has a reservation queue.");
          Store.update(
              c,
              "UPDATE borrowings SET return_date=?,renewals=renewals+1 WHERE id=?",
              java.sql.Date.valueOf(((java.sql.Date) r.get("return_date")).toLocalDate().plusDays(7)),
              loan);
        } else {
          Store.update(
              c, "UPDATE borrowings SET status='returned',returned_at=CURDATE() WHERE id=?", loan);
          Store.update(
              c, "UPDATE books SET num_of_books=num_of_books+1,availability=TRUE WHERE id=?", book);
        }
        Store.audit(c, username, renew ? "Renew" : "Return", Integer.toString(loan));
        c.commit();
      } catch (SQLException e) {
        c.rollback();
        throw e;
      }
    }
  }

  static void reserve(String username, int book) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      c.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
      c.setAutoCommit(false);
      try {
        var u = Store.require(c, username, false);
        Store.rows(c, "SELECT id FROM users WHERE id=? FOR UPDATE", u.id());
        var rows = Store.rows(c, "SELECT * FROM books WHERE id=? FOR UPDATE", book);
        if (rows.isEmpty() || Store.bool(rows.get(0), "archived"))
          throw new SQLException("Book unavailable.");
        if (Store.num(rows.get(0), "num_of_books") > 0 && Store.bool(rows.get(0), "availability"))
          throw new SQLException("Copies are available. Borrow instead.");
        if (!Store.rows(
                c,
                "SELECT id FROM borrowings WHERE user_id=? AND book_id=? AND status<>'returned'",
                u.id(),
                book)
            .isEmpty()) throw new SQLException("You already have this book.");
        if (!Store.rows(
                c,
                "SELECT id FROM reservations WHERE user_id=? AND book_id=? AND status='waiting'",
                u.id(),
                book)
            .isEmpty()) throw new SQLException("Already reserved.");
        Store.update(c, "INSERT INTO reservations(user_id,book_id) VALUES (?,?)", u.id(), book);
        Store.audit(c, username, "Reserve", Integer.toString(book));
        c.commit();
      } catch (SQLException e) {
        c.rollback();
        throw e;
      }
    }
  }

  static void cancel(String username, int id) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      var u = Store.require(c, username, false);
      if (Store.update(
              c,
              "UPDATE reservations SET status='cancelled' WHERE id=? AND user_id=? AND"
                  + " status='waiting'",
              id,
              u.id())
          != 1) throw new SQLException("Reservation cannot be cancelled.");
    }
  }
}
