package hcp.service;

import hcp.ds.Hashing;
import hcp.model.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Creates demo lab values (deterministic per booking code) and seals the report with a SHA-256 hash. */
public final class ReportGenerator {
    private record Spec(String unit, double low, double high) {}
    private static final Map<String, Spec> CATALOGUE = new LinkedHashMap<>();
    static {
        add("Hemoglobin", "g/dL", 12, 16);        add("WBC Count", "10^3/uL", 4, 11);
        add("Platelets", "10^3/uL", 150, 400);    add("Fasting Glucose", "mg/dL", 70, 100);
        add("HbA1c", "%", 4, 5.7);                add("Total Cholesterol", "mg/dL", 125, 200);
        add("HDL Cholesterol", "mg/dL", 40, 60);  add("LDL Cholesterol", "mg/dL", 60, 100);
        add("Triglycerides", "mg/dL", 50, 150);   add("Creatinine", "mg/dL", 0.6, 1.2);
        add("Urea", "mg/dL", 15, 40);             add("Uric Acid", "mg/dL", 3.5, 7.2);
        add("SGPT (ALT)", "U/L", 7, 56);          add("SGOT (AST)", "U/L", 10, 40);
        add("TSH", "uIU/mL", 0.4, 4.0);           add("Vitamin D", "ng/mL", 30, 100);
        add("Vitamin B12", "pg/mL", 200, 900);    add("Calcium", "mg/dL", 8.6, 10.2);
        add("Iron", "ug/dL", 60, 170);
    }
    private static void add(String n, String u, double lo, double hi) { CATALOGUE.put(n, new Spec(u, lo, hi)); }
    private ReportGenerator() {}

    public static Report generate(Booking b, HealthPackage pkg) {
        Random rnd = new Random(Hashing.sha256(b.getCode()).hashCode());
        StringBuilder sb = new StringBuilder();
        int abnormal = 0;
        for (String test : pkg.getTests()) {
            Spec s = CATALOGUE.get(test);
            if (s == null) continue;
            double v = s.low() + (s.high() - s.low()) * (-0.12 + rnd.nextDouble() * 1.3);
            v = Math.round(v * 10) / 10.0;
            if (v <= 0) v = Math.round(s.low() * 10) / 10.0;
            String flag = v < s.low() ? "LOW" : v > s.high() ? "HIGH" : "NORMAL";
            if (!flag.equals("NORMAL")) abnormal++;
            sb.append(test).append('|').append(v).append('|').append(s.unit()).append('|')
              .append(s.low()).append(" - ").append(s.high()).append('|').append(flag).append('\n');
        }
        String summary = abnormal == 0 ? "All parameters are within the reference range."
                : abnormal + " parameter(s) fall outside the reference range. Please consult a physician.";
        String results = sb.toString();
        return new Report(b.getCode(), results, summary, Report.computeHash(b.getCode(), results, summary),
                LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
    }
}
