package hcp.model;

import hcp.ds.Hashing;
import java.util.*;

/** Lab report. Each row of 'results' is: test|value|unit|range|flag. */
public class Report {
    private final String bookingCode, results, summary, hash, generatedAt;

    public Report(String bookingCode, String results, String summary, String hash, String generatedAt) {
        this.bookingCode = bookingCode; this.results = results; this.summary = summary;
        this.hash = hash; this.generatedAt = generatedAt;
    }
    public static String computeHash(String code, String results, String summary) {
        return Hashing.sha256(code + "\n" + results + "\n" + summary);
    }
    public String getBookingCode() { return bookingCode; }
    public String getResults() { return results; }
    public String getSummary() { return summary; }
    public String getHash() { return hash; }
    /** Tamper check: recompute the hash and compare with the stored one. */
    public boolean verify() { return computeHash(bookingCode, results, summary).equals(hash); }

    public Map<String, Object> toMap() {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String line : results.split("\n")) {
            String[] f = line.split("\\|");
            if (f.length < 5) continue;
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("test", f[0]); r.put("value", f[1]); r.put("unit", f[2]); r.put("range", f[3]); r.put("flag", f[4]);
            rows.add(r);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("code", bookingCode); m.put("rows", rows); m.put("summary", summary);
        m.put("hash", hash); m.put("verified", verify()); m.put("generatedAt", generatedAt);
        return m;
    }
}
