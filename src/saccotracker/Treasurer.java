package saccotracker;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * The SACCO treasurer: records contributions and repayments, approves loans
 * and searches members. Overrides dashboardPath() from User to open a
 * dashboard with group-wide totals and pending loan requests.
 *
 * POLYMORPHISM (overloading): searchMember(String name) vs searchMember(int memberId).
 */
public class Treasurer extends User {

    private static final long serialVersionUID = 1L;
    public static final String DEFAULT_USER_ID = "T001";

    /**
     * Code a person must know to register as a Treasurer. Set the environment
     * variable TREASURER_CODE on the server to change it (default: SACCO2026).
     */
    public static String registrationCode() {
        String env = System.getenv("TREASURER_CODE");
        return (env == null || env.isBlank()) ? "SACCO2026" : env.trim();
    }
    /** Group guideline shown to the treasurer when reviewing a loan. */
    public static final int LOAN_TO_SAVINGS_MULTIPLE = 3;

    private final String treasuryAccountId;
    private LocalDate lastAuditDate;
    private final boolean isAuthorized = true;

    public Treasurer(String id, String name, String contact, String email, byte[] passwordHash,
                     String treasuryAccountId) {
        super(id, name, contact, email, passwordHash);
        this.treasuryAccountId = treasuryAccountId;
    }

    public String getTreasuryAccountId() { return treasuryAccountId; }
    public LocalDate getLastAuditDate() { return lastAuditDate; }
    public boolean isDefaultTreasurer() { return DEFAULT_USER_ID.equalsIgnoreCase(getUserId()); }

    /** The largest loan the group guideline suggests for this member. */
    public double loanGuidelineFor(Member m) {
        return m.getCurrentContributionAmount() * LOAN_TO_SAVINGS_MULTIPLE;
    }

    // ---- core operations --------------------------------------------------

    /** Accepts a payment on ANY Payable (contribution or loan repayment). */
    public void receivePayment(Payable item, double amount) {
        if (!isAuthorized) {
            throw new IllegalStateException("This treasurer is not authorised to receive payments.");
        }
        item.makePayment(amount);
        lastAuditDate = LocalDate.now();
    }

    /** Approves a pending loan request by its ID. */
    public void approveLoan(String loanId) {
        if (!isAuthorized) {
            throw new IllegalStateException("This treasurer is not authorised to approve loans.");
        }
        Loan loan = DataStore.get().findLoan(loanId);
        if (loan == null) {
            throw new IllegalArgumentException("No loan found with ID " + loanId);
        }
        loan.approve();
        lastAuditDate = LocalDate.now();
    }

    // ---- overloaded search ------------------------------------------------

    /** Search by (part of a) name; case-insensitive. An empty text lists everyone. */
    public List<Member> searchMember(String name) {
        List<Member> found = new ArrayList<>();
        String q = name.toLowerCase().trim();
        for (Member m : DataStore.get().getMembers()) {
            if (m.getName().toLowerCase().contains(q)) {
                found.add(m);
            }
        }
        return found;
    }

    /** Search by member number, e.g. 204 finds member M204. Returns null if absent. */
    public Member searchMember(int memberId) {
        return DataStore.get().findMemberById("M" + memberId);
    }

    /** Treasurer dashboard (overridden): group-wide totals and pending requests. */
    @Override
    public String dashboardPath() {
        return "/treasurer";
    }
}
