package library;
import java.nio.file.Path;
final class AppPaths {
  private AppPaths() {}
  static Path data() {
    String override=System.getProperty("library.one.dataDir");
    if(override!=null && !override.isBlank()) return Path.of(override);
    String local=System.getenv("LOCALAPPDATA");
    return local==null || local.isBlank()?Path.of(System.getProperty("user.home"),".library-one"):Path.of(local,"LibraryOne");
  }
  static Path legacy(){return Path.of(System.getProperty("user.home"),".library-one");}
}
