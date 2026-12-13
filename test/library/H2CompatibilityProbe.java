package library;
import java.sql.*;
import java.time.*;
public final class H2CompatibilityProbe {
  private static int failures;
  private interface Check {void run() throws Exception;}
  private static void test(String name,Check check){try{check.run();System.out.println("PASS "+name);}catch(Exception e){failures++;System.out.println("FAIL "+name+": "+e.getClass().getSimpleName()+": "+e.getMessage().split("\\r?\\n")[0]);}}
  public static void main(String[] args) throws Exception {
    DatabaseManager.configure("jdbc:h2:mem:library_compatibility;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1","sa","");
    Setup.initialize();System.out.println("PASS isolated schema initialization");
    test("authentication",()->{if(Auth.login("user","user123",false)!=2)throw new Exception("Wrong login");});
    test("borrow",()->Circulation.borrow("user",1,LocalDate.now().plusDays(3)));
    test("renewal",()->Circulation.renew("user",1));
    test("return",()->Circulation.returnLoan("user",1));
    test("password change",()->Auth.changePassword("user","user123","new-password-123"));
    test("backup",()->{java.nio.file.Path f=java.nio.file.Files.createTempFile("h2-library-",".json");try{Backup.save("admin",f);Backup.restore("admin",f);}finally{java.nio.file.Files.deleteIfExists(f);}});
    test("dashboard analytics",()->OverviewPanel.read("user",false));
    test("notifications",()->NotificationPanel.read("user"));
    test("digital reading progress",()->{var b=new DigitalService.Book("1342","Pride and Prejudice","Jane Austen","https://www.gutenberg.org/ebooks/1342.txt.utf-8");var asset=ReadingStore.register("user",b);ReadingStore.save("user",asset,10,100,false,"h2-qa",10);});
    test("core workflow suite",()->V2CoreTest.main(new String[0]));
    test("concurrent safety suite",()->V2SafetyTest.main(new String[0]));
    if(failures>0)throw new AssertionError(failures+" H2 compatibility checks failed");
  }
}
