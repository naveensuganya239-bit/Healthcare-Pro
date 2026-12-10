package hcp.model;

import java.util.*;

public class HealthPackage {
    private final int id;
    private final String name, description;
    private final double price;
    private final List<String> tests;

    public HealthPackage(int id, String name, String description, double price, List<String> tests) {
        this.id = id; this.name = name; this.description = description; this.price = price; this.tests = tests;
    }
    public int getId() { return id; }
    public String getName() { return name; }
    public double getPrice() { return price; }
    public List<String> getTests() { return tests; }

    public Map<String, Object> toMap() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id); m.put("name", name); m.put("description", description);
        m.put("price", price); m.put("tests", tests);
        return m;
    }
}
