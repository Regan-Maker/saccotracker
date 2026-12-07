package saccotracker;

/** Small helpers shared by the whole application (formatting, parsing, HTML safety). */
public final class Util {

    private Util() { }

    public static String money(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.005) {
            return "UGX " + String.format("%,.0f", v);
        }
        return "UGX " + String.format("%,.2f", v);
    }

    /** Reads an amount typed by the user (commas / "UGX" allowed). Must be greater than 0. */
    public static double parseAmount(String text) {
        if (text == null) {
            throw new NumberFormatException("empty");
        }
        String s = text.replace(",", "").replace("UGX", "").replace("ugx", "").trim();
        double v = Double.parseDouble(s);
        if (!(v > 0) || v >= 1_000_000_000_000.0) {
            throw new NumberFormatException("amount out of range");
        }
        return v;
    }

    /**
     * Cleans a phone number and returns it in international form (+256772123456),
     * or null if it is not a valid number. Accepts 0772123456, 772123456,
     * 256772123456, +256 772 123 456 and other international numbers (+ then 9-15 digits).
     */
    public static String normalizePhone(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.replaceAll("[\\s\\-().]", "");
        boolean plus = s.startsWith("+");
        String d = plus ? s.substring(1) : s;
        if (!d.matches("[0-9]+")) {
            return null;
        }
        if (plus) {
            return d.length() >= 9 && d.length() <= 15 && d.charAt(0) != '0' ? "+" + d : null;
        }
        if (d.startsWith("256") && d.length() == 12) {
            return "+" + d;
        }
        if (d.startsWith("0") && d.length() == 10) {
            return "+256" + d.substring(1);
        }
        if (d.length() == 9 && d.charAt(0) != '0') {
            return "+256" + d;
        }
        return null;
    }

    /** Escapes text so it is safe to place inside HTML (prevents script injection). */
    public static String esc(Object o) {
        if (o == null) {
            return "";
        }
        String s = o.toString();
        StringBuilder sb = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&': sb.append("&amp;"); break;
                case '<': sb.append("&lt;"); break;
                case '>': sb.append("&gt;"); break;
                case '"': sb.append("&quot;"); break;
                case '\'': sb.append("&#39;"); break;
                default: sb.append(c);
            }
        }
        return sb.toString();
    }
}
