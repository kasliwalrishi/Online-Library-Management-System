package library;
import javax.swing.*;
import java.sql.*;
public final class VisualSmoke {
    public static void main(String[] args)throws Exception{
        try(Connection c=DatabaseManager.getConnection()){if(!"proj2_lms_v2_dev".equals(c.getCatalog()))throw new AssertionError("Development DB required");}
        Setup.initialize();boolean admin=args.length>0&&args[0].equals("admin");String name=admin?"qa_ui_admin":"qa_ui_member";
        try(Connection c=DatabaseManager.getConnection()){Store.update(c,"INSERT IGNORE INTO users(username,email,password,is_admin,must_change_password) VALUES (?,?,?,?,FALSE)",name,name+"@example.invalid",Passwords.hash("ui-test-password"),admin);}
        if(Auth.login(name,"incorrect",admin)!=0||Auth.login(name,"ui-test-password",!admin)!=0||Auth.login(name,"ui-test-password",admin)!=1)throw new AssertionError("Role authentication failed");
        System.out.println("Authenticated "+(admin?"admin":"member")+" with password and role checks");
        SwingUtilities.invokeLater(()->{Theme.install();new ModernDashboard(name,admin);});
    }
}
