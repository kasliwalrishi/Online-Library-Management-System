package library;
import java.sql.*;
public class SetupIntegrationTest {
    public static void main(String[] args) throws Exception {
        int before;
        try(Connection c=DatabaseManager.getConnection();Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT COUNT(*) FROM books")){r.next();before=r.getInt(1);}
        Setup.initialize(); Setup.initialize();
        try(Connection c=DatabaseManager.getConnection();Statement s=c.createStatement()) {
            try(ResultSet r=s.executeQuery("SELECT COUNT(*) FROM books")){r.next();if(r.getInt(1)!=before)throw new AssertionError("Seed was not idempotent");}
            try(PreparedStatement p=c.prepareStatement("SELECT password,is_admin,must_change_password FROM users WHERE username=?")) {
                for(String name:new String[]{"admin","user"}){p.setString(1,name);try(ResultSet r=p.executeQuery()){if(!r.next() || r.getBoolean("is_admin")!=name.equals("admin") || !r.getBoolean("must_change_password") || !Passwords.verify(name.equals("admin")?"admin123":"user123",r.getString("password")))throw new AssertionError("Default login mismatch: "+name);}}
            }
        }
        System.out.println("Idempotent setup, role selection data, default hashes and first-login flags passed.");
    }
}
