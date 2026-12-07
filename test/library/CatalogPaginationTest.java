package library;
import java.util.HashSet;
public final class CatalogPaginationTest {
    public static void main(String[] args) throws Exception {
        var first=DigitalService.search("pride",1,"Project Gutenberg OPDS");
        if(first.books().isEmpty()||!first.hasNext())throw new AssertionError("Expected first page and next page");
        var second=DigitalService.search("pride",2,first.source());
        if(second.books().isEmpty()||!first.source().equals(second.source()))throw new AssertionError("Incorrect next page source");
        var ids=new HashSet<String>();for(var book:first.books())ids.add(book.id());
        for(var book:second.books())if(ids.contains(book.id()))throw new AssertionError("Repeated book across pages");
        System.out.println("Gutenberg OPDS source and pagination passed");
    }
}
