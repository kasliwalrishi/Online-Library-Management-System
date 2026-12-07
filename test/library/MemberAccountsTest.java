package library;
import java.sql.*;
public final class MemberAccountsTest {
    public static void main(String[] args) throws Exception {
        int id,adminId;
        try(Connection c=DatabaseManager.getConnection()) {
            if(!"proj2_lms_v2_dev".equals(c.getCatalog()))throw new AssertionError("Development database required");
            Setup.initialize();
            try(PreparedStatement p=c.prepareStatement("INSERT IGNORE INTO users(username,email,password,is_admin,active) VALUES ('__v2_qa_member__','__v2_qa_member__@example.invalid',?,FALSE,TRUE)")){p.setString(1,Passwords.hash("test-password"));p.executeUpdate();}
            try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT id FROM users WHERE username='__v2_qa_member__'")){r.next();id=r.getInt(1);}
            try(Statement s=c.createStatement();ResultSet r=s.executeQuery("SELECT id FROM users WHERE username='admin'")){r.next();adminId=r.getInt(1);}
        }
        try{MemberAccounts.toggle("user",id);throw new AssertionError("Member managed another account");}catch(SQLException expected){}
        try{MemberAccounts.toggle("admin",adminId);throw new AssertionError("Admin account was toggled");}catch(SQLException expected){}
        boolean old=active(id);MemberAccounts.toggle("admin",id);if(active(id)==old)throw new AssertionError("Status did not change");MemberAccounts.toggle("admin",id);if(active(id)!=old)throw new AssertionError("Status did not restore");
        System.out.println("Admin-only member activation and role restriction passed");
    }
    private static boolean active(int id)throws SQLException{try(Connection c=DatabaseManager.getConnection();PreparedStatement p=c.prepareStatement("SELECT active FROM users WHERE id=?")){p.setInt(1,id);try(ResultSet r=p.executeQuery()){r.next();return r.getBoolean(1);}}}
}
