package saccotracker;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * A savings contribution. ENCAPSULATION: amount is private and the setter
 * rejects negative or zero values, so bad financial data cannot enter.
 * As a Payable, making a payment GROWS the member's savings balance.
 */
public class Contribution implements Payable, Serializable {

    private static final long serialVersionUID = 1L;

    private final String contributionId;
    private final Member owner;
    private double amount;
    private LocalDate contributionDate;
    private final String type;
    private boolean posted;

    public Contribution(String contributionId, Member owner, String type) {
        this.contributionId = contributionId;
        this.owner = owner;
        this.type = type;
        this.contributionDate = LocalDate.now();
    }

    // ---- encapsulated amount ---------------------------------------------
    public double getAmount() { return amount; }

    public void setAmount(double amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("A contribution must be greater than zero.");
        }
        this.amount = amount;
    }

    public String getContributionId() { return contributionId; }
    public String getMemberId() { return owner.getUserId(); }
    public LocalDate getContributionDate() { return contributionDate; }
    public String getType() { return type; }

    /** Records the contribution and grows the member's running savings balance. */
    @Override
    public void makePayment(double amount) {
        if (posted) {
            throw new IllegalStateException("This contribution was already recorded.");
        }
        setAmount(amount);
        owner.addToSavings(amount);
        this.contributionDate = LocalDate.now();
        this.posted = true;
    }

}
