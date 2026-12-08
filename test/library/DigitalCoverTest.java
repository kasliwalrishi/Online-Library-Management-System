package library;
public final class DigitalCoverTest {
    public static void main(String[] args) throws Exception {
        var b=new DigitalService.Book("1342","Pride and Prejudice","Jane Austen","https://www.gutenberg.org/ebooks/1342.txt.utf-8");
        var image=DigitalService.cover(b);
        if(image.getWidth()<20 || image.getHeight()<20)throw new AssertionError("Invalid cover dimensions");
        var cached=DigitalService.cover(b);
        if(cached.getWidth()!=image.getWidth())throw new AssertionError("Cached cover mismatch");
        System.out.println("Gutenberg cover download and cache passed: "+image.getWidth()+"x"+image.getHeight());
    }
}
