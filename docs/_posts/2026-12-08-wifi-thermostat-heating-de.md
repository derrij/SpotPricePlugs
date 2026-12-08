---
layout: default
lang: de
title: "Heizen in den günstigsten Stunden: ein WLAN-Temperatursensor als Thermostat für die Steckdose"
description: "Ein WLAN-Sensor (Shelly H&T, BleBox tempSensor) schaltet eine Tasmota- oder Shelly-Steckdose ein, wenn es kalt wird, und aus, wenn der Raum warm ist — zusammen mit dem Nord-Pool-Zeitplan."
permalink: /de/blog/wifi-thermostat-heating/
date: 2026-12-08
---

Ein Heizgerät an einer Steckdose, die nur in den günstigsten Stunden einschaltet, spart
viel. Es gibt aber ein Risiko: Liegt der Preis mehrere Tage hintereinander über Ihrer
Preisgrenze, schaltet die Steckdose kaum ein und der Raum kühlt aus. Die Grenze
anzuheben heißt, an normalen Tagen zu viel zu zahlen. Die Lösung ist ein
WLAN-Temperatursensor als Sicherheitsthermostat: Er schaltet die Steckdose ein, wenn es
zu kalt wird, und aus, wenn der Raum warm geworden ist.

## So funktioniert es

- **Spot Price Plugs** schreibt einen Zeitplan in die Steckdose: an in den günstigsten
  Stunden, danach aus.
- **Der Sensor** schickt der Steckdose selbst einen Befehl, wenn die Temperatur eine
  Schwelle überschreitet:
  - unter dem Minimum → „ein“;
  - über dem Zielwert → „aus“.
- Der Befehl ist ein **Webhook**: eine einfache HTTP-Anfrage (URL) an die Steckdose im
  Heimnetz.
- Die Steckdose folgt dem letzten Befehl, den sie bekommen hat — vom Zeitplan oder vom
  Sensor. Weder Handy noch Cloud noch Home Assistant sind nötig.

## Welche Sensoren passen

Sie brauchen einen WLAN-Sensor, der bei der Bedingung „Temperatur unter / über“ eine URL
aufrufen kann. Zum Beispiel:

- **Shelly H&T Gen3** (auch Shelly Plus H&T). Geräteeinstellungen → *Actions* →
  Temperatur-Ereignis, Bedingung *less than* oder *greater than*, Schwelle und URL.
- **BleBox tempSensor / tempSensor PRO**. In der App wBox → *Aktionen*: Bedingung
  „Temperatur niedriger als“ oder „Temperatur höher als“, Schwelle, Aktionstyp
  „URL aufrufen“.
- **Jedes Tasmota-Gerät mit Sensor** (z. B. DS18B20) — per Regel mit `WebSend`, Beispiel
  unten.

Stellen Sie den Sensor in den Raum, nicht neben das Heizgerät — sonst „wird er warm“,
bevor der Raum es ist.

## Webhooks für die Steckdosen

Ersetzen Sie `192.168.1.50` durch die IP-Adresse Ihrer Steckdose.

**Tasmota** (und OpenBeken):

```
Ein:  http://192.168.1.50/cm?cmnd=Power%20On
Aus:  http://192.168.1.50/cm?cmnd=Power%20Off
```

**Shelly Gen2 / Gen3** (Plus Plug S, Plug S Gen3, Plug M Gen3 …):

```
Ein:               http://192.168.1.50/rpc/Switch.Set?id=0&on=true
Aus:               http://192.168.1.50/rpc/Switch.Set?id=0&on=false
Ein für 1 Stunde:  http://192.168.1.50/rpc/Switch.Set?id=0&on=true&toggle_after=3600
```

**Shelly Gen1** (Shelly Plug, Plug S):

```
Ein:               http://192.168.1.50/relay/0?turn=on
Aus:               http://192.168.1.50/relay/0?turn=off
Ein für 1 Stunde:  http://192.168.1.50/relay/0?turn=on&timer=3600
```

Testen Sie den Link im Browser eines Handys im Heim-WLAN: Die Steckdose sollte klicken.

**Ein Tasmota-Sensor** steuert die Steckdose mit einer Regel (in der Konsole des Geräts
mit dem Sensor):

```
Rule1 ON DS18B20#Temperature<17 DO WebSend [192.168.1.50] Power On ENDON
      ON DS18B20#Temperature>21 DO WebSend [192.168.1.50] Power Off ENDON
Rule1 1
```

(Geben Sie die Regel in einer Zeile ein.) Ist die Steckdose eine Shelly, hängen Sie den
Pfad an die Adresse an: `WebSend [192.168.1.50] /relay/0?turn=on`.

## Die Schwellen wählen

- **Aus** — die gewünschte Temperatur, z. B. **21 °C** (wie am eigenen Thermostat des
  Heizgeräts).
- **Ein** — das Minimum, das nicht unterschritten werden darf, z. B. **17 °C**.
- Ein Abstand von 2–4 °C verhindert, dass die Steckdose alle paar Minuten klickt.

Das Ergebnis:

- **In günstigen Stunden** schaltet der Zeitplan die Steckdose ein und der Raum wird auf
  21 °C geheizt. Wird es wärmer, schaltet der Sensor die Steckdose früher aus — das ist
  in Ordnung, der Raum ist schon warm.
- **In teuren Stunden** bleibt die Steckdose aus, bis der Raum unter 17 °C fällt. Dann
  schaltet der Sensor sie ein und sie heizt bis 21 °C.

Soll die Notheizung nur kurz laufen? Nutzen Sie bei einer Shelly statt eines
Ein/Aus-Paars **Ein für eine bestimmte Zeit** (`toggle_after` oder `timer`): Nach
30–60 Minuten schaltet die Steckdose selbst ab und der Zeitplan für die günstigen
Stunden bleibt unberührt.

## Kein Sensor?

Spot Price Plugs 1.1 bietet eine **garantierte Mindestzahl an Stunden**. Der Name
`Radiator EE 6h max0.10 min2h` bedeutet: bis zu 6 Stunden am Tag zu höchstens
0,10 €/kWh, aber nie weniger als 2 Stunden täglich. An einem Tag, an dem nichts so
günstig wird, werden die 2 günstigsten Stunden dieses Tages eingeschaltet. Dasselbe
lässt sich in der Karte der Steckdose einstellen: „Bearbeiten“ → „Min. h/Tag“.

Die Mindeststunden und ein Sensor ergänzen sich: Erstere verhindern, dass das Haus an
teuren Tagen auskühlt, Letzterer ist ein Sicherheitsnetz, wenn es richtig kalt wird.

## Checkliste

1. Geben Sie der Steckdose im Router eine **feste IP-Adresse** (DHCP-Reservierung) —
   sonst funktioniert der Link im Sensor eines Tages nicht mehr.
2. Die Weboberfläche der Steckdose darf **kein Passwort** haben (das verlangt auch die
   App).
3. Sensor und Steckdose sind im **selben Heimnetz**.
4. Ein batteriebetriebener Sensor verbraucht für Aktionen spürbar mehr Strom — betreiben
   Sie ihn wenn möglich per USB.
5. Testen Sie beide Schwellen: Hauchen Sie den Sensor an oder stellen Sie ihn an einen
   kühlen Ort und prüfen Sie, ob die Steckdose reagiert.
