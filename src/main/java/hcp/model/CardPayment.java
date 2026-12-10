package hcp.model;

public class CardPayment extends Payment {
    public CardPayment(String code, double amount) { super(code, amount); }
    @Override public String method() { return "CARD"; }
    @Override public void validate(String ref) {
        String n = ref == null ? "" : ref.replaceAll("[\\s-]", "");
        if (!n.matches("\\d{16}") || !luhn(n)) throw new IllegalArgumentException("Enter a valid 16-digit card number (demo: 4111 1111 1111 1111).");
    }
    private static boolean luhn(String n) {
        int sum = 0; boolean dbl = false;
        for (int i = n.length() - 1; i >= 0; i--) {
            int d = n.charAt(i) - '0';
            if (dbl) { d *= 2; if (d > 9) d -= 9; }
            sum += d; dbl = !dbl;
        }
        return sum % 10 == 0;
    }
}
