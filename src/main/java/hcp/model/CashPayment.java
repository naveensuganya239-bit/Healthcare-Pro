package hcp.model;

public class CashPayment extends Payment {
    public CashPayment(String code, double amount) { super(code, amount); }
    @Override public String method() { return "CASH"; }
    @Override public void validate(String ref) { /* nothing to check: paid at the help desk */ }
}
