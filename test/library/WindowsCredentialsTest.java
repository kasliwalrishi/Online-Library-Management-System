package library;
public final class WindowsCredentialsTest {
  public static void main(String[] args) {
    if(!WindowsCredentials.available())throw new AssertionError("Windows is required");
    String original="Local test phrase: !@#$% - Unicode \u03a9";
    String encrypted=WindowsCredentials.protect(original);
    if(encrypted.equals(original)||encrypted.contains(original))throw new AssertionError("Password not protected");
    if(!WindowsCredentials.unprotect(encrypted).equals(original))throw new AssertionError("DPAPI round trip failed");
    byte[] bytes=java.util.Base64.getDecoder().decode(encrypted);bytes[bytes.length-1]^=1;
    try{WindowsCredentials.unprotect(java.util.Base64.getEncoder().encodeToString(bytes));throw new AssertionError("Corrupted credential accepted");}catch(com.sun.jna.platform.win32.Win32Exception expected){}
    System.out.println("PASS Windows DPAPI encryption, round trip and tamper detection");
  }
}
