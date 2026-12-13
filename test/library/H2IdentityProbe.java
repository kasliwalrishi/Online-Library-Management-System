package library;
import java.sql.*;
public class H2IdentityProbe {public static void main(String[] x)throws Exception{try(Connection c=DriverManager.getConnection("jdbc:h2:mem:idtest;MODE=MySQL","sa", "");Statement s=c.createStatement()){s.execute("CREATE TABLE sample(id INT AUTO_INCREMENT PRIMARY KEY, value_col INT)");s.execute("INSERT INTO sample(id,value_col) VALUES(50,1)");s.execute("INSERT INTO sample(value_col) VALUES(2)");try(ResultSet r=s.executeQuery("SELECT id FROM sample WHERE value_col=2")){r.next();System.out.println("Generated id after explicit restore: "+r.getInt(1));}}}}
