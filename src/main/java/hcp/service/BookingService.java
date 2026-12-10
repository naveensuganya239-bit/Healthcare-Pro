package hcp.service;

import hcp.ApiException;
import hcp.db.Repository;
import hcp.ds.HashTable;
import hcp.hw.DeviceHub;
import hcp.model.*;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

/** Business rules. Hash tables give O(1) lookups for bookings, slot usage and packages. */
public class BookingService {
    public static final String[] SLOTS = {"09:00", "10:00", "11:00", "12:00", "14:00", "15:00", "16:00"};
    public static final int CAPACITY = 3;
    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final Repository repo;
    private final DeviceHub hub;
    private final HashTable<String, Booking> byCode = new HashTable<>();
    private final HashTable<String, Integer> slotUse = new HashTable<>();
    private final HashTable<Integer, HealthPackage> pkgs = new HashTable<>();
    private final List<HealthPackage> pkgList;
    private final SecureRandom rnd = new SecureRandom();

    public BookingService(Repository repo, DeviceHub hub) throws SQLException {
        this.repo = repo; this.hub = hub;
        pkgList = repo.packages();
        for (HealthPackage p : pkgList) pkgs.put(p.getId(), p);
        for (Booking b : repo.bookings()) {
            byCode.put(b.getCode(), b);
            if (!b.getStatus().equals("CANCELLED")) slotUse.put(b.slotKey(), used(b.slotKey()) + 1);
        }
    }

    private int used(String key) { Integer n = slotUse.get(key); return n == null ? 0 : n; }
    private static String req(Map<String, String> p, String k) {
        String v = p.get(k);
        if (v == null || v.isBlank()) throw ApiException.bad("Missing field: " + k);
        return v;
    }
    private static String digits(String s) { return s == null ? "" : s.replaceAll("\\D", ""); }

    private Booking find(String code) {
        Booking b = code == null ? null : byCode.get(code.trim().toUpperCase());
        if (b == null) throw new ApiException(404, "No booking found with that code.");
        return b;
    }
    private Booking findVerified(String code, String phone) {
        Booking b = find(code);
        if (!digits(phone).endsWith(b.getPhone()) || digits(phone).length() != 10)
            throw new ApiException(403, "The phone number does not match this booking.");
        return b;
    }

    public List<Map<String, Object>> packages() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (HealthPackage p : pkgList) out.add(p.toMap());
        return out;
    }

    public List<Map<String, Object>> slots(String date) {
        LocalDate d;
        try { d = LocalDate.parse(date); } catch (Exception e) { throw ApiException.bad("Pick a valid date."); }
        List<Map<String, Object>> out = new ArrayList<>();
        for (String s : SLOTS) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("slot", s); m.put("left", Math.max(0, CAPACITY - used(d + "|" + s)));
            out.add(m);
        }
        return out;
    }

    public synchronized Map<String, Object> book(Map<String, String> p) throws SQLException {
        String name = req(p, "name").trim();
        if (name.length() < 2 || !name.matches("[\\p{L} .'-]+")) throw ApiException.bad("Enter the patient's full name.");
        int age;
        try { age = Integer.parseInt(req(p, "age").trim()); } catch (NumberFormatException e) { throw ApiException.bad("Age must be a number."); }
        if (age < 1 || age > 120) throw ApiException.bad("Age must be between 1 and 120.");
        String phone = digits(req(p, "phone"));
        if (phone.length() != 10) throw ApiException.bad("Phone number must have 10 digits.");
        String email = req(p, "email").trim();
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) throw ApiException.bad("Enter a valid email address.");
        HealthPackage pk;
        try { pk = pkgs.get(Integer.parseInt(req(p, "packageId").trim())); } catch (NumberFormatException e) { pk = null; }
        if (pk == null) throw ApiException.bad("Choose a health package.");
        LocalDate d;
        try { d = LocalDate.parse(req(p, "date")); } catch (DateTimeParseException e) { throw ApiException.bad("Pick a valid date."); }
        if (d.isBefore(LocalDate.now()) || d.isAfter(LocalDate.now().plusDays(60))) throw ApiException.bad("Pick a date within the next 60 days.");
        String slot = req(p, "slot");
        if (!Arrays.asList(SLOTS).contains(slot)) throw ApiException.bad("Choose a time slot.");
        String key = d + "|" + slot;
        if (used(key) >= CAPACITY) throw new ApiException(409, "That slot is full. Please pick another time.");

        String code;
        do { code = newCode(); } while (byCode.get(code) != null);
        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
        Booking b = new Booking(0, code, name, age, phone, email, pk.getId(), pk.getName(), d.toString(), slot, "PENDING", pk.getPrice(), now);
        repo.insertBooking(b);
        byCode.put(code, b);
        slotUse.put(key, used(key) + 1);
        hub.push("BOOKED", "New booking", code);
        return b.toMap();
    }

    private String newCode() {
        StringBuilder sb = new StringBuilder("HC-");
        for (int i = 0; i < 6; i++) sb.append(ALPHABET.charAt(rnd.nextInt(ALPHABET.length())));
        return sb.toString();
    }

    public synchronized Map<String, Object> pay(Map<String, String> p) throws SQLException {
        Booking b = find(p.get("code"));
        if (!b.getStatus().equals("PENDING")) throw new ApiException(409, "This booking is already " + b.getStatus().toLowerCase() + ".");
        Payment pay;
        try {
            pay = Payment.of(p.get("method"), b.getCode(), b.getAmount());
            pay.validate(p.get("ref"));
        } catch (IllegalArgumentException e) {
            hub.push("ERROR", "Payment failed", b.getCode());
            throw ApiException.bad(e.getMessage());
        }
        String txn = pay.txnId();
        repo.insertPayment(b.getCode(), pay.method(), b.getAmount(), txn);
        repo.updateStatus(b.getCode(), "CONFIRMED");
        b.setStatus("CONFIRMED");
        hub.push("PAID", "Paid Rs" + (long) b.getAmount(), b.getCode());
        Map<String, Object> m = b.toMap();
        m.put("txnId", txn); m.put("method", pay.method());
        return m;
    }

    public synchronized Map<String, Object> track(String code, String phone) throws SQLException {
        Booking b = findVerified(code, phone);
        Map<String, Object> m = b.toMap();
        m.put("payment", repo.findPayment(b.getCode()));
        return m;
    }

    public synchronized Map<String, Object> cancel(String code, String phone) throws SQLException {
        Booking b = findVerified(code, phone);
        if (!b.getStatus().equals("PENDING") && !b.getStatus().equals("CONFIRMED"))
            throw new ApiException(409, "A " + b.getStatus().toLowerCase() + " booking cannot be cancelled.");
        boolean paid = b.getStatus().equals("CONFIRMED");
        repo.updateStatus(b.getCode(), "CANCELLED");
        b.setStatus("CANCELLED");
        slotUse.put(b.slotKey(), Math.max(0, used(b.slotKey()) - 1));
        hub.push("CANCELLED", "Cancelled", b.getCode());
        Map<String, Object> m = b.toMap();
        m.put("message", paid ? "Booking cancelled. Your refund will reach you in 3-5 working days." : "Booking cancelled.");
        return m;
    }

    public synchronized List<Map<String, Object>> adminList() {
        List<Booking> all = byCode.values();
        all.sort((x, y) -> Integer.compare(y.getId(), x.getId()));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Booking b : all) out.add(b.toMap());
        return out;
    }

    public synchronized Map<String, Object> generateReport(String code) throws SQLException {
        Booking b = find(code);
        if (b.getStatus().equals("COMPLETED")) return repo.findReport(b.getCode()).toMap();
        if (!b.getStatus().equals("CONFIRMED")) throw new ApiException(409, "A report can only be generated for a paid booking.");
        Report r = ReportGenerator.generate(b, pkgs.get(b.getPackageId()));
        repo.saveReport(r);
        repo.updateStatus(b.getCode(), "COMPLETED");
        b.setStatus("COMPLETED");
        hub.push("REPORT", "Report ready", b.getCode());
        return r.toMap();
    }

    public synchronized Map<String, Object> report(String code, String phone) throws SQLException {
        Booking b = findVerified(code, phone);
        Report r = repo.findReport(b.getCode());
        if (r == null) throw new ApiException(404, "Your report is not ready yet.");
        Map<String, Object> m = r.toMap();
        m.put("patient", b.getPatientName()); m.put("age", b.getAge());
        m.put("packageName", b.getPackageName()); m.put("date", b.getVisitDate());
        return m;
    }

    public Map<String, Object> stats() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("bookingIndex", byCode.stats());
        m.put("slotIndex", slotUse.stats());
        m.put("packageCache", pkgs.stats());
        return m;
    }
}
