package library;
import javax.swing.*;
import java.awt.*;
import java.nio.file.*;
public class StartupVisibilityTest {
 public static void main(String[] args)throws Exception {
  System.setProperty("library.one.dataDir",Files.createTempDirectory("library-mode-test-").toString());
  SwingUtilities.invokeLater(Startup::start);Thread.sleep(2500);SwingUtilities.invokeAndWait(()->{boolean shown=false;for(Window w:Window.getWindows())if(w instanceof ModeSelection && w.isShowing())shown=true;if(!shown)throw new AssertionError("First-run mode selection did not appear");System.out.println("PASS first-run database mode selection displayed");for(Window w:Window.getWindows())w.dispose();});System.exit(0);
 }
}
