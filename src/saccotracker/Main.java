package saccotracker;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import saccotracker.Views.Flash;

/**
 * SACCO Member & Loan Tracker (web version) - entry point.
 * Starts a small web server (built into Java, no extra libraries) and serves
 * the login page, member dashboard and treasurer dashboard.
 */
public class Main {

    /** One lock keeps the shared in-memory DataStore safe when several people use the site at once. */
    private static final Object LOCK = new Object();
    private static final long SESSION_MS = 8L * 60 * 60 * 1000;
    private static final long RESET_TOKEN_MS = 30L * 60 * 1000;
    private static final long RESET_REQUEST_COOLDOWN_MS = 60L * 1000;
    private static final int MAX_BODY = 64 * 1024;
    private static final SecureRandom RANDOM = new SecureRandom();

    private static final class Session {
        final String userId;
        long lastSeen = System.currentTimeMillis();
        Flash flash;
        Session(String userId) { this.userId = userId; }
    }

    private static final class Attempts {
        int failures;
        long lockedUntil;
    }

    private static final Map<String, Session> SESSIONS = new ConcurrentHashMap<>();
    private static final Map<String, Attempts> ATTEMPTS = new ConcurrentHashMap<>();
    private record PasswordReset(String userId, long expiresAt) { }
    private static final Map<String, PasswordReset> PASSWORD_RESETS = new ConcurrentHashMap<>();
    private static final Map<String, Long> RESET_REQUESTS = new ConcurrentHashMap<>();

    public static void main(String[] args) throws IOException {
        DataStore.get();                                   // load saved records (or create the default treasurer)
        int port = 8080;
        String env = System.getenv("PORT");
        if (env != null && !env.isBlank()) {
            port = Integer.parseInt(env.trim());
        }
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0",port), 0);
        server.createContext("/", Main::handle);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("SACCO Tracker running on http://localhost:" + port);
    }

    // =====================================================================
    // routing
    // =====================================================================
    private static void handle(HttpExchange ex) throws IOException {
        try {
            if ("HEAD".equalsIgnoreCase(ex.getRequestMethod())) {
            ex.sendResponseHeaders(200, -1);
            ex.close();
            return;
        }
            String method = ex.getRequestMethod();
            String path = ex.getRequestURI().getPath();
            Map<String, String> query = parseForm(ex.getRequestURI().getRawQuery());
            Map<String, String> form = "POST".equals(method) ? parseForm(readBody(ex)) : new HashMap<>();

            if ("/healthz".equals(path)) {
                send(ex, 200, "ok", null);
                return;
            }
            synchronized (LOCK) {
                route(ex, method, path, query, form);
            }
        } catch (Exception e) {
            e.printStackTrace();
            send(ex, 500, "<h1>Something went wrong</h1><p>Please go back and try again.</p>", null);
        } finally {
            ex.close();
        }
    }

    private static void route(HttpExchange ex, String method, String path, Map<String, String> q,
                              Map<String, String> f) throws IOException {
        purgeOldSessions();
        String sid = cookie(ex, "SID");
        Session session = sid == null ? null : SESSIONS.get(sid);
        User user = session == null ? null : DataStore.get().findUser(session.userId);
        boolean post = "POST".equals(method);

        // ---- public pages ----
        if (path.equals("/forgot-password") && !post) {
            send(ex, 200, Views.forgotPasswordPage(null, q.getOrDefault("userId", "")), null);
            return;
        }
        if (path.equals("/forgot-password") && post) {
            doForgotPassword(ex, f);
            return;
        }
        if (path.equals("/reset-password") && !post) {
            String token = q.getOrDefault("token", "");
            send(ex, 200, Views.resetPasswordPage(null, token, findPasswordReset(token) != null), null);
            return;
        }
        if (path.equals("/reset-password") && post) {
            doResetPassword(ex, f);
            return;
        }
        if (path.equals("/") && !post) {
            if (user != null) {
                redirect(ex, user.dashboardPath(), null);
            } else {
                send(ex, 200, Views.loginPage(null, "login", new HashMap<>()), null);
            }
            return;
        }
        if (path.equals("/login") && post) {
            doLogin(ex, f);
            return;
        }
        if (path.equals("/register") && post) {
            doRegister(ex, f);
            return;
        }
        if (path.equals("/logout") && post) {
            if (sid != null) {
                SESSIONS.remove(sid);
            }
            redirect(ex, "/", "SID=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax");
            return;
        }

        // ---- everything below needs a signed-in user ----
        if (user == null) {
            redirect(ex, "/", null);
            return;
        }
        Flash flash = session.flash;
        session.flash = null;
        session.lastSeen = System.currentTimeMillis();

        if (user instanceof Member m) {
            if (path.equals("/member") && !post) {
                send(ex, 200, Views.memberPage(m, q.getOrDefault("tab", "savings"), flash), null);
            } else if (path.equals("/member/password") && post) {
                changePassword(ex, session, sid, m, f, "/member?tab=password");
            } else if (path.equals("/member/apply") && post) {
                memberApply(ex, session, m, f);
            } else if (path.equals("/member/profile") && post) {
                updateProfile(ex, session, m, f, "/member?tab=profile");
            } else {
                forbiddenOrMissing(ex, user, path);
            }
        } else if (user instanceof Treasurer t) {
            if (path.equals("/treasurer") && !post) {
                send(ex, 200, Views.treasurerPage(t, q.getOrDefault("tab", "contrib"), q.get("m"),
                        q.getOrDefault("by", "name"), q.getOrDefault("q", "").trim(), flash), null);
            } else if (post && path.equals("/treasurer/password")) {
                changePassword(ex, session, sid, t, f, "/treasurer?tab=password");
            } else if (post && path.equals("/treasurer/profile")) {
                updateProfile(ex, session, t, f, "/treasurer?tab=profile");
            } else if (post && path.equals("/treasurer/contribute")) {
                treasurerContribute(ex, session, t, f);
            } else if (post && path.equals("/treasurer/approve")) {
                treasurerApprove(ex, session, t, f);
            } else if (post && path.equals("/treasurer/reject")) {
                treasurerReject(ex, session, f);
            } else if (post && path.equals("/treasurer/repay")) {
                treasurerRepay(ex, session, t, f);
            } else {
                forbiddenOrMissing(ex, user, path);
            }
        }
    }

    private static void forbiddenOrMissing(HttpExchange ex, User user, String path) throws IOException {
        if (path.startsWith("/member") || path.startsWith("/treasurer")) {
            redirect(ex, user.dashboardPath(), null);     // wrong role: send them to their own dashboard
        } else {
            send(ex, 404, Views.notFound(), null);
        }
    }

    // =====================================================================
    // login / register
    // =====================================================================
    private static void doLogin(HttpExchange ex, Map<String, String> f) throws IOException {
        String id = f.getOrDefault("userId", "").trim().toUpperCase();
        String pass = f.getOrDefault("password", "");
        Map<String, String> keep = new HashMap<>();
        keep.put("userId", id);
        if (id.isEmpty() || pass.isEmpty()) {
            send(ex, 200, Views.loginPage(new Flash("danger", "Please enter your User ID and password."), "login", keep), null);
            return;
        }
        Attempts a = ATTEMPTS.computeIfAbsent(id, k -> new Attempts());
        long now = System.currentTimeMillis();
        if (a.lockedUntil > now) {
            send(ex, 429, Views.loginPage(new Flash("danger", "Too many failed attempts. Please wait "
                    + ((a.lockedUntil - now) / 1000 + 1) + " seconds and try again."), "login", keep), null);
            return;
        }
        User user = DataStore.get().findUser(id);
        if (user != null && user.checkPassword(pass)) {
            ATTEMPTS.remove(id);
            String sid = newToken();
            SESSIONS.put(sid, new Session(user.getUserId()));
            redirect(ex, user.dashboardPath(), sessionCookie(ex, sid));
            return;
        }
        a.failures++;
        String msg;
        if (a.failures >= 3) {
            a.lockedUntil = now + 8000;
            a.failures = 0;
            msg = "Too many failed attempts. Please wait 8 seconds and try again.";
        } else {
            msg = "Wrong User ID or password. Attempt " + a.failures + " of 3.";
        }
        send(ex, 401, Views.loginPage(new Flash("danger", msg), "login", keep), null);
    }

    private static void doForgotPassword(HttpExchange ex, Map<String, String> f) throws IOException {
        String id = f.getOrDefault("userId", "").trim().toUpperCase();
        String email = f.getOrDefault("email", "").trim();
        if (!EmailService.isConfigured()) {
            send(ex, 503, Views.forgotPasswordPage(new Flash("danger",
                    "Password recovery is not available right now. Please contact the administrator."), id), null);
            return;
        }

        User user = DataStore.get().findUser(id);
        if (user != null && validEmail(user.getEmail()) && user.getEmail().equalsIgnoreCase(email)) {
            long now = System.currentTimeMillis();
            Long lastRequest = RESET_REQUESTS.get(user.getUserId());
            if (lastRequest == null || now - lastRequest >= RESET_REQUEST_COOLDOWN_MS) {
                String token = newToken();
                String tokenHash = hashToken(token);
                PASSWORD_RESETS.entrySet().removeIf(entry -> entry.getValue().expiresAt() <= now);
                PASSWORD_RESETS.entrySet().removeIf(entry -> entry.getValue().userId().equals(user.getUserId()));
                PASSWORD_RESETS.put(tokenHash, new PasswordReset(user.getUserId(), now + RESET_TOKEN_MS));
                try {
                    EmailService.sendPasswordReset(user.getEmail(), token);
                    RESET_REQUESTS.put(user.getUserId(), now);
                } catch (IllegalStateException e) {
                    PASSWORD_RESETS.remove(tokenHash);
                    System.err.println("Password reset email failed: " + e.getMessage());
                    send(ex, 503, Views.forgotPasswordPage(new Flash("danger",
                            "We could not send a reset email right now. Please try again later."), id), null);
                    return;
                }
            }
        }

        send(ex, 200, Views.forgotPasswordPage(new Flash("success",
                "If the User ID and email match an account, a password reset link has been sent."), id), null);
    }

    private static void doResetPassword(HttpExchange ex, Map<String, String> f) throws IOException {
        String token = f.getOrDefault("token", "");
        PasswordReset reset = findPasswordReset(token);
        if (reset == null) {
            send(ex, 400, Views.resetPasswordPage(new Flash("danger",
                    "This reset link is invalid or has expired. Request a new one."), "", false), null);
            return;
        }

        String password = f.getOrDefault("newPassword", "");
        String confirm = f.getOrDefault("confirm", "");
        if (password.length() < 6 || password.length() > 128) {
            send(ex, 400, Views.resetPasswordPage(new Flash("danger",
                    "Your password must be between 6 and 128 characters."), token, true), null);
            return;
        }
        if (!password.equals(confirm)) {
            send(ex, 400, Views.resetPasswordPage(new Flash("danger",
                    "The two passwords do not match."), token, true), null);
            return;
        }

        User user = DataStore.get().findUser(reset.userId());
        if (user == null || !PASSWORD_RESETS.remove(hashToken(token), reset)) {
            send(ex, 400, Views.resetPasswordPage(new Flash("danger",
                    "This reset link is invalid or has expired. Request a new one."), "", false), null);
            return;
        }
        user.changePassword(User.hashPassword(password));
        DataStore.get().save();
        PASSWORD_RESETS.entrySet().removeIf(entry -> entry.getValue().userId().equals(user.getUserId()));
        revokeUserSessions(user.getUserId(), null);
        RESET_REQUESTS.remove(user.getUserId());
        send(ex, 200, Views.loginPage(new Flash("success",
                "Your password has been reset. Sign in with your new password."),
                "login", Map.of("userId", user.getUserId())), "SID=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax");
    }

    private static void changePassword(HttpExchange ex, Session session, String sid, User user,
                                      Map<String, String> f, String back) throws IOException {
        String current = f.getOrDefault("currentPassword", "");
        String password = f.getOrDefault("newPassword", "");
        String confirm = f.getOrDefault("confirm", "");
        if (!user.checkPassword(current)) {
            session.flash = new Flash("danger", "Your current password is incorrect.");
        } else if (password.length() < 6 || password.length() > 128) {
            session.flash = new Flash("danger", "Your new password must be between 6 and 128 characters.");
        } else if (!password.equals(confirm)) {
            session.flash = new Flash("danger", "The new passwords do not match.");
        } else {
            user.changePassword(User.hashPassword(password));
            DataStore.get().save();
            revokeUserSessions(user.getUserId(), sid);
            session.flash = new Flash("success", "Your password has been changed.");
        }
        redirect(ex, back, null);
    }

    private static PasswordReset findPasswordReset(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        PasswordReset reset = PASSWORD_RESETS.get(hashToken(token));
        if (reset != null && reset.expiresAt() <= System.currentTimeMillis()) {
            PASSWORD_RESETS.remove(hashToken(token), reset);
            return null;
        }
        return reset;
    }

    private static String hashToken(String token) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private static boolean validEmail(String email) {
        return email != null && email.length() <= 120 && email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    }

    private static void revokeUserSessions(String userId, String keepSid) {
        SESSIONS.entrySet().removeIf(entry -> entry.getValue().userId.equals(userId)
                && !entry.getKey().equals(keepSid));
    }

    private static void doRegister(HttpExchange ex, Map<String, String> f) throws IOException {
        boolean treasurer = "Treasurer".equals(f.get("type"));
        String name = f.getOrDefault("name", "").trim().replaceAll("\\s+", " ");
        String phoneRaw = f.getOrDefault("phone", "").trim();
        String altRaw = f.getOrDefault("altPhone", "").trim();
        String email = f.getOrDefault("email", "").trim();
        String address = f.getOrDefault("address", "").trim();
        String kinName = f.getOrDefault("kinName", "").trim();
        String kinRaw = f.getOrDefault("kinPhone", "").trim();
        String pass = f.getOrDefault("regPassword", "");
        String confirm = f.getOrDefault("confirm", "");
        Map<String, String> keep = new HashMap<>();
        keep.put("type", treasurer ? "Treasurer" : "Member");
        keep.put("name", name);
        keep.put("phone", phoneRaw);
        keep.put("altPhone", altRaw);
        keep.put("email", email);
        keep.put("address", address);
        keep.put("kinName", kinName);
        keep.put("kinPhone", kinRaw);

        DataStore store = DataStore.get();
        String phone = Util.normalizePhone(phoneRaw);
        String alt = altRaw.isEmpty() ? "" : Util.normalizePhone(altRaw);
        String kinPhone = kinRaw.isEmpty() ? "" : Util.normalizePhone(kinRaw);
        String error = null;
        if (treasurer && !Treasurer.registrationCode().equals(f.getOrDefault("code", ""))) {
            error = "Wrong authorisation code. Treasurer account not created.";
        } else if (name.length() < 2) {
            error = "Please enter your full name.";
        } else if (name.length() > 80 || email.length() > 120 || address.length() > 120 || kinName.length() > 80) {
            error = "One of the entries is too long.";
        } else if (phone == null) {
            error = "Enter a valid phone number, e.g. 0772123456 or +256772123456.";
        } else if (alt == null) {
            error = "The alternative phone number is not valid, e.g. 0752123456.";
        } else if (alt.equals(phone)) {
            error = "The alternative phone must be different from your main phone.";
        } else if (!treasurer && kinPhone == null) {
            error = "The next of kin phone number is not valid.";
        } else if (!treasurer && !kinRaw.isEmpty() && kinName.isEmpty()) {
            error = "Please also enter the next of kin's name.";
        } else if (!validEmail(email)) {
            error = "Enter a valid email address. It will be used for password recovery.";
        } else if (store.findByPhone(phone) != null) {
            error = "This phone number is already registered (User ID " + store.findByPhone(phone).getUserId()
                    + "). Please log in, or use a different number.";
        } else if (pass.length() < 6) {
            error = "Your password must have at least 6 characters.";
        } else if (pass.length() > 128) {
            error = "Your password cannot be longer than 128 characters.";
        } else if (!pass.equals(confirm)) {
            error = "The two passwords do not match.";
        }
        if (error != null) {
            send(ex, 400, Views.loginPage(new Flash("danger", error), "register", keep), null);
            return;
        }
        byte[] hash = User.hashPassword(pass);
        String id;
        if (treasurer) {
            id = store.newTreasurerId();
            Treasurer t = new Treasurer(id, name, phone, email.isEmpty() ? "-" : email, hash, "TA-" + id.substring(1));
            t.updateContact(phone, alt, email);
            store.addTreasurer(t);
        } else {
            id = store.newMemberId();
            Member m = new Member(id, name, phone, email.isEmpty() ? "-" : email, hash, id);
            m.updateContact(phone, alt, email);
            m.updateProfile(address, kinName, kinPhone);
            store.addMember(m);
        }
        store.save();
        Map<String, String> next = new HashMap<>();
        next.put("userId", id);
        send(ex, 200, Views.loginPage(new Flash("success", (treasurer ? "Treasurer" : "Member")
                + " account created for " + name + ".\nYour User ID is: " + id + "\nPhone on record: " + phone
                + "\nRemember your User ID - you need it to log in."), "login", next), null);
    }

    /** Lets any signed-in person change their own phone numbers, email, address and next of kin. */
    private static void updateProfile(HttpExchange ex, Session s, User u, Map<String, String> f, String back) throws IOException {
        DataStore store = DataStore.get();
        String phone = Util.normalizePhone(f.getOrDefault("phone", ""));
        String altRaw = f.getOrDefault("altPhone", "").trim();
        String alt = altRaw.isEmpty() ? "" : Util.normalizePhone(altRaw);
        String email = f.getOrDefault("email", "").trim();
        String kinRaw = f.getOrDefault("kinPhone", "").trim();
        String kinPhone = kinRaw.isEmpty() ? "" : Util.normalizePhone(kinRaw);
        String kinName = f.getOrDefault("kinName", "").trim();
        String address = f.getOrDefault("address", "").trim();
        String error = null;
        User other = phone == null ? null : store.findByPhone(phone);
        if (phone == null) {
            error = "Enter a valid phone number, e.g. 0772123456 or +256772123456.";
        } else if (alt == null) {
            error = "The alternative phone number is not valid.";
        } else if (alt.equals(phone)) {
            error = "The alternative phone must be different from your main phone.";
        } else if (u instanceof Member && kinPhone == null) {
            error = "The next of kin phone number is not valid.";
        } else if (u instanceof Member && !kinRaw.isEmpty() && kinName.isEmpty()) {
            error = "Please also enter the next of kin's name.";
        } else if (!validEmail(email)) {
            error = "Enter a valid email address. It is required for password recovery.";
        } else if (email.length() > 120 || address.length() > 120 || kinName.length() > 80) {
            error = "One of the entries is too long.";
        } else if (other != null && !other.getUserId().equals(u.getUserId())) {
            error = "That phone number already belongs to another account.";
        }
        if (error != null) {
            s.flash = new Flash("danger", error);
        } else {
            u.updateContact(phone, alt, email);
            if (u instanceof Member m) {
                m.updateProfile(address, kinName, kinPhone);
            }
            store.save();
            s.flash = new Flash("success", "Your contact details were saved.\nPhone on record: " + phone);
        }
        redirect(ex, back, null);
    }

    // =====================================================================
    // member actions
    // =====================================================================
    private static void memberApply(HttpExchange ex, Session s, Member m, Map<String, String> f) throws IOException {
        double amount;
        try {
            amount = Util.parseAmount(f.get("amount"));
        } catch (NumberFormatException e) {
            s.flash = new Flash("danger", "Please enter a valid amount greater than zero.");
            redirect(ex, "/member?tab=apply", null);
            return;
        }
        try {
            Loan loan = m.applyForLoan(amount);
            s.flash = new Flash("success", "Loan request submitted. Awaiting Treasurer approval.\nReference: "
                    + loan.getLoanId() + "\nAmount: " + Util.money(loan.getPrincipalAmount())
                    + "\nYou will repay: " + Util.money(loan.getTotalPayable()));
            redirect(ex, "/member?tab=loans", null);
        } catch (IllegalStateException | IllegalArgumentException e) {
            s.flash = new Flash("danger", e.getMessage());
            redirect(ex, "/member?tab=apply", null);
        }
    }

    // =====================================================================
    // treasurer actions
    // =====================================================================
    private static void treasurerContribute(HttpExchange ex, Session s, Treasurer t, Map<String, String> f) throws IOException {
        DataStore store = DataStore.get();
        Member m = store.findMemberById(f.getOrDefault("member", ""));
        String back = "/treasurer?tab=contrib&m=" + enc(f.getOrDefault("member", ""));
        if (m == null) {
            s.flash = new Flash("danger", "No members have registered yet.");
            redirect(ex, back, null);
            return;
        }
        double amount;
        try {
            amount = Util.parseAmount(f.get("amount"));
        } catch (NumberFormatException e) {
            s.flash = new Flash("danger", "Please enter a valid amount greater than zero.");
            redirect(ex, back, null);
            return;
        }
        try {
            Contribution c = m.createContribution(store.newContributionId());
            t.receivePayment(c, amount);                    // Payable: grows the savings balance
            store.addContribution(c);
            store.save();
            s.flash = new Flash("success", "Contribution recorded.\nMember: " + m.getName() + " (" + m.getUserId() + ")\n"
                    + "Amount: " + Util.money(c.getAmount()) + "\nContribution ID: " + c.getContributionId()
                    + "\nNew savings balance: " + Util.money(m.getCurrentContributionAmount()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            s.flash = new Flash("danger", e.getMessage());
        }
        redirect(ex, back, null);
    }

    private static void treasurerApprove(HttpExchange ex, Session s, Treasurer t, Map<String, String> f) throws IOException {
        DataStore store = DataStore.get();
        Loan loan = store.findLoan(f.getOrDefault("loan", ""));
        try {
            if (loan == null) {
                throw new IllegalArgumentException("No loan found with that ID.");
            }
            Member m = store.findMemberById(loan.getMemberId());
            t.approveLoan(loan.getLoanId());
            store.save();
            s.flash = new Flash("success", "LOAN APPROVED!\nLoan ID: " + loan.getLoanId() + "\nMember: " + m.getName()
                    + "\nInterest Rate: " + loan.getInterestPercent() + "%\nBalance: " + Util.money(loan.getBalanceRemaining())
                    + "\nDue date: " + loan.getDueDate());
        } catch (IllegalStateException | IllegalArgumentException e) {
            s.flash = new Flash("danger", e.getMessage());
        }
        redirect(ex, "/treasurer?tab=requests", null);
    }

    private static void treasurerReject(HttpExchange ex, Session s, Map<String, String> f) throws IOException {
        DataStore store = DataStore.get();
        Loan loan = store.findLoan(f.getOrDefault("loan", ""));
        try {
            if (loan == null) {
                throw new IllegalArgumentException("No loan found with that ID.");
            }
            loan.reject();
            store.save();
            s.flash = new Flash("info", "Loan " + loan.getLoanId() + " was rejected.");
        } catch (IllegalStateException | IllegalArgumentException e) {
            s.flash = new Flash("danger", e.getMessage());
        }
        redirect(ex, "/treasurer?tab=requests", null);
    }

    private static void treasurerRepay(HttpExchange ex, Session s, Treasurer t, Map<String, String> f) throws IOException {
        DataStore store = DataStore.get();
        String mid = f.getOrDefault("member", "");
        String back = "/treasurer?tab=repay&m=" + enc(mid);
        Member m = store.findMemberById(mid);
        Loan loan = m == null ? null : store.activeLoanFor(m.getUserId());
        if (loan == null) {
            s.flash = new Flash("danger", (m == null ? "That member" : m.getName()) + " has no active loan.");
            redirect(ex, back, null);
            return;
        }
        double amount;
        try {
            amount = Util.parseAmount(f.get("amount"));
        } catch (NumberFormatException e) {
            s.flash = new Flash("danger", "Please enter a valid amount greater than zero.");
            redirect(ex, back, null);
            return;
        }
        try {
            t.receivePayment(loan, amount);                 // Payable: shrinks the loan balance
            store.save();
            String msg = "Repayment of " + Util.money(amount) + " recorded.\nBalance remaining: "
                    + Util.money(loan.getBalanceRemaining());
            if (loan.isFullyPaid()) {
                msg += "\nLoan " + loan.getLoanId() + " is now fully repaid!";
            }
            s.flash = new Flash("success", msg);
        } catch (IllegalArgumentException | IllegalStateException e) {
            s.flash = new Flash("danger", e.getMessage());
        }
        redirect(ex, back, null);
    }

    // =====================================================================
    // sessions & http helpers
    // =====================================================================
    private static String newToken() {
        byte[] b = new byte[32];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    private static String sessionCookie(HttpExchange ex, String sid) {
        boolean https = "https".equalsIgnoreCase(ex.getRequestHeaders().getFirst("X-Forwarded-Proto"));
        return "SID=" + sid + "; Path=/; Max-Age=" + (SESSION_MS / 1000) + "; HttpOnly; SameSite=Lax" + (https ? "; Secure" : "");
    }

    private static void purgeOldSessions() {
        long cutoff = System.currentTimeMillis() - SESSION_MS;
        SESSIONS.values().removeIf(s -> s.lastSeen < cutoff);
    }

    private static String cookie(HttpExchange ex, String name) {
        String header = ex.getRequestHeaders().getFirst("Cookie");
        if (header == null) {
            return null;
        }
        for (String part : header.split(";")) {
            String p = part.trim();
            if (p.startsWith(name + "=")) {
                return p.substring(name.length() + 1);
            }
        }
        return null;
    }

    private static String readBody(HttpExchange ex) throws IOException {
        try (InputStream in = ex.getRequestBody()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                if (out.size() > MAX_BODY) {
                    throw new IOException("Request too large");
                }
            }
            return out.toString(StandardCharsets.UTF_8);
        }
    }

    private static Map<String, String> parseForm(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null || raw.isEmpty()) {
            return map;
        }
        for (String pair : raw.split("&")) {
            int i = pair.indexOf('=');
            String k = i < 0 ? pair : pair.substring(0, i);
            String v = i < 0 ? "" : pair.substring(i + 1);
            map.put(URLDecoder.decode(k, StandardCharsets.UTF_8), URLDecoder.decode(v, StandardCharsets.UTF_8));
        }
        return map;
    }

    private static String enc(String s) {
        return java.net.URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static void redirect(HttpExchange ex, String location, String setCookie) throws IOException {
        Headers h = ex.getResponseHeaders();
        h.set("Location", location);
        if (setCookie != null) {
            h.add("Set-Cookie", setCookie);
        }
        ex.sendResponseHeaders(303, -1);
    }

    private static void send(HttpExchange ex, int status, String html, String setCookie) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        Headers h = ex.getResponseHeaders();
        h.set("Content-Type", "text/html; charset=utf-8");
        h.set("Cache-Control", "no-store");
        h.set("X-Content-Type-Options", "nosniff");
        h.set("X-Frame-Options", "DENY");
        if (setCookie != null) {
            h.add("Set-Cookie", setCookie);
        }
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }
}
