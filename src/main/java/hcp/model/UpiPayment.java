package hcp.model;

public class UpiPayment extends Payment {
    public UpiPayment(String code, double amount) { super(code, amount); }
    @Override public String method() { return "UPI"; }
    @Override public void validate(String ref) {
        if (ref == null || !ref.trim().matches("[\\w.\\-]{2,}@[a-zA-Z]{2,}"))
            throw new IllegalArgumentException("Enter a valid UPI ID, for example name@okbank.");
    }
}
