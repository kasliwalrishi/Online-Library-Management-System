package library;
import java.sql.*;
public class DigitalDatabaseTest {
    public static void main(String[] args) throws Exception {
        Setup.initialize();
        var book = new DigitalService.Book("qa-1342", "Test book", "Test author", "https://www.gutenberg.org/files/1342/1342-0.txt");
        int copiesBefore;
        try(Connection c=DatabaseManager.getConnection();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT SUM(num_of_books) FROM books")){r.next();copiesBefore=r.getInt(1);}
        if(DigitalService.loadPosition("user",book)!=0)throw new AssertionError("Unexpected starting position");
        DigitalService.savePosition("user",book,31415);
        if(DigitalService.loadPosition("user",book)!=31415)throw new AssertionError("Position not restored");
        DigitalService.savePosition("user",book,31415);
        Setup.initialize();
        try(Connection c=DatabaseManager.getConnection();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT SUM(num_of_books) FROM books")){r.next();if(r.getInt(1)!=copiesBefore)throw new AssertionError("Physical inventory changed");}
        if(DigitalService.loadPosition("user",book)!=31415)throw new AssertionError("Migration changed reading progress");
        System.out.println("Progress save/resume, idempotent migration and physical inventory isolation passed");
    }
}
