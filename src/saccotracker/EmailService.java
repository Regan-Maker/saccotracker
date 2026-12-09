package saccotracker;

import jakarta.mail.Authenticator;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.PasswordAuthentication;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/** Sends account recovery mail through an administrator-configured SMTP server. */
final class EmailService {

    private EmailService() { }

    static boolean isConfigured() {
        return hasText(System.getenv("SMTP_HOST"))
                && hasText(System.getenv("SMTP_FROM_EMAIL"))
                && hasText(System.getenv("APP_BASE_URL"));
    }

    static void sendPasswordReset(String recipient, String resetUrl) {
        String host = System.getenv("SMTP_HOST");
        String from = System.getenv("SMTP_FROM_EMAIL");
        String username = System.getenv("SMTP_USERNAME");
        String password = System.getenv("SMTP_PASSWORD");
        String port = valueOrDefault(System.getenv("SMTP_PORT"), "587");
        String fromName = valueOrDefault(System.getenv("SMTP_FROM_NAME"), "SACCO Tracker");
        String baseUrl = System.getenv("APP_BASE_URL");

        if (!isConfigured()) {
            throw new IllegalStateException("Password reset email is not configured.");
        }
        if (hasText(username) != hasText(password)) {
            throw new IllegalStateException("SMTP_USERNAME and SMTP_PASSWORD must both be configured.");
        }

        String url = baseUrl.trim().replaceAll("/+$", "");
        if (!url.matches("https?://[^/\\s]+(?:/.*)?")) {
            throw new IllegalStateException("APP_BASE_URL must be an absolute HTTP or HTTPS URL.");
        }

        Properties properties = new Properties();
        properties.put("mail.smtp.host", host.trim());
        properties.put("mail.smtp.port", port);
        properties.put("mail.smtp.auth", Boolean.toString(hasText(username)));
        properties.put("mail.smtp.starttls.enable", "true");
        properties.put("mail.smtp.starttls.required", "true");
        properties.put("mail.smtp.connectiontimeout", "10000");
        properties.put("mail.smtp.timeout", "10000");
        properties.put("mail.smtp.writetimeout", "10000");

        Authenticator authenticator = hasText(username)
                ? new Authenticator() {
                    @Override
                    protected PasswordAuthentication getPasswordAuthentication() {
                        return new PasswordAuthentication(username, password);
                    }
                }
                : null;
        Session session = Session.getInstance(properties, authenticator);
        try {
            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(from.trim(), fromName, StandardCharsets.UTF_8.name()));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(recipient, true));
            message.setSubject("Reset your SACCO Tracker password", StandardCharsets.UTF_8.name());
            message.setText("A password reset was requested for your SACCO Tracker account.\n\n"
                    + "Use this link within 30 minutes to set a new password:\n"
                    + url + "/reset-password?token=" + resetUrl
                    + "\n\nIf you did not request this, you can ignore this email.",
                    StandardCharsets.UTF_8.name());
            Transport.send(message);
        } catch (MessagingException | UnsupportedEncodingException e) {
            throw new IllegalStateException("Unable to send password reset email.", e);
        }
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private static String valueOrDefault(String value, String fallback) {
        return hasText(value) ? value.trim() : fallback;
    }
}
