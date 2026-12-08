package library;
import java.sql.*;
public final class V2OverviewTest {
    public static void main(String[] args) throws Exception {
        try(Connection c=DatabaseManager.getConnection()){if(!"proj2_lms_v2_dev".equals(c.getCatalog()))throw new AssertionError("Development database required");}
        Setup.initialize();
        var before=OverviewPanel.read("user",false);
        var book=new DigitalService.Book("1342","Pride and Prejudice","Jane Austen","https://www.gutenberg.org/ebooks/1342.txt.utf-8");
        DigitalService.savePosition("user",book,211);
        var asset=ReadingStore.register("user",book);ReadingStore.save("user",asset,211,1000,false,"overview-test",15);
        DigitalService.addBookmark("user",book,211);
        DigitalService.addBookmark("user",book,211);
        if(!DigitalService.bookmarks("user",book).contains(211))throw new AssertionError("Bookmark missing");
        if(DigitalService.bookmarks("admin",book).contains(211))throw new AssertionError("Bookmark leaked across accounts");
        var after=OverviewPanel.read("user",false);
        if(after.titles()!=before.titles()||after.copies()!=before.copies()||after.loans()!=before.loans())throw new AssertionError("Digital reading changed physical metrics");
        if(after.reads()<1||after.digital()[5]<1)throw new AssertionError("Digital activity missing");
        if(DigitalService.loadPosition("user",book)!=211)throw new AssertionError("Saved position lost");
        var admin=OverviewPanel.read("admin",true);
        if(admin.reads()<after.reads()||admin.titles()<1)throw new AssertionError("Admin aggregate invalid");
        System.out.println("Development migration, member/admin analytics and reading isolation passed");
    }
}
