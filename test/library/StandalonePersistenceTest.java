package library;
import java.sql.*;
import java.time.*;
public final class StandalonePersistenceTest {
 public static void main(String[] args)throws Exception {
  String dir=System.getenv("LIBRARY_TEST_DIR");if(dir==null||dir.isBlank())throw new AssertionError("Test directory required");System.setProperty("library.one.dataDir",dir);DatabaseManager.standalone();Setup.initialize();
  try(Connection c=DatabaseManager.getConnection()){if(!c.getMetaData().getURL().startsWith("jdbc:h2:file:"))throw new AssertionError("Standalone only");}
  if(args.length>0&&args[0].equals("create")){if(Auth.login("user","user123",false)!=2)throw new AssertionError("Seed login failed");Circulation.borrow("user",1,LocalDate.now().plusDays(3));var b=new DigitalService.Book("1342","Pride and Prejudice","Jane Austen","https://www.gutenberg.org/ebooks/1342.txt.utf-8");var asset=ReadingStore.register("user",b);ReadingStore.save("user",asset,123,1000,false,"standalone-session",10);System.out.println("Created standalone loan and reading progress");}
  else {var loans=Store.query("SELECT id FROM borrowings WHERE status='borrowed'");if(loans.isEmpty())throw new AssertionError("Loan missing after restart");var b=new DigitalService.Book("1342","Pride and Prejudice","Jane Austen","https://www.gutenberg.org/ebooks/1342.txt.utf-8");if(ReadingStore.progress("user",ReadingStore.register("user",b)).offset()!=123)throw new AssertionError("Reading position missing after restart");System.out.println("PASS standalone database persisted across JVM restart");}
 }
}
