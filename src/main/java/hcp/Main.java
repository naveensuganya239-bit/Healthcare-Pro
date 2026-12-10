package hcp;

import hcp.db.*;
import hcp.hw.*;
import hcp.service.BookingService;
import hcp.web.Api;
import java.io.*;
import java.util.Properties;

public class Main {
    public static void main(String[] args) throws Exception {
        Properties p = new Properties();
        File f = new File("config.properties");
        if (f.exists()) try (FileInputStream in = new FileInputStream(f)) { p.load(in); }

        Database db = new Database(p);
        try { db.init(); }
        catch (Exception e) {
            System.err.println("\nCould not connect to MySQL: " + e.getMessage());
            System.err.println("Check that MySQL is running and that db.user / db.password in config.properties are correct.\n");
            System.exit(1);
        }
        DeviceHub hub = new DeviceHub();
        hub.addListener(new ConsoleSimulator());               // hardware simulation in the VS Code terminal
        BookingService svc = new BookingService(new Repository(db), hub);
        new Api(svc, hub, Integer.parseInt(p.getProperty("http.port", "8080")), p.getProperty("admin.pin", "1234")).start();
    }
}
