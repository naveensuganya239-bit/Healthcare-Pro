package hcp.model;

import java.util.*;

public class Booking {
    private int id;
    private final String code, patientName, phone, email, packageName, visitDate, slot, createdAt;
    private final int age, packageId;
    private final double amount;
    private String status;

    public Booking(int id, String code, String patientName, int age, String phone, String email, int packageId,
                   String packageName, String visitDate, String slot, String status, double amount, String createdAt) {
        this.id = id; this.code = code; this.patientName = patientName; this.age = age; this.phone = phone;
        this.email = email; this.packageId = packageId; this.packageName = packageName; this.visitDate = visitDate;
        this.slot = slot; this.status = status; this.amount = amount; this.createdAt = createdAt;
    }
    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getCode() { return code; }
    public String getPatientName() { return patientName; }
    public int getAge() { return age; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public int getPackageId() { return packageId; }
    public String getPackageName() { return packageName; }
    public String getVisitDate() { return visitDate; }
    public String getSlot() { return slot; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public double getAmount() { return amount; }
    public String slotKey() { return visitDate + "|" + slot; }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", code); m.put("name", patientName); m.put("age", age); m.put("phone", phone);
        m.put("email", email); m.put("packageId", packageId); m.put("packageName", packageName);
        m.put("date", visitDate); m.put("slot", slot); m.put("status", status);
        m.put("amount", amount); m.put("createdAt", createdAt);
        return m;
    }
}
