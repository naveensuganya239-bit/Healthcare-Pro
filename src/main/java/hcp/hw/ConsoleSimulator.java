package hcp.hw;

/** Software stand-in for the hardware: shows what the LEDs / buzzer / LCD would do. */
public class ConsoleSimulator implements DeviceHub.Listener {
    @Override public void onCommand(DeviceHub.Command c) {
        String led, buzzer;
        switch (c.cmd()) {
            case "BOOKED"    -> { led = "\u001B[34m● BLUE\u001B[0m";        buzzer = "1 short beep"; }
            case "PAID"      -> { led = "\u001B[32m● GREEN\u001B[0m";       buzzer = "2 short beeps"; }
            case "REPORT"    -> { led = "\u001B[36m● BLUE+GREEN\u001B[0m";  buzzer = "3 short beeps"; }
            case "CANCELLED" -> { led = "\u001B[31m● RED\u001B[0m";         buzzer = "1 long beep"; }
            default          -> { led = "\u001B[31m● RED (blink)\u001B[0m";  buzzer = "3 fast beeps"; }
        }
        System.out.printf("[DESK-UNIT #%d] %-9s LED: %s | BUZZER: %s | LCD: \"%s\" / \"%s\"%n",
                c.id(), c.cmd(), led, buzzer, c.line1(), c.line2());
    }
}
