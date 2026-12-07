package saccotracker;

/**
 * ABSTRACTION: a strict contract for anything that money can be paid into or
 * against. Contribution (grows a savings balance) and Loan (shrinks a debt)
 * both implement it, but code that just calls makePayment() never needs to
 * know which of the two it is dealing with.
 */
public interface Payable {

    /**
     * Applies a payment of the given amount (in UGX).
     *
     * @throws IllegalArgumentException if the amount is invalid
     * @throws IllegalStateException    if the item cannot accept payments yet
     */
    void makePayment(double amount);
}
