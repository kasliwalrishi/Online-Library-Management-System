package library;

import com.google.gson.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.sql.*;
import java.time.Duration;
import java.util.*;

final class DigitalService {
  record Book(String id, String title, String author, String url) {}

  record Page(java.util.List<Book> books, boolean hasNext, boolean cached, String source) {}

  private static final Path CACHE =
      (DatabaseManager.isStandalone() ? AppPaths.data() : AppPaths.legacy()).resolve("cache");
  private static final HttpClient HTTP =
      HttpClient.newBuilder()
          .version(HttpClient.Version.HTTP_1_1)
          .connectTimeout(Duration.ofSeconds(5))
          .followRedirects(HttpClient.Redirect.NEVER)
          .build();

  private static byte[] request(URI uri, int limit) throws Exception {
    for (int i = 0; i < 4; i++) {
      String host = uri.getHost();
      if ("http".equalsIgnoreCase(uri.getScheme())
          && host != null
          && (host.equalsIgnoreCase("www.gutenberg.org")
              || host.equalsIgnoreCase("gutenberg.org"))) {
        uri =
            new URI(
                "https",
                uri.getUserInfo(),
                host,
                uri.getPort() == 80 ? -1 : uri.getPort(),
                uri.getPath(),
                uri.getQuery(),
                uri.getFragment());
      }
      if (!"https".equalsIgnoreCase(uri.getScheme())
          || host == null
          || !((host.equals("archive.org") && uri.getPath().startsWith("/download/m_covers_"))
              || (host.matches("ia[0-9]+[.][a-z]+[.]archive[.]org")
                  && uri.getPath().equals("/view_archive.php")
                  && Objects.toString(uri.getQuery(), "").contains("/items/m_covers_"))
              || host.equalsIgnoreCase("covers.openlibrary.org")
              || host.equalsIgnoreCase("books.google.com")
              || host.equalsIgnoreCase("gutendex.com")
              || host.equalsIgnoreCase("www.gutenberg.org")
              || host.equalsIgnoreCase("gutenberg.org")))
        throw new IOException("Unsupported download host");
      HttpRequest req =
          HttpRequest.newBuilder(uri)
              .timeout(Duration.ofSeconds(7))
              .header("User-Agent", "LibraryOne/1.0")
              .GET()
              .build();
      HttpResponse<InputStream> res = HTTP.send(req, HttpResponse.BodyHandlers.ofInputStream());
      try (InputStream in = res.body()) {
        if (res.statusCode() / 100 == 3) {
          uri =
              uri.resolve(
                  res.headers()
                      .firstValue("location")
                      .orElseThrow(() -> new IOException("Redirect without location")));
          continue;
        }
        if (res.statusCode() != 200)
          throw new IOException("Service returned HTTP " + res.statusCode());
        byte[] bytes = in.readNBytes(limit + 1);
        if (bytes.length > limit) throw new IOException("Response exceeds the size limit");
        return bytes;
      }
    }
    throw new IOException("Too many redirects");
  }

  private static String key(String value) throws Exception {
    byte[] digest =
        MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
    return HexFormat.of().formatHex(digest);
  }

  private static byte[] fetch(URI uri, int limit) throws Exception {
    Exception last = null;
    for (int attempt = 0; attempt < 2; attempt++) {
      try {
        return request(uri, limit);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
        throw e;
      } catch (IOException e) {
        last = e;
        if (e.getMessage() != null
            && e.getMessage().startsWith("Service returned HTTP 4")
            && !e.getMessage().contains("429")) break;
        if (attempt == 0) Thread.sleep(350);
      }
    }
    throw last;
  }

  static Page search(String term, int page) throws Exception {
    return search(term, page, "Project Gutenberg OPDS");
  }

  static Page search(String term, int page, String provider) throws Exception {
    if (page < 1) throw new IllegalArgumentException("Invalid page");
    String encoded = URLEncoder.encode(term, StandardCharsets.UTF_8);
    String gutendex =
        "https://gutendex.com/books/?copyright=false&mime_type=text%2Fplain&search="
            + encoded
            + "&page="
            + page;
    String opds =
        "https://www.gutenberg.org/ebooks/search.opds/?query="
            + encoded
            + "&start_index="
            + (1 + (page - 1) * 25);
    Files.createDirectories(CACHE);
    Path json = CACHE.resolve("search-" + key(gutendex) + ".json"),
        xml = CACHE.resolve("search-" + key(opds) + ".xml");
    Exception first = null;
    if (provider == null || provider.equals("Gutendex"))
      try {
        byte[] bytes = fetch(URI.create(gutendex), 2_000_000);
        Page result = parseGutendex(bytes, false);
        Files.write(json, bytes);
        return result;
      } catch (InterruptedException e) {
        throw e;
      } catch (Exception e) {
        first = e;
      }
    if (provider == null || provider.equals("Project Gutenberg OPDS"))
      try {
        byte[] bytes = fetch(URI.create(opds), 2_000_000);
        Page result = parseOpds(bytes, false);
        Files.write(xml, bytes);
        return result;
      } catch (InterruptedException e) {
        throw e;
      } catch (Exception e) {
        if (first == null) first = e;
        else first.addSuppressed(e);
      }
    if ((provider == null || provider.equals("Gutendex")) && Files.exists(json))
      try {
        return parseGutendex(Files.readAllBytes(json), true);
      } catch (Exception ignored) {
      }
    if ((provider == null || provider.equals("Project Gutenberg OPDS")) && Files.exists(xml))
      try {
        return parseOpds(Files.readAllBytes(xml), true);
      } catch (Exception ignored) {
      }
    throw new IOException(
        "Catalog unavailable and this page is not cached. Start a new search to try another"
            + " source.",
        first);
  }

  private static Page parseGutendex(byte[] bytes, boolean cached) {
    JsonObject root =
        JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
    java.util.List<Book> out = new ArrayList<>();
    for (JsonElement element : root.getAsJsonArray("results")) {
      JsonObject obj = element.getAsJsonObject();
      if (!obj.has("copyright")
          || obj.get("copyright").isJsonNull()
          || obj.get("copyright").getAsBoolean()) continue;
      JsonObject formats = obj.getAsJsonObject("formats");
      if (formats == null) continue;
      String url = null;
      for (String format : formats.keySet())
        if (format.toLowerCase(Locale.ROOT).startsWith("text/plain")
            && format.toLowerCase(Locale.ROOT).contains("utf-8")) {
          url = formats.get(format).getAsString();
          break;
        }
      if (url == null) continue;
      String author = "Unknown";
      JsonArray authors = obj.getAsJsonArray("authors");
      if (authors != null && !authors.isEmpty())
        author = authors.get(0).getAsJsonObject().get("name").getAsString();
      out.add(new Book(obj.get("id").getAsString(), obj.get("title").getAsString(), author, url));
    }
    return new Page(out, root.has("next") && !root.get("next").isJsonNull(), cached, "Gutendex");
  }

  private static Page parseOpds(byte[] bytes, boolean cached) throws Exception {
    var f = javax.xml.parsers.DocumentBuilderFactory.newInstance();
    f.setNamespaceAware(true);
    f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    f.setFeature("http://xml.org/sax/features/external-general-entities", false);
    f.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
    f.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_DTD, "");
    f.setAttribute(javax.xml.XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
    var document = f.newDocumentBuilder().parse(new ByteArrayInputStream(bytes));
    String ns = "http://www.w3.org/2005/Atom";
    var root = document.getDocumentElement();
    var entries = root.getElementsByTagNameNS(ns, "entry");
    java.util.List<Book> out = new ArrayList<>();
    for (int i = 0; i < entries.getLength(); i++) {
      var entry = (org.w3c.dom.Element) entries.item(i);
      var ids = entry.getElementsByTagNameNS(ns, "id");
      var titles = entry.getElementsByTagNameNS(ns, "title");
      if (ids.getLength() == 0 || titles.getLength() == 0) continue;
      var match =
          java.util.regex.Pattern.compile(
                  "^https?://(?:www\\.)?gutenberg\\.org/ebooks/([0-9]+)\\.opds$")
              .matcher(ids.item(0).getTextContent());
      if (!match.matches()) continue;
      String id = match.group(1);
      var contents = entry.getElementsByTagNameNS(ns, "content");
      String author = contents.getLength() > 0 ? contents.item(0).getTextContent() : "Unknown";
      out.add(
          new Book(
              id,
              titles.item(0).getTextContent(),
              author,
              "https://www.gutenberg.org/ebooks/" + id + ".txt.utf-8"));
    }
    boolean hasNext = false;
    var links = root.getChildNodes();
    for (int i = 0; i < links.getLength(); i++)
      if (links.item(i) instanceof org.w3c.dom.Element link
          && "link".equals(link.getLocalName())
          && "next".equals(link.getAttribute("rel"))) hasNext = true;
    return new Page(out, hasNext, cached, "Project Gutenberg OPDS");
  }

  static String text(Book b) throws Exception {
    Files.createDirectories(CACHE);
    Path file = CACHE.resolve("book-" + key(b.id() + "|" + b.url()) + ".txt");
    if (Files.exists(file)) return Files.readString(file, StandardCharsets.UTF_8);
    byte[] bytes = fetch(URI.create(b.url()), 4_000_000);
    String text = new String(bytes, StandardCharsets.UTF_8);
    Files.writeString(file, text, StandardCharsets.UTF_8);
    return text;
  }

  static java.awt.image.BufferedImage cover(Book book) throws Exception {
    if (!book.id().matches("[1-9][0-9]{0,7}")) throw new IOException("Invalid Gutenberg ID");
    Files.createDirectories(CACHE);
    Path file = CACHE.resolve("cover-" + book.id() + ".jpg");
    byte[] bytes =
        Files.exists(file)
            ? Files.readAllBytes(file)
            : fetch(
                URI.create(
                    "https://www.gutenberg.org/cache/epub/"
                        + book.id()
                        + "/pg"
                        + book.id()
                        + ".cover.medium.jpg"),
                1_000_000);
    try (var input =
        javax.imageio.ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
      var readers = javax.imageio.ImageIO.getImageReaders(input);
      if (!readers.hasNext()) throw new IOException("Invalid cover image");
      var reader = readers.next();
      try {
        reader.setInput(input, true, true);
        if (reader.getWidth(0) > 4096 || reader.getHeight(0) > 4096)
          throw new IOException("Cover image too large");
        var image = reader.read(0);
        if (image == null) throw new IOException("Invalid cover image");
        if (!Files.exists(file)) Files.write(file, bytes);
        return image;
      } finally {
        reader.dispose();
      }
    }
  }

  static java.awt.image.BufferedImage metadataCover(String url) throws Exception {
    URI uri = URI.create(url);
    if (!"https".equals(uri.getScheme())
        || !Set.of("covers.openlibrary.org", "books.google.com").contains(uri.getHost()))
      throw new IOException("Unsupported cover source");
    Files.createDirectories(CACHE);
    Path file = CACHE.resolve("metadata-cover-" + key(url) + ".img");
    byte[] bytes = Files.exists(file) ? Files.readAllBytes(file) : fetch(uri, 1_000_000);
    try (var input =
        javax.imageio.ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
      var readers = javax.imageio.ImageIO.getImageReaders(input);
      if (!readers.hasNext()) throw new IOException("Invalid cover");
      var reader = readers.next();
      try {
        reader.setInput(input, true, true);
        if (reader.getWidth(0) > 4096 || reader.getHeight(0) > 4096)
          throw new IOException("Cover too large");
        var image = reader.read(0);
        if (!Files.exists(file)) Files.write(file, bytes);
        return image;
      } finally {
        reader.dispose();
      }
    }
  }

  static int loadPosition(String username, Book b) throws SQLException {
    try (Connection c = DatabaseManager.getConnection();
        PreparedStatement p =
            c.prepareStatement(
                "SELECT p.character_offset FROM digital_reading_progress p JOIN users u ON"
                    + " u.id=p.user_id JOIN digital_assets a ON a.id=p.asset_id WHERE u.username=?"
                    + " AND a.source='gutenberg' AND a.external_id=?")) {
      p.setString(1, username);
      p.setString(2, b.id());
      try (ResultSet r = p.executeQuery()) {
        return r.next() ? r.getInt(1) : 0;
      }
    }
  }

  static void addBookmark(String username, Book book, int offset) throws SQLException {
    savePosition(username, book, offset);
    try (Connection c = DatabaseManager.getConnection();
        PreparedStatement p =
            c.prepareStatement(
                "INSERT IGNORE INTO digital_bookmarks(user_id,asset_id,character_offset) SELECT"
                    + " u.id,a.id,? FROM users u JOIN digital_assets a ON a.source='gutenberg' AND"
                    + " a.external_id=? WHERE u.username=?")) {
      p.setInt(1, offset);
      p.setString(2, book.id());
      p.setString(3, username);
      p.executeUpdate();
    }
  }

  static java.util.List<Integer> bookmarks(String username, Book book) throws SQLException {
    java.util.List<Integer> positions = new ArrayList<>();
    try (Connection c = DatabaseManager.getConnection();
        PreparedStatement p =
            c.prepareStatement(
                "SELECT b.character_offset FROM digital_bookmarks b JOIN users u ON u.id=b.user_id"
                    + " JOIN digital_assets a ON a.id=b.asset_id WHERE u.username=? AND"
                    + " a.source='gutenberg' AND a.external_id=? ORDER BY b.character_offset")) {
      p.setString(1, username);
      p.setString(2, book.id());
      try (ResultSet r = p.executeQuery()) {
        while (r.next()) positions.add(r.getInt(1));
      }
    }
    return positions;
  }

  static void savePosition(String username, Book b, int pos) throws SQLException {
    try (Connection c = DatabaseManager.getConnection()) {
      c.setAutoCommit(false);
      try {
        try (PreparedStatement p =
            c.prepareStatement(
                "INSERT INTO digital_assets(source,external_id,title,author,text_url) VALUES"
                    + " ('gutenberg',?,?,?,?) ON DUPLICATE KEY UPDATE"
                    + " title=VALUES(title),author=VALUES(author),text_url=VALUES(text_url)")) {
          p.setString(1, b.id());
          p.setString(2, b.title());
          p.setString(3, b.author());
          p.setString(4, b.url());
          p.executeUpdate();
        }
        try (PreparedStatement p =
            c.prepareStatement(
                "INSERT INTO digital_reading_progress(user_id,asset_id,character_offset) SELECT"
                    + " u.id,a.id,? FROM users u JOIN digital_assets a ON a.source='gutenberg' AND"
                    + " a.external_id=? WHERE u.username=? ON DUPLICATE KEY UPDATE"
                    + " character_offset=VALUES(character_offset)")) {
          p.setInt(1, pos);
          p.setString(2, b.id());
          p.setString(3, username);
          p.executeUpdate();
        }
        c.commit();
      } catch (SQLException ex) {
        c.rollback();
        throw ex;
      }
    }
  }
}
