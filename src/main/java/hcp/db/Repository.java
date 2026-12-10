package hcp.db;

import hcp.model.*;
import java.sql.*;
import java.util.*;

/** All SQL lives here (DAO layer). Every query uses PreparedStatement. */
public class Repository {
    private final Database db;
    public Repository(Database db) { this.db = db; }

    public List<HealthPackage> packages() throws SQLException {
        List<HealthPackage> out = new ArrayList<>();
        try (Connection c = db.connect(); Statement s = c.createStatement();
             ResultSet rs = s.executeQuery("SELECT id,name,description,price,tests FROM packages ORDER BY price")) {
            while (rs.next())
                out.add(new HealthPackage(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getDouble(4),
                        Arrays.asList(rs.getString(5).split("\\|"))));
        }
        return out;
    }

    public void insertBooking(Booking b) throws SQLException {
        try (Connection c = db.connect();
             PreparedStatement ps = c.prepareStatement("INSERT INTO bookings(code,patient_name,age,phone,email,package_id,visit_date,slot,status) VALUES(?,?,?,?,?,?,?,?,?)",
                     Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, b.getCode()); ps.setString(2, b.getPatientName()); ps.setInt(3, b.getAge());
            ps.setString(4, b.getPhone()); ps.setString(5, b.getEmail()); ps.setInt(6, b.getPackageId());
            ps.setString(7, b.getVisitDate()); ps.setString(8, b.getSlot()); ps.setString(9, b.getStatus());
            ps.executeUpdate();
            try (ResultSet k = ps.getGeneratedKeys()) { if (k.next()) b.setId(k.getInt(1)); }
        }
    }

    public List<Booking> bookings() throws SQLException {
        List<Booking> out = new ArrayList<>();
        String sql = "SELECT b.id,b.code,b.patient_name,b.age,b.phone,b.email,b.package_id,p.name,b.visit_date,b.slot,b.status,p.price,"
                   + "DATE_FORMAT(b.created_at,'%Y-%m-%d %H:%i') FROM bookings b JOIN packages p ON p.id=b.package_id ORDER BY b.id";
        try (Connection c = db.connect(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            while (rs.next())
                out.add(new Booking(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getInt(4), rs.getString(5), rs.getString(6),
                        rs.getInt(7), rs.getString(8), rs.getString(9), rs.getString(10), rs.getString(11), rs.getDouble(12), rs.getString(13)));
        }
        return out;
    }

    public void updateStatus(String code, String status) throws SQLException {
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement("UPDATE bookings SET status=? WHERE code=?")) {
            ps.setString(1, status); ps.setString(2, code); ps.executeUpdate();
        }
    }

    public void insertPayment(String code, String method, double amount, String txn) throws SQLException {
        try (Connection c = db.connect();
             PreparedStatement ps = c.prepareStatement("INSERT INTO payments(booking_code,method,amount,txn_id) VALUES(?,?,?,?)")) {
            ps.setString(1, code); ps.setString(2, method); ps.setDouble(3, amount); ps.setString(4, txn); ps.executeUpdate();
        }
    }

    public Map<String, Object> findPayment(String code) throws SQLException {
        try (Connection c = db.connect();
             PreparedStatement ps = c.prepareStatement("SELECT method,amount,txn_id,DATE_FORMAT(paid_at,'%Y-%m-%d %H:%i') FROM payments WHERE booking_code=?")) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("method", rs.getString(1)); m.put("amount", rs.getDouble(2));
                m.put("txnId", rs.getString(3)); m.put("paidAt", rs.getString(4));
                return m;
            }
        }
    }

    public void saveReport(Report r) throws SQLException {
        try (Connection c = db.connect();
             PreparedStatement ps = c.prepareStatement("INSERT INTO reports(booking_code,results,summary,sha256) VALUES(?,?,?,?)")) {
            ps.setString(1, r.getBookingCode()); ps.setString(2, r.getResults()); ps.setString(3, r.getSummary()); ps.setString(4, r.getHash());
            ps.executeUpdate();
        }
    }

    public Report findReport(String code) throws SQLException {
        try (Connection c = db.connect();
             PreparedStatement ps = c.prepareStatement("SELECT results,summary,sha256,DATE_FORMAT(generated_at,'%Y-%m-%d %H:%i') FROM reports WHERE booking_code=?")) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new Report(code, rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4)) : null;
            }
        }
    }
}
