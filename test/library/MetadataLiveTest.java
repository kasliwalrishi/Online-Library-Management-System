package library;
public final class MetadataLiveTest {
    public static void main(String[] args)throws Exception{
        String isolated=System.getenv("LIBRARY_TEST_DIR");
        if(isolated!=null&&!isolated.isBlank()){
            System.setProperty("library.one.dataDir",java.nio.file.Path.of(isolated,"network").toString());
            DatabaseManager.standalone();
            Setup.initialize();
        }
        var results=MetadataService.search("Pride and Prejudice","Open Library");if(results.entries().isEmpty())throw new AssertionError("No Open Library metadata");var cover=results.entries().stream().filter(e->!e.cover().isBlank()).findFirst().orElseThrow();if(DigitalService.metadataCover(cover.cover()).getWidth()<2)throw new AssertionError("Cover failed");var cached=MetadataService.search("Pride and Prejudice","Open Library");if(!cached.cached())throw new AssertionError("Cache not used");var fallback=MetadataService.search("Pride and Prejudice","Google Books");if(fallback.entries().isEmpty())throw new AssertionError("Metadata fallback empty");var books=DigitalService.search("Austen",1);if(books.books().isEmpty())throw new AssertionError("OPDS empty");System.out.println("PASS live Open Library metadata + cover + cache; requested Google Books resolved via "+fallback.source()+"; live Gutenberg OPDS "+books.books().size()+" titles");
    }
}
