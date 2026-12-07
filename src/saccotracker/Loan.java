package saccotracker;

import java.io.Serializable;
import java.time.LocalDate;

/**
 * A member loan. ENCAPSULATION: balanceRemaining is private and its setter
 * rejects negative values or anything above what is owed (totalPayable).
 * As a Payable, making a payment SHRINKS the outstanding balance.
 */
public class Loan implements Payable, Serializable {

    private static final long serialVersionUID = 1L;

    /** Group rule: flat interest of 10% on the principal. */
    public static final double DEFAULT_INTEREST_RATE = 0.10;
    /** Group rule: loans are due 90 days after approval. */
    public static final int LOAN_PERIOD_DAYS = 90;

    private final String loanId;
    private final String memberId;
    private final double principalAmount;
    private final double interestRate;
    private final double totalPayable;
    private double balanceRemaining;
    private final LocalDate applicationDate;
    private LocalDate loanDate;
    private LocalDate dueDate;
    private boolean approved;
    private boolean rejected;
    private boolean fullyPaid;

    public Loan(String loanId, String memberId, double principalAmount) {
        if (principalAmount <= 0) {
            throw new IllegalArgumentException("A loan amount must be greater than zero.");
        }
        this.loanId = loanId;
        this.memberId = memberId;
        this.principalAmount = principalAmount;
        this.interestRate = DEFAULT_INTEREST_RATE;
        this.applicationDate = LocalDate.now();
        this.totalPayable = calculateTotalPayable();
        this.balanceRemaining = totalPayable;
    }

    /** Principal plus interest, calculated automatically. */
    public final double calculateTotalPayable() {
        return round2(principalAmount + principalAmount * interestRate);
    }

    // ---- encapsulated balance --------------------------------------------
    public double getBalanceRemaining() { return balanceRemaining; }

    public void setBalanceRemaining(double value) {
        if (value < 0) {
            throw new IllegalArgumentException("The loan balance cannot go below zero.");
        }
        if (value > totalPayable) {
            throw new IllegalArgumentException("The loan balance cannot exceed what is owed ("
                    + Util.money(totalPayable) + ").");
        }
        this.balanceRemaining = round2(value);
        this.fullyPaid = this.balanceRemaining < 0.005;
    }

    /** A repayment: reduces the outstanding balance. */
    @Override
    public void makePayment(double amount) {
        if (!approved) {
            throw new IllegalStateException("This loan has not been approved yet.");
        }
        if (fullyPaid) {
            throw new IllegalStateException("This loan is already fully paid.");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("A repayment must be greater than zero.");
        }
        if (amount > balanceRemaining + 0.005) {
            throw new IllegalArgumentException("Repayment exceeds the balance remaining ("
                    + Util.money(balanceRemaining) + ").");
        }
        setBalanceRemaining(Math.max(0, balanceRemaining - amount));
    }

    // ---- workflow ---------------------------------------------------------
    public void approve() {
        if (approved || rejected) {
            throw new IllegalStateException("This loan request has already been processed.");
        }
        approved = true;
        loanDate = LocalDate.now();
        dueDate = loanDate.plusDays(LOAN_PERIOD_DAYS);
    }

    public void reject() {
        if (approved || rejected) {
            throw new IllegalStateException("This loan request has already been processed.");
        }
        rejected = true;
    }

    public boolean isPending() { return !approved && !rejected; }
    public boolean isActive() { return approved && !fullyPaid; }
    public boolean isApproved() { return approved; }
    public boolean isFullyPaid() { return fullyPaid; }
    public boolean isRejected() { return rejected; }

    public String getStatus() {
        if (rejected) return "REJECTED";
        if (!approved) return "PENDING";
        return fullyPaid ? "PAID" : "ACTIVE";
    }

    // ---- getters ----------------------------------------------------------
    public String getLoanId() { return loanId; }
    public String getMemberId() { return memberId; }
    public double getPrincipalAmount() { return principalAmount; }
    public double getInterestRate() { return interestRate; }
    public int getInterestPercent() { return (int) Math.round(interestRate * 100); }
    public double getTotalPayable() { return totalPayable; }
    public LocalDate getApplicationDate() { return applicationDate; }
    public LocalDate getLoanDate() { return loanDate; }
    public LocalDate getDueDate() { return dueDate; }


    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
