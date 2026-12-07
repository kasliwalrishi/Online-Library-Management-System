package library;
public class DigitalDownloadTest {
    public static void main(String[] args) throws Exception {
        var b = new DigitalService.Book("1342", "Gutenberg #1342", "Project Gutenberg", "https://www.gutenberg.org/ebooks/1342.txt.utf-8");
        String text=DigitalService.text(b);
        if(!text.contains("Pride and Prejudice")) throw new AssertionError("Unexpected book content");
        System.out.println("Gutenberg ID redirect and text download passed ("+text.length()+" characters)");
    }
}
