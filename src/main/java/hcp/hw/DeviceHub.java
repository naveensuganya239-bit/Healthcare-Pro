package hcp.hw;

import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Hardware command queue. The server pushes events here (BOOKED, PAID, REPORT, CANCELLED, ERROR).
 * Three kinds of "devices" consume the same queue:
 *   1. ConsoleSimulator  - prints the LED/buzzer/LCD state in the VS Code terminal
 *   2. The browser's virtual desk unit - polls /api/device/poll
 *   3. A real ESP32 - polls /api/device/text
 */
public class DeviceHub {
    public record Command(int id, String cmd, String line1, String line2) {}
    public interface Listener { void onCommand(Command c); }

    private final List<Command> log = new ArrayList<>();
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private int next = 1;

    public void addListener(Listener l) { listeners.add(l); }

    public synchronized Command push(String cmd, String line1, String line2) {
        Command c = new Command(next++, cmd, fit(line1), fit(line2));
        log.add(c);
        if (log.size() > 100) log.remove(0);
        for (Listener l : listeners) l.onCommand(c);
        return c;
    }

    public synchronized int lastId() { return next - 1; }

    public synchronized List<Command> since(int after) {
        List<Command> out = new ArrayList<>();
        if (after < 0) return out;                       // first sync: just learn the latest id
        for (Command c : log) if (c.id() > after) out.add(c);
        return out;
    }

    /** 16x2 LCD friendly text: max 16 chars, no separators that would break the text feed. */
    private static String fit(String s) {
        if (s == null) return "";
        s = s.replace('|', '/').replace('\n', ' ').replace('\r', ' ');
        return s.length() > 16 ? s.substring(0, 16) : s;
    }
}
