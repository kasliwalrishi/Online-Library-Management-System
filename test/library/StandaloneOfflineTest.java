package library;
import java.nio.file.*;
import java.security.*;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDate;
public final class StandaloneOfflineTest {
  private static void setLoanDays(int days)throws SQLException{try(var c=DatabaseManager.getConnection()){Store.update(c,"UPDATE library_policy SET loan_days=? WHERE id=1",days);}}
  public static void main(String[] args)throws Exception{
    Path home=Files.createTempDirectory("library-offline-test-");System.setProperty("library.one.dataDir",home.toString());System.setProperty("https.proxyHost","127.0.0.1");System.setProperty("https.proxyPort","1");DatabaseManager.standalone();Setup.initialize();
    var book=new DigitalService.Book("1342","Example","Author","https://www.gutenberg.org/ebooks/1342.txt.utf-8");String key=java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((book.id()+"|"+book.url()).getBytes(StandardCharsets.UTF_8)));Path cache=home.resolve("cache");Files.createDirectories(cache);Files.writeString(cache.resolve("book-"+key+".txt"),"Offline example content.");
    if(!DigitalService.text(book).equals("Offline example content."))throw new AssertionError("Cached ebook unavailable");
    int originalDays=Circulation.policy().days();
    try {
      setLoanDays(2);
      int copiesBefore=Store.num(Store.query("SELECT num_of_books FROM books WHERE id=1").get(0),"num_of_books");
      try { Circulation.borrow("user",1,LocalDate.now().plusDays(3)); throw new AssertionError("Service accepted a date beyond the changed policy"); }
      catch(SQLException expected) { }
      if(Store.num(Store.query("SELECT num_of_books FROM books WHERE id=1").get(0),"num_of_books")!=copiesBefore)throw new AssertionError("Rejected date changed inventory");
      setLoanDays(5);
      Circulation.borrow("user",1,LocalDate.now().plusDays(4));
    } finally {
      setLoanDays(originalDays);
    }
    System.out.println("PASS standalone cache, dynamic loan-policy validation, inventory integrity and physical borrowing with proxy unavailable");
  }
}
