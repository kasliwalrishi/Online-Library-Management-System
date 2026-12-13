package library;

import com.google.gson.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;

final class MetadataService {
  record Entry(
      String title,
      String author,
      String isbn,
      String description,
      String cover,
      String preview,
      String source) {}

  record Results(java.util.List<Entry> entries, String source, boolean cached) {}

  private static final HttpClient HTTP =
      HttpClient.newBuilder()
          .connectTimeout(Duration.ofSeconds(5))
          .followRedirects(HttpClient.Redirect.NEVER)
          .build();

  static Results search(String term, String requested) throws Exception {
    String q = URLEncoder.encode(term, StandardCharsets.UTF_8);
    boolean google = requested.equals("Google Books");
    String key = System.getenv("GOOGLE_BOOKS_API_KEY");
    if (google && (key == null || key.isBlank())) return search(term, "Open Library");
    String url =
        google
            ? "https://www.googleapis.com/books/v1/volumes?q="
                + q
                + "&maxResults=20&key="
                + URLEncoder.encode(key, StandardCharsets.UTF_8)
            : "https://openlibrary.org/search.json?q="
                + q
                + "&fields=key,title,author_name,isbn,cover_i,first_publish_year&limit=20";
    Path dir = (DatabaseManager.isStandalone() ? AppPaths.data() : AppPaths.legacy()).resolve("metadata");
    Files.createDirectories(dir);
    String hash =
        java.util.HexFormat.of()
            .formatHex(
                java.security.MessageDigest.getInstance("SHA-256")
                    .digest((requested + "|" + term).getBytes(StandardCharsets.UTF_8)));
    Path file = dir.resolve(hash + ".json");
    String body;
    boolean cached = false;
    try {
      if (Files.exists(file)
          && System.currentTimeMillis() - Files.getLastModifiedTime(file).toMillis() < 86_400_000)
        return new Results(
            parse(Files.readString(file), google), google ? "Google Books" : "Open Library", true);
      var request =
          HttpRequest.newBuilder(URI.create(url))
              .timeout(Duration.ofSeconds(10))
              .header("User-Agent", "LibraryOne/2 desktop application")
              .GET()
              .build();
      HttpResponse<String> response = null;
      Exception failure = null;
      for (int attempt = 0; attempt < 2; attempt++) {
        try {
          response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
          if (response.statusCode() == 200
              || response.statusCode() < 500 && response.statusCode() != 429) break;
        } catch (java.io.IOException e) {
          failure = e;
        }
        if (attempt == 0) Thread.sleep(250);
      }
      if (response == null) throw failure;
      if (response.statusCode() != 200)
        throw new java.io.IOException("Metadata service returned HTTP " + response.statusCode());
      body = response.body();
      if (body.length() > 3_000_000) throw new java.io.IOException("Metadata response too large");
      JsonParser.parseString(body);
      Files.writeString(file, body);
    } catch (Exception e) {
      if (Files.exists(file)) {
        body = Files.readString(file);
        cached = true;
      } else if (google) return search(term, "Open Library");
      else throw e;
    }
    return new Results(parse(body, google), google ? "Google Books" : "Open Library", cached);
  }

  static java.util.List<Entry> parse(String body, boolean google) {
    JsonObject root = JsonParser.parseString(body).getAsJsonObject();
    var result = new ArrayList<Entry>();
    JsonArray items = root.getAsJsonArray(google ? "items" : "docs");
    if (items == null) return result;
    for (var element : items) {
      var item = element.getAsJsonObject();
      if (google) {
        var v = item.getAsJsonObject("volumeInfo");
        if (v == null) continue;
        String isbn = "";
        if (v.has("industryIdentifiers"))
          for (var id : v.getAsJsonArray("industryIdentifiers")) {
            var o = id.getAsJsonObject();
            if ("ISBN_13".equals(value(o, "type"))) isbn = value(o, "identifier");
          }
        String cover =
            v.has("imageLinks") ? value(v.getAsJsonObject("imageLinks"), "thumbnail") : "";
        String preview = "";
        var access = item.getAsJsonObject("accessInfo");
        if (access != null && Set.of("PARTIAL", "ALL_PAGES").contains(value(access, "viewability")))
          preview = value(v, "previewLink");
        result.add(
            new Entry(
                value(v, "title"),
                array(v, "authors"),
                isbn,
                value(v, "description"),
                https(cover),
                https(preview),
                "Google Books"));
      } else {
        String isbn = array(item, "isbn");
        String cover =
            item.has("cover_i")
                ? "https://covers.openlibrary.org/b/id/"
                    + item.get("cover_i").getAsLong()
                    + "-M.jpg"
                : "";
        result.add(
            new Entry(
                value(item, "title"),
                array(item, "author_name"),
                isbn,
                "First published: " + value(item, "first_publish_year"),
                cover,
                "https://openlibrary.org" + value(item, "key"),
                "Open Library"));
      }
    }
    return result;
  }

  private static String value(JsonObject o, String name) {
    return o.has(name) && !o.get(name).isJsonNull() ? o.get(name).getAsString() : "";
  }

  private static String array(JsonObject o, String name) {
    var a = o.getAsJsonArray(name);
    return a == null || a.isEmpty() ? "" : a.get(0).getAsString();
  }

  private static String https(String u) {
    return u.startsWith("http:") ? "https:" + u.substring(5) : u;
  }

  static void openPreview(String url) throws Exception {
    URI uri = URI.create(url);
    String host = uri.getHost();
    if (!"https".equals(uri.getScheme())
        || host == null
        || !(host.equals("openlibrary.org") || host.equals("books.google.com")))
      throw new IllegalArgumentException("Unsupported preview source.");
    java.awt.Desktop.getDesktop().browse(uri);
  }

  static void importPhysical(String user, Entry entry, int copies) throws Exception {
    if (copies < 0 || copies > 10000 || entry.title().isBlank())
      throw new IllegalArgumentException("Enter a title and a valid copy count.");
    try (var c = DatabaseManager.getConnection()) {
      Store.require(c, user, true);
      String isbn = entry.isbn;
      if (!PhysicalCatalog.validIsbn(isbn)) isbn = "";
      if (!isbn.isBlank() && !Store.rows(c, "SELECT id FROM books WHERE isbn=?", isbn).isEmpty())
        throw new java.sql.SQLException("This ISBN is already in the inventory.");
      Store.update(
          c,
          "INSERT INTO"
              + " books(title,author,genre,isbn,description,cover_url,num_of_books,availability)"
              + " VALUES (?,?,'Imported',?,?,?,?,?)",
          entry.title,
          entry.author,
          isbn,
          entry.description,
          entry.cover,
          copies,
          copies > 0);
      Store.audit(c, user, "Import metadata", entry.source + ": " + entry.title);
    }
  }
}
