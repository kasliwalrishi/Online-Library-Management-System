package library;

import com.sun.jna.platform.win32.Crypt32Util;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

final class WindowsCredentials {
  private WindowsCredentials() {}

  static boolean available() {
    return System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT).startsWith("windows");
  }

  static String protect(String password) {
    if (!available()) throw new IllegalStateException("Windows credential protection is unavailable.");
    byte[] data = password.getBytes(StandardCharsets.UTF_8);
    try {
      return Base64.getEncoder().encodeToString(Crypt32Util.cryptProtectData(data));
    } finally {
      java.util.Arrays.fill(data, (byte) 0);
    }
  }

  static String unprotect(String protectedValue) {
    if (!available()) throw new IllegalStateException("Windows credential protection is unavailable.");
    byte[] data = Crypt32Util.cryptUnprotectData(Base64.getDecoder().decode(protectedValue));
    try {
      return new String(data, StandardCharsets.UTF_8);
    } finally {
      java.util.Arrays.fill(data, (byte) 0);
    }
  }
}
