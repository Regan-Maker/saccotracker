package saccotracker;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Holds every record of the SACCO and saves them to a file (sacco_data.ser)
 * so nothing is lost when the program closes. Replaces the treasurer's
 * paper exercise book.
 */
public class DataStore implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final String FILE_NAME = System.getenv("DATA_FILE") != null
            ? System.getenv("DATA_FILE") : "sacco_data.ser";
    private static DataStore instance;

    private final List<Member> members = new ArrayList<>();
    private final List<Treasurer> treasurers = new ArrayList<>();
    private final List<Loan> loans = new ArrayList<>();
    private final List<Contribution> contributions = new ArrayList<>();

    private int nextMemberNo = 201;
    private int nextTreasurerNo = 1;
    private int nextLoanNo = 5521;
    private int nextContributionNo = 1001;

    private DataStore() { }

    public static synchronized DataStore get() {
        if (instance == null) {
            instance = load();
        }
        return instance;
    }

    private static DataStore load() {
        File f = new File(FILE_NAME);
        if (f.exists()) {
            try (ObjectInputStream in = new ObjectInputStream(new FileInputStream(f))) {
                return (DataStore) in.readObject();
            } catch (IOException | ClassNotFoundException | ClassCastException e) {
                System.err.println("Could not read saved data (" + e.getMessage() + "). Starting fresh.");
            }
        }
        DataStore fresh = new DataStore();
        fresh.seedDefaultTreasurer();
        fresh.save();
        return fresh;
    }

    /** First-run convenience: a default treasurer so the system can be used straight away. */
    private void seedDefaultTreasurer() {
        String pw = System.getenv("DEFAULT_TREASURER_PASSWORD");
        if (pw == null || pw.length() < 6) {
            pw = "treasurer123";
        }
        String email = System.getenv("DEFAULT_TREASURER_EMAIL");
        if (email == null || email.isBlank()) {
            email = "-";
        }
        Treasurer t = new Treasurer(newTreasurerId(), "Default Treasurer", "0700000000",
                email.trim(), User.hashPassword(pw), "TA-001");
        treasurers.add(t);
    }

    public synchronized void save() {
        try (ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(FILE_NAME))) {
            out.writeObject(this);
        } catch (IOException e) {
            System.err.println("Could not save data: " + e.getMessage());
        }
    }

    // ---- id generators ----------------------------------------------------
    public String newMemberId() { return "M" + (nextMemberNo++); }
    public String newTreasurerId() { return "T" + String.format("%03d", nextTreasurerNo++); }
    public String newLoanId() { return "L" + (nextLoanNo++); }
    public String newContributionId() { return "C" + (nextContributionNo++); }

    // ---- add --------------------------------------------------------------
    public void addMember(Member m) { members.add(m); }
    public void addTreasurer(Treasurer t) { treasurers.add(t); }
    public void addLoan(Loan l) { loans.add(l); }
    public void addContribution(Contribution c) { contributions.add(c); }

    // ---- find -------------------------------------------------------------
    public List<Member> getMembers() { return new ArrayList<>(members); }

    public Member findMemberById(String id) {
        for (Member m : members) {
            if (m.getUserId().equalsIgnoreCase(id)) return m;
        }
        return null;
    }

    public User findUser(String id) {
        Member m = findMemberById(id);
        if (m != null) return m;
        for (Treasurer t : treasurers) {
            if (t.getUserId().equalsIgnoreCase(id)) return t;
        }
        return null;
    }

    public List<Treasurer> getTreasurers() { return new ArrayList<>(treasurers); }

    /** The account that already uses this phone number (any form of it), or null. */
    public User findByPhone(String phone) {
        String wanted = Util.normalizePhone(phone);
        if (wanted == null) return null;
        List<User> all = new ArrayList<>(members);
        all.addAll(treasurers);
        for (User u : all) {
            if (wanted.equals(Util.normalizePhone(u.getPhoneContact()))) return u;
        }
        return null;
    }

    public Loan findLoan(String loanId) {
        for (Loan l : loans) {
            if (l.getLoanId().equalsIgnoreCase(loanId)) return l;
        }
        return null;
    }

    // ---- queries ----------------------------------------------------------
    public List<Loan> loansFor(String memberId) {
        List<Loan> result = new ArrayList<>();
        for (Loan l : loans) {
            if (l.getMemberId().equalsIgnoreCase(memberId)) result.add(l);
        }
        return result;
    }

    /** The member's pending or active loan, or null if they have none. */
    public Loan openLoanFor(String memberId) {
        for (Loan l : loansFor(memberId)) {
            if (l.isPending() || l.isActive()) return l;
        }
        return null;
    }

    public Loan activeLoanFor(String memberId) {
        for (Loan l : loansFor(memberId)) {
            if (l.isActive()) return l;
        }
        return null;
    }

    public List<Contribution> contributionsFor(String memberId) {
        List<Contribution> result = new ArrayList<>();
        for (Contribution c : contributions) {
            if (c.getMemberId().equalsIgnoreCase(memberId)) result.add(c);
        }
        return result;
    }

    public List<Loan> pendingLoans() {
        List<Loan> result = new ArrayList<>();
        for (Loan l : loans) {
            if (l.isPending()) result.add(l);
        }
        return result;
    }

    public double outstandingFor(String memberId) {
        double total = 0;
        for (Loan l : loansFor(memberId)) {
            if (l.isActive()) total += l.getBalanceRemaining();
        }
        return total;
    }

    // ---- group-wide totals (treasurer dashboard) -------------------------
    public int memberCount() { return members.size(); }

    public double totalSavings() {
        double t = 0;
        for (Member m : members) t += m.getCurrentContributionAmount();
        return t;
    }

    public double totalOutstanding() {
        double t = 0;
        for (Loan l : loans) {
            if (l.isActive()) t += l.getBalanceRemaining();
        }
        return t;
    }
}
