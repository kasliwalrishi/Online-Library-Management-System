package library;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.util.*;
import java.util.zip.*;

final class BackupArchive {
  private static Path storage(String actor) throws Exception {
    try (Connection c = DatabaseManager.getConnection()) {
      Store.require(c, actor, true);
      Path path =
          Path.of(System.getProperty("user.home"), ".library-one", "uploads", c.getCatalog());
      Files.createDirectories(path);
      return path.toRealPath();
    }
  }

  static void save(String actor, Path destination) throws Exception {
    Path base = storage(actor),
        json = Files.createTempFile("library-backup-", ".json"),
        output =
            Files.createTempFile(
                destination.toAbsolutePath().getParent(), "library-backup-", ".zip");
    try {
      Backup.save(actor, json);
      var root = JsonParser.parseString(Files.readString(json)).getAsJsonObject();
      long total = Files.size(json);
      try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(output))) {
        put(zip, "data.json", Files.readAllBytes(json));
        for (var element : root.getAsJsonArray("digital_assets")) {
          var asset = element.getAsJsonObject();
          if (!asset.get("source").getAsString().equals("upload")) continue;
          Path file =
              Path.of(java.net.URI.create(asset.get("text_url").getAsString())).toRealPath();
          if (!file.startsWith(base)) throw new IOException("Upload outside library storage");
          total += Files.size(file);
          if (total > 120_000_000)
            throw new IOException(
                "Portable backup exceeds 120 MB. Back up the database and upload directory"
                    + " separately.");
          put(
              zip,
              "ebooks/"
                  + asset.get("id").getAsInt()
                  + "."
                  + asset.get("format").getAsString().toLowerCase(Locale.ROOT),
              Files.readAllBytes(file));
        }
      }
      Files.move(output, destination, StandardCopyOption.REPLACE_EXISTING);
    } finally {
      Files.deleteIfExists(json);
      Files.deleteIfExists(output);
    }
  }

  static void restore(String actor, Path archive) throws Exception {
    Path base = storage(actor);
    if (Files.size(archive) > 120_000_000) throw new IOException("Backup exceeds 120 MB");
    Map<String, byte[]> entries = new HashMap<>();
    long total = 0;
    try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive))) {
      ZipEntry e;
      while ((e = zip.getNextEntry()) != null) {
        String name = e.getName();
        if (e.isDirectory()
            || !(name.equals("data.json")
                || name.matches("ebooks/[0-9]+[.](pdf|epub|html|htm|txt)"))
            || entries.containsKey(name)) throw new IOException("Unexpected archive entry");
        byte[] bytes = zip.readNBytes(40_000_001);
        total += bytes.length;
        if (bytes.length > 40_000_000 || total > 120_000_000 || entries.size() > 5000)
          throw new IOException("Expanded backup exceeds limit");
        entries.put(name, bytes);
      }
    }
    if (!entries.containsKey("data.json")) throw new IOException("Database snapshot missing");
    var root =
        JsonParser.parseString(
                new String(entries.get("data.json"), java.nio.charset.StandardCharsets.UTF_8))
            .getAsJsonObject();
    List<Path> created = new ArrayList<>();
    Path json = Files.createTempFile("library-restore-", ".json");
    boolean committed = false;
    try {
      for (var element : root.getAsJsonArray("digital_assets")) {
        var a = element.getAsJsonObject();
        if (!a.get("source").getAsString().equals("upload")) continue;
        String external = a.get("external_id").getAsString(),
            format = a.get("format").getAsString().toLowerCase(Locale.ROOT);
        if (!external.matches("[0-9a-fA-F-]{36}")
            || !Set.of("pdf", "epub", "html", "htm", "txt").contains(format))
          throw new IOException("Invalid upload identity");
        byte[] data = entries.get("ebooks/" + a.get("id").getAsInt() + "." + format);
        if (data == null || data.length > 30_000_000)
          throw new IOException("Ebook bytes missing or oversized");
        Path target = base.resolve(external + "." + format);
        if (Files.exists(target)) {
          if (!Arrays.equals(Files.readAllBytes(target), data))
            throw new IOException("Existing upload differs; restore cancelled");
        } else {
          Files.write(target, data, StandardOpenOption.CREATE_NEW);
          created.add(target);
          try (BookDocument document = BookDocument.load(target)) {
            if (document.total() == 0) throw new IOException("Empty ebook");
          }
        }
        a.addProperty("text_url", target.toUri().toString());
      }
      Files.writeString(json, root.toString());
      Backup.restore(actor, json);
      committed = true;
    } finally {
      Files.deleteIfExists(json);
      if (!committed) for (Path path : created) Files.deleteIfExists(path);
    }
  }

  private static void put(ZipOutputStream zip, String name, byte[] data) throws IOException {
    zip.putNextEntry(new ZipEntry(name));
    zip.write(data);
    zip.closeEntry();
  }
}
