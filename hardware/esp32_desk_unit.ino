/*
  Vitalis Desk Unit  -  ESP32 firmware
  Polls the Java server and reacts to booking events.

  WIRING (each LED needs a 220 ohm resistor in series):
    GPIO 25 -> resistor -> RED   LED (+)   LED (-) -> GND
    GPIO 26 -> resistor -> GREEN LED (+)   LED (-) -> GND
    GPIO 27 -> resistor -> BLUE  LED (+)   LED (-) -> GND
    GPIO 14 -> ACTIVE buzzer (+)           buzzer (-) -> GND
  Long leg of an LED is (+).

  BEFORE UPLOADING: set WIFI_SSID, WIFI_PASS and SERVER (your PC's IPv4 address, e.g. http://192.168.1.12:8080).
*/
#include <WiFi.h>
#include <HTTPClient.h>

const char* WIFI_SSID = "YOUR_WIFI_NAME";
const char* WIFI_PASS = "YOUR_WIFI_PASSWORD";
const char* SERVER    = "http://192.168.1.12:8080";

const int PIN_RED = 25, PIN_GREEN = 26, PIN_BLUE = 27, PIN_BUZZ = 14;
long lastId = -1;   // -1 = not synced yet (old events are skipped after a reboot)

void leds(bool r, bool g, bool b) {
  digitalWrite(PIN_RED, r); digitalWrite(PIN_GREEN, g); digitalWrite(PIN_BLUE, b);
}
void beep(int times, int ms) {
  for (int i = 0; i < times; i++) {
    digitalWrite(PIN_BUZZ, HIGH); delay(ms);
    digitalWrite(PIN_BUZZ, LOW);  delay(150);
  }
}
void react(const String& cmd) {
  if (cmd == "BOOKED")         { leds(0, 0, 1); beep(1, 120); delay(1500); }
  else if (cmd == "PAID")      { leds(0, 1, 0); beep(2, 120); delay(2500); }
  else if (cmd == "REPORT")    { leds(0, 1, 1); beep(3, 120); delay(3000); }
  else if (cmd == "CANCELLED") { leds(1, 0, 0); beep(1, 700); delay(2000); }
  else                         { for (int i = 0; i < 3; i++) { leds(1, 0, 0); beep(1, 90); leds(0, 0, 0); delay(150); } }
  leds(0, 0, 0);
}

void connectWifi() {
  WiFi.mode(WIFI_STA);
  WiFi.begin(WIFI_SSID, WIFI_PASS);
  Serial.print("Connecting to WiFi");
  while (WiFi.status() != WL_CONNECTED) { delay(400); Serial.print("."); leds(0, 0, 1); delay(100); leds(0, 0, 0); }
  Serial.println("\nConnected. IP: " + WiFi.localIP().toString());
  leds(0, 1, 0); delay(600); leds(0, 0, 0);          // green flash = online
}

void setup() {
  Serial.begin(115200);
  pinMode(PIN_RED, OUTPUT); pinMode(PIN_GREEN, OUTPUT); pinMode(PIN_BLUE, OUTPUT); pinMode(PIN_BUZZ, OUTPUT);
  leds(0, 0, 0); digitalWrite(PIN_BUZZ, LOW);
  connectWifi();
}

void loop() {
  if (WiFi.status() != WL_CONNECTED) { connectWifi(); return; }
  HTTPClient http;
  http.begin(String(SERVER) + "/api/device/text?after=" + String(lastId));
  http.setTimeout(4000);
  int code = http.GET();
  if (code == 200) {
    String body = http.getString();
    long newLast = lastId;
    bool synced = (lastId >= 0);
    int start = 0;
    while (start < (int)body.length()) {
      int nl = body.indexOf('\n', start);
      if (nl < 0) nl = body.length();
      String line = body.substring(start, nl);
      line.trim();
      start = nl + 1;
      if (line.startsWith("last=")) { newLast = line.substring(5).toInt(); continue; }
      int a = line.indexOf('|'), b = line.indexOf('|', a + 1);
      if (a < 0 || b < 0) continue;
      String cmd = line.substring(a + 1, b);
      Serial.println("Event: " + line);
      if (synced) react(cmd);
    }
    lastId = newLast;
  } else {
    Serial.println("Server not reachable, HTTP code " + String(code));
  }
  http.end();
  delay(1000);
}
