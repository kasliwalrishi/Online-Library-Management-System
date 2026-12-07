package library;
public final class PasswordTests {
    public static void main(String[] args) {
        String a = Passwords.hash("sample-password");
        String b = Passwords.hash("sample-password");
        if (a.equals(b) || !Passwords.verify("sample-password", a) || Passwords.verify("wrong", a)
                || !Passwords.verify("legacy", "legacy") || Passwords.verify("wrong", "legacy")
                || Passwords.verify("x", "pbkdf2-sha256$garbage")) throw new AssertionError("Password test failed");
        System.out.println("Password hashing and legacy verification passed");
    }
}
