package library;
public class DigitalNetworkTest {
    public static void main(String[] args) throws Exception {
        var p=DigitalService.search("pride",1);
        if(p.books().isEmpty())throw new AssertionError("Catalog returned no readable results");
        System.out.println("Catalog source="+p.source()+", cached="+p.cached()+", results="+p.books().size());
        var b=new DigitalService.Book("1342","Pride and Prejudice","Jane Austen","https://www.gutenberg.org/files/1342/1342-0.txt");
        String text=DigitalService.text(b);if(!text.contains("Pride and Prejudice"))throw new AssertionError("Unexpected ebook content");
        System.out.println("Gutenberg text loaded: "+text.length()+" characters");
    }
}
