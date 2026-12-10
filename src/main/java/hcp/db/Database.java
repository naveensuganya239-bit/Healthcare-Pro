package hcp.db;

import java.sql.*;
import java.util.Properties;

/** JDBC connection factory. Creates the database, tables and sample packages on first run. */
public class Database {
    private final String serverUrl, dbUrl, user, pass, dbName;

    public Database(Properties p) {
        String scheme = p.getProperty("db.scheme", "mysql");
        String hostPort = p.getProperty("db.host", "localhost") + ":" + p.getProperty("db.port", "3306");
        String opts = "?useSSL=false&allowPublicKeyRetrieval=true";
        dbName = p.getProperty("db.name", "healthcheck");
        serverUrl = "jdbc:" + scheme + "://" + hostPort + "/" + opts;
        dbUrl = "jdbc:" + scheme + "://" + hostPort + "/" + dbName + opts;
        user = p.getProperty("db.user", "root");
        pass = p.getProperty("db.password", "");
    }

    public Connection connect() throws SQLException { return DriverManager.getConnection(dbUrl, user, pass); }

    public void init() throws SQLException {
        try (Connection c = DriverManager.getConnection(serverUrl, user, pass); Statement s = c.createStatement()) {
            s.executeUpdate("CREATE DATABASE IF NOT EXISTS `" + dbName + "` CHARACTER SET utf8mb4");
        }
        try (Connection c = connect(); Statement s = c.createStatement()) {
            s.executeUpdate("CREATE TABLE IF NOT EXISTS packages(id INT AUTO_INCREMENT PRIMARY KEY, name VARCHAR(80) NOT NULL, "
                + "description VARCHAR(255), price DECIMAL(10,2) NOT NULL, tests TEXT NOT NULL)");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS bookings(id INT AUTO_INCREMENT PRIMARY KEY, code VARCHAR(12) NOT NULL UNIQUE, "
                + "patient_name VARCHAR(80) NOT NULL, age INT NOT NULL, phone VARCHAR(15) NOT NULL, email VARCHAR(120) NOT NULL, "
                + "package_id INT NOT NULL, visit_date DATE NOT NULL, slot VARCHAR(5) NOT NULL, status VARCHAR(12) NOT NULL DEFAULT 'PENDING', "
                + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(package_id) REFERENCES packages(id))");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS payments(id INT AUTO_INCREMENT PRIMARY KEY, booking_code VARCHAR(12) NOT NULL, "
                + "method VARCHAR(10) NOT NULL, amount DECIMAL(10,2) NOT NULL, txn_id VARCHAR(20) NOT NULL UNIQUE, "
                + "paid_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(booking_code) REFERENCES bookings(code))");
            s.executeUpdate("CREATE TABLE IF NOT EXISTS reports(id INT AUTO_INCREMENT PRIMARY KEY, booking_code VARCHAR(12) NOT NULL UNIQUE, "
                + "results TEXT NOT NULL, summary VARCHAR(255) NOT NULL, sha256 CHAR(64) NOT NULL, "
                + "generated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, FOREIGN KEY(booking_code) REFERENCES bookings(code))");
            try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM packages")) {
                rs.next();
                if (rs.getInt(1) == 0) seed(c);
            }
        }
    }

    private void seed(Connection c) throws SQLException {
        String[][] data = {
            {"Essential Wellness", "A quick baseline for people who just want to know where they stand.", "999", "Hemoglobin|WBC Count|Platelets|Fasting Glucose|Creatinine"},
            {"Diabetes Care", "Track blood sugar control and the organs it affects.", "1799", "Fasting Glucose|HbA1c|Creatinine|Urea|Total Cholesterol|Triglycerides"},
            {"Thyroid & Vitamins", "Energy, mood and bone health in one visit.", "1999", "TSH|Vitamin D|Vitamin B12|Hemoglobin|Calcium|Iron"},
            {"Liver & Kidney", "Checks how well your filters are working.", "2199", "SGPT (ALT)|SGOT (AST)|Creatinine|Urea|Uric Acid|Calcium"},
            {"Heart Health", "Cholesterol profile and the markers around it.", "2499", "Total Cholesterol|HDL Cholesterol|LDL Cholesterol|Triglycerides|Fasting Glucose|SGOT (AST)|Hemoglobin"},
            {"Complete Body Checkup", "Our widest panel: blood, heart, liver, kidney, thyroid and vitamins.", "4999",
                "Hemoglobin|WBC Count|Platelets|Fasting Glucose|HbA1c|Total Cholesterol|HDL Cholesterol|LDL Cholesterol|Triglycerides|Creatinine|Urea|Uric Acid|SGPT (ALT)|SGOT (AST)|TSH|Vitamin D|Vitamin B12|Calcium|Iron"}
        };
        try (PreparedStatement ps = c.prepareStatement("INSERT INTO packages(name,description,price,tests) VALUES(?,?,?,?)")) {
            for (String[] d : data) {
                ps.setString(1, d[0]); ps.setString(2, d[1]); ps.setDouble(3, Double.parseDouble(d[2])); ps.setString(4, d[3]);
                ps.executeUpdate();
            }
        }
    }
}
