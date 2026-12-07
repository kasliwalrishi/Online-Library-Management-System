package library;

import javax.swing.*;
import java.awt.*;
import java.sql.*;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class OverviewPanel extends JPanel {
    private final String username; private final boolean admin;
    OverviewPanel(String username,boolean admin){super(new BorderLayout(0,18));this.username=username;this.admin=admin;setOpaque(false);refresh();}
    void refresh(){removeAll();JLabel loading=new JLabel("Loading library activity…");add(loading,BorderLayout.NORTH);revalidate();repaint();
        new SwingWorker<Snapshot,Void>(){protected Snapshot doInBackground()throws Exception{return read(username,admin);}protected void done(){try{showSnapshot(get());}catch(Exception e){loading.setText("Could not load dashboard: "+cause(e));}}}.execute();}
    private static String cause(Throwable t){while(t.getCause()!=null)t=t.getCause();return t.getMessage();}
    record Snapshot(int titles,int copies,int loans,int overdue,int reads,int members,int[] physical,int[] digital){}
    static Snapshot read(String username,boolean admin)throws SQLException{try(Connection c=DatabaseManager.getConnection()){
        int titles=count(c,"SELECT COUNT(*) FROM books",false,username),copies=count(c,"SELECT COALESCE(SUM(num_of_books),0) FROM books WHERE availability=1",false,username),members=count(c,"SELECT COUNT(*) FROM users WHERE is_admin=0",false,username);
        String condition=admin?"":" AND u.username=?";
        int loans=count(c,"SELECT COUNT(*) FROM borrowings b JOIN users u ON u.id=b.user_id WHERE b.status IN ('borrowed','overdue')"+condition,!admin,username);
        int overdue=count(c,"SELECT COUNT(*) FROM borrowings b JOIN users u ON u.id=b.user_id WHERE b.status IN ('borrowed','overdue') AND b.return_date<CURDATE()"+condition,!admin,username);
        int reads=count(c,"SELECT COUNT(*) FROM digital_reading_progress p JOIN users u ON u.id=p.user_id WHERE 1=1"+condition,!admin,username);
        int[] physical=monthly(c,"SELECT DATE_FORMAT(b.borrow_date,'%Y-%m'), COUNT(*) FROM borrowings b JOIN users u ON u.id=b.user_id WHERE b.borrow_date>=?"+condition+" GROUP BY 1",!admin,username);
        int[] digital=monthly(c,"SELECT DATE_FORMAT(p.updated_at,'%Y-%m'), COUNT(*) FROM digital_reading_progress p JOIN users u ON u.id=p.user_id WHERE p.updated_at>=?"+condition+" GROUP BY 1",!admin,username);
        return new Snapshot(titles,copies,loans,overdue,reads,members,physical,digital);
    }}
    private static int count(Connection c,String sql,boolean bind,String username)throws SQLException{try(PreparedStatement p=c.prepareStatement(sql)){if(bind)p.setString(1,username);try(ResultSet r=p.executeQuery()){r.next();return r.getInt(1);}}}
    private static int[] monthly(Connection c,String sql,boolean bind,String username)throws SQLException{int[] values=new int[6];YearMonth first=YearMonth.now().minusMonths(5);try(PreparedStatement p=c.prepareStatement(sql)){p.setDate(1,java.sql.Date.valueOf(first.atDay(1)));if(bind)p.setString(2,username);try(ResultSet r=p.executeQuery()){while(r.next()){YearMonth month=YearMonth.parse(r.getString(1));long index=java.time.temporal.ChronoUnit.MONTHS.between(first,month);if(index>=0&&index<6)values[(int)index]=r.getInt(2);}}}return values;}
    private void showSnapshot(Snapshot s){removeAll();JPanel top=new JPanel(new GridLayout(1,3,14,0));top.setOpaque(false);top.add(card("PHYSICAL TITLES",s.titles,"Catalog"));top.add(card("AVAILABLE COPIES",s.copies,"Physical inventory"));top.add(card(admin?"MEMBERS":"BOOKS OPENED",admin?s.members:s.reads,admin?"Registered accounts":"Digital reading"));
        JPanel center=new JPanel(new GridLayout(1,2,14,0));center.setOpaque(false);center.add(new Chart("Physical borrows",s.physical,new Color(199,85,126)));center.add(new Chart("Digital books updated",s.digital,new Color(142,112,197)));
        JPanel lower=new JPanel(new GridLayout(1,3,14,0));lower.setOpaque(false);lower.add(card("ACTIVE LOANS",s.loans,admin?"Across the library":"Your loans"));lower.add(card("OVERDUE",s.overdue,"Due date has passed"));lower.add(card("DIGITAL BOOKS",s.reads,admin?"Reader-book records":"Your reading history"));
        add(top,BorderLayout.NORTH);add(center,BorderLayout.CENTER);add(lower,BorderLayout.SOUTH);revalidate();repaint();}
    private JPanel card(String title,int value,String detail){JPanel p=new JPanel(new BorderLayout(0,6));p.setBackground(Color.WHITE);p.setBorder(BorderFactory.createEmptyBorder(18,20,18,20));JLabel h=new JLabel(title);h.setForeground(new Color(118,105,126));p.add(h,BorderLayout.NORTH);JLabel n=new JLabel(Integer.toString(value));n.setFont(n.getFont().deriveFont(Font.BOLD,28f));p.add(n);JLabel d=new JLabel(detail);d.setForeground(new Color(130,126,137));p.add(d,BorderLayout.SOUTH);return p;}
    private static final class Chart extends JPanel {private final String title;private final int[] values;private final Color color;Chart(String title,int[] values,Color color){this.title=title;this.values=values;this.color=color;setBackground(Color.WHITE);setPreferredSize(new Dimension(280,270));}
        protected void paintComponent(Graphics graphics){super.paintComponent(graphics);Graphics2D g=(Graphics2D)graphics.create();try{g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);g.setFont(getFont().deriveFont(Font.BOLD,16f));g.setColor(new Color(100,81,110));g.drawString(title,20,30);int max=Arrays.stream(values).max().orElse(0);int left=30,right=20,top=55,bottom=45,w=Math.max(1,getWidth()-left-right),h=Math.max(1,getHeight()-top-bottom);g.setColor(new Color(232,229,235));g.drawLine(left,top+h,left+w,top+h);g.setFont(getFont().deriveFont(11f));for(int i=0;i<6;i++){int cell=w/6,x=left+i*cell+cell/5,bw=Math.max(5,cell*3/5),bh=max==0?0:(int)((long)values[i]*Math.max(1,h-22)/max);g.setColor(color);g.fillRoundRect(x,top+h-bh,bw,bh,8,8);g.setColor(new Color(100,95,105));String m=YearMonth.now().minusMonths(5-i).format(DateTimeFormatter.ofPattern("MMM",Locale.ENGLISH));g.drawString(m,x,top+h+18);if(values[i]>0)g.drawString(Integer.toString(values[i]),x,top+h-bh-5);}}finally{g.dispose();}}
    }
}
