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
