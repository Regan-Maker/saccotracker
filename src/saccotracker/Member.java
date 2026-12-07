package saccotracker;

/**
 * A SACCO member. Sees only their own savings and loan information.
 * Overrides dashboardPath() from User to open the member dashboard page.
 */
public class Member extends User {

    private static final long serialVersionUID = 1L;

    private final String membershipNumber;
    private double currentContributionAmount;
    private boolean membershipStatus = true;
    private String address = "";
    private String nextOfKinName = "";
    private String nextOfKinPhone = "";

    public Member(String id, String name, String contact, String email, byte[] passwordHash, String membershipNumber) {
        super(id, name, contact, email, passwordHash);
        this.membershipNumber = membershipNumber;
    }

    public String getAddress() { return address == null ? "" : address; }
    public String getNextOfKinName() { return nextOfKinName == null ? "" : nextOfKinName; }
    public String getNextOfKinPhone() { return nextOfKinPhone == null ? "" : nextOfKinPhone; }

    /** Village/address and next of kin, used by the Treasurer to reach the family if needed. */
    public void updateProfile(String address, String kinName, String kinPhone) {
        this.address = address == null ? "" : address.trim();
        this.nextOfKinName = kinName == null ? "" : kinName.trim();
        this.nextOfKinPhone = kinPhone == null ? "" : kinPhone.trim();
    }

    public String getMembershipNumber() { return membershipNumber; }
    public double getCurrentContributionAmount() { return currentContributionAmount; }
    public boolean isMembershipActive() { return membershipStatus; }

    /** Used by Contribution.makePayment(): grows the running savings balance. */
    public void addToSavings(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("Savings can only grow by a positive amount.");
        }
        currentContributionAmount += amount;
    }

    /** Creates an (unposted) contribution that the Treasurer can then receive. */
    public Contribution createContribution(String contributionId) {
        return new Contribution(contributionId, this, "SAVINGS");
    }

    /**
     * Submits a loan request for the Treasurer to review.
     *
     * @throws IllegalStateException    if group rules do not allow a new loan
     * @throws IllegalArgumentException if the amount is invalid
     */
    public Loan applyForLoan(double amount) {
        if (!membershipStatus) {
            throw new IllegalStateException("Your membership is inactive. Please see the Treasurer.");
        }
        DataStore store = DataStore.get();
        Loan open = store.openLoanFor(getUserId());
        if (open != null) {
            throw new IllegalStateException("You already have a " + open.getStatus().toLowerCase()
                    + " loan (" + open.getLoanId() + "). Clear it before applying for another.");
        }
        Loan loan = new Loan(store.newLoanId(), getUserId(), amount);
        store.addLoan(loan);
        store.save();
        return loan;
    }

    /** Member dashboard (overridden): shows only this member's own records. */
    @Override
    public String dashboardPath() {
        return "/member";
    }
}
