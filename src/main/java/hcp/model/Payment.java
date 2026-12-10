package hcp.model;

import hcp.ds.Hashing;

/** Abstract payment: each method validates its own input (polymorphism). */
public abstract class Payment {
    protected final String bookingCode;
    protected final double amount;

    protected Payment(String bookingCode, double amount) { this.bookingCode = bookingCode; this.amount = amount; }

    public abstract String method();
    /** @throws IllegalArgumentException with a user-friendly message when the input is invalid */
    public abstract void validate(String ref);

    public String txnId() {
        return "TXN" + Hashing.sha256(bookingCode + method() + System.nanoTime()).substring(0, 10).toUpperCase();
    }

    public static Payment of(String method, String code, double amount) {
        switch (method == null ? "" : method.toUpperCase()) {
            case "CARD": return new CardPayment(code, amount);
            case "UPI":  return new UpiPayment(code, amount);
            case "CASH": return new CashPayment(code, amount);
            default: throw new IllegalArgumentException("Choose a payment method.");
        }
    }
}
