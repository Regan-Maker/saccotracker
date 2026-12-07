package saccotracker;

import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * INHERITANCE: Member and Treasurer both extend User and inherit the shared
 * fields (userId, name, phoneContact, email, passwordHash) instead of
 * duplicating them.
 *
 * POLYMORPHISM (overriding): dashboardPath() is abstract here; each
 * subclass renders its own dashboard.
 */
public abstract class User implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String userId;
    private final String name;
    private String phoneContact;
    private String alternativePhone;
    private String email;
    private byte[] passwordHash;

    protected User(String userId, String name, String phoneContact, String email, byte[] passwordHash) {
        this.userId = userId;
        this.name = name;
        this.phoneContact = phoneContact;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    // ---- getters ----------------------------------------------------------
    public String getUserId() { return userId; }
    public String getName() { return name; }
    public String getPhoneContact() { return phoneContact; }
    public String getEmail() { return email; }
    /** Second number to reach the person on (may be null or empty). */
    public String getAlternativePhone() { return alternativePhone == null ? "" : alternativePhone; }

    /** Updates how the person can be contacted (numbers must already be validated). */
    public void updateContact(String phone, String alternativePhone, String email) {
        if (phone == null || phone.isBlank()) {
            throw new IllegalArgumentException("A phone number is required.");
        }
        this.phoneContact = phone;
        this.alternativePhone = alternativePhone == null ? "" : alternativePhone;
        this.email = (email == null || email.isBlank()) ? "-" : email;
    }

    // ---- password handling (only a SHA-256 hash is ever stored) -----------
    public static byte[] hashPassword(String plain) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return md.digest(plain.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public boolean checkPassword(String plain) {
        return MessageDigest.isEqual(passwordHash, hashPassword(plain));
    }

    public void changePassword(byte[] newHash) {
        if (newHash == null || newHash.length == 0) {
            throw new IllegalArgumentException("Password hash cannot be empty.");
        }
        this.passwordHash = newHash;
    }

    // ---- polymorphic behaviour -------------------------------------------
    /**
     * The web page of this user's own dashboard (overridden in Member and
     * Treasurer, each sending the user to a different page).
     */
    public abstract String dashboardPath();
}
