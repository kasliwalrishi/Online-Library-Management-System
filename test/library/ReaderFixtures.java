package library;
import java.sql.*;
import java.nio.file.*;
public final class ReaderFixtures {
    public static void main(String[] args)throws Exception{
        try(Connection c=DatabaseManager.getConnection()){if(!"proj2_lms_v2_dev".equals(c.getCatalog()))throw new AssertionError("Development DB only");}
        for(String format:new String[]{"pdf","html","txt"}){String title="QA "+format.toUpperCase()+" reader fixture";if(Store.query("SELECT id FROM digital_assets WHERE title=?",title).isEmpty())ReadingStore.upload("admin",Path.of("build/verification/reader."+format),title,"Library test suite","Original test content, authorized for verification");}
        System.out.println("Reader fixtures available in Library Ebooks");
    }
}
