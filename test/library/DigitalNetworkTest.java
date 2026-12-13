package library;
public class DigitalNetworkTest {
    public static void main(String[] args) throws Exception {
        String isolated=System.getenv("LIBRARY_TEST_DIR");
        if(isolated!=null&&!isolated.isBlank()){
            System.setProperty("library.one.dataDir",java.nio.file.Path.of(isolated,"network").toString());
            DatabaseManager.standalone();
            Setup.initialize();
        }
        try {
            var g=DigitalService.search("Pride and Prejudice",1,"Gutendex");
            if(!g.source().equals("Gutendex")||g.books().isEmpty())throw new AssertionError("Gutendex returned no readable titles");
            var text=DigitalService.text(g.books().get(0));
            if(text.isBlank())throw new AssertionError("Gutendex title had no readable text");
            System.out.println("PASS live Gutendex search and text download: "+g.books().get(0).title()+" ("+text.length()+" characters)");
        } catch(Exception unavailable) {
            System.out.println("UNVERIFIED live Gutendex: "+unavailable.getMessage());
        }
        var p=DigitalService.search("pride",1);
        if(p.books().isEmpty())throw new AssertionError("Catalog returned no readable results");
        System.out.println("Catalog source="+p.source()+", cached="+p.cached()+", results="+p.books().size());
        var b=new DigitalService.Book("1342","Pride and Prejudice","Jane Austen","https://www.gutenberg.org/files/1342/1342-0.txt");
        String text=DigitalService.text(b);if(!text.contains("Pride and Prejudice"))throw new AssertionError("Unexpected ebook content");
        System.out.println("Gutenberg text loaded: "+text.length()+" characters");
    }
}
