# Vitalis Health – Health Checkup Package Booking System
Java (OOP) + JDBC + MySQL + Hashing, with a web front end and an ESP32 "desk unit" (LEDs + buzzer).

Modules: **Packages · Booking · Payment · Report**  |  DS concept: **Hashing**

## 1. What you need
- JDK 17 or newer, Maven 3.8+ (check: `java -version`, `mvn -version`)
- MySQL 8 running locally
- VS Code with "Extension Pack for Java"

## 2. Run it (simulated hardware, no components needed)
1. Open the `healthcheck-pro` folder in VS Code.
2. Open `config.properties` and set `db.password` to **your MySQL root password**.
3. Open the VS Code terminal and run:
   ```
   mvn compile exec:java
   ```
   The first run downloads the MySQL driver. The database `healthcheck`, all tables and 6 sample packages are created automatically.
4. Open **http://localhost:8080**.
5. Use the site. The **Desk unit (simulator)** box at the bottom-right shows the LEDs, buzzer and LCD reacting, and the VS Code terminal prints lines like
   `[DESK-UNIT #2] PAID  LED: GREEN | BUZZER: 2 short beeps | LCD: "Paid Rs2499" / "HC-AB12CD"`.

Demo data: card `4111 1111 1111 1111` (any expiry), UPI `name@okbank`, staff PIN `1234`.

## 3. Demo flow (for your viva)
1. **Packages** – pick one → **Book a checkup** → fill details, choose a date and slot → Continue to payment (blue LED, 1 beep).
2. Pay by card/UPI/desk (green LED, 2 beeps). You get a booking code like `HC-7KQ2XM`.
3. **Lab desk** (PIN 1234) → Generate report (cyan LED, 3 beeps).
4. **My booking** → code + mobile → View report. The report shows "Integrity verified" (SHA-256 recomputed).
5. Cancel a booking → red LED, long beep, slot is released.

## 4. Real hardware (ESP32, about ₹600 in total)
| Part | Qty |
|---|---|
| ESP32 DevKit (any ESP32 dev board) | 1 |
| 5 mm LEDs: red, green, blue | 3 |
| 220 Ω resistors | 3 |
| Active buzzer (5 V module or 3.3 V "active" type) | 1 |
| Breadboard + jumper wires, micro-USB cable | 1 set |

**Wiring** (LED long leg = +):
```
GPIO25 -> 220Ω -> RED   LED -> GND
GPIO26 -> 220Ω -> GREEN LED -> GND
GPIO27 -> 220Ω -> BLUE  LED -> GND
GPIO14 -> Buzzer (+)        Buzzer (-) -> GND
```
**Steps**
1. Install Arduino IDE → File ▸ Preferences ▸ Additional boards URL: `https://espressif.github.io/arduino-esp32/package_esp32_index.json` → Boards Manager → install **esp32 by Espressif**.
2. Open `hardware/esp32_desk_unit.ino`. Set `WIFI_SSID`, `WIFI_PASS` and `SERVER`.
   - `SERVER` = your PC's IPv4 address + `:8080`, e.g. `http://192.168.1.12:8080` (Windows: `ipconfig` → IPv4 Address).
   - PC and ESP32 must be on the **same Wi-Fi** (a phone hotspot works too).
3. Select Tools ▸ Board ▸ *ESP32 Dev Module* and your COM port, then Upload (hold the BOOT button if it says "Connecting…").
4. Windows only, first time: allow Java through the firewall for **Private networks** (or run `netsh advfirewall firewall add rule name="Vitalis" dir=in action=allow protocol=TCP localport=8080` as admin).
5. Keep `mvn compile exec:java` running. Open Serial Monitor (115200). When the board shows `Connected`, make a booking: the real LEDs and buzzer react **at the same time** as the simulator, because both read the same event feed.

Quick test without the website: open `http://<PC-IP>:8080/api/device/text?after=-1` from your phone. If you see `last=0` the network path works.

## 5. Project structure and where each concept lives
```
src/main/java/hcp/
  Main.java, ApiException.java
  ds/       HashTable.java (own hash table: chaining + resize), Hashing.java (SHA-256)
  model/    HealthPackage, Booking, Report, Payment (abstract) -> CardPayment, UpiPayment, CashPayment
  db/       Database.java (JDBC connection + schema), Repository.java (all SQL, PreparedStatement)
  service/  BookingService.java (rules), ReportGenerator.java
  hw/       DeviceHub.java (event queue), ConsoleSimulator.java (listener)
  web/      Api.java (HTTP server + routes), Json.java
src/main/resources/static/index.html   (complete front end)
hardware/esp32_desk_unit.ino
```
| Concept | Where |
|---|---|
| Encapsulation | private fields + getters in `model/*` |
| Inheritance + polymorphism + abstraction | `Payment` and its three subclasses; `payment.validate()` behaves differently per type |
| Interface / observer | `DeviceHub.Listener` implemented by `ConsoleSimulator` |
| Exception handling | `ApiException`, validation messages shown in the UI |
| JDBC | `Database`, `Repository` (4 tables, foreign keys, prepared statements) |
| **Hashing** | custom `HashTable<K,V>` indexes bookings by code (O(1) lookup), counts slot usage by `date|slot` (stops overbooking), caches packages. SHA-256 seals every report and creates payment references. The "Lab desk" page shows live hash statistics (buckets, load factor, collisions). |

## 6. Troubleshooting
- *Could not connect to MySQL*: MySQL is not running, or `db.password` is wrong.
- *Port 8080 busy*: change `http.port` in `config.properties`.
- ESP32 prints `HTTP code -1`: wrong `SERVER` IP, different Wi-Fi, or firewall.
- Buzzer silent: use an **active** buzzer (it beeps when given power; a passive one needs a tone).
