---
layout: default
lang: en
title: "Heating on the cheapest hours: a Wi-Fi temperature sensor as a thermostat for your plug"
description: "A Wi-Fi sensor (Shelly H&T, BleBox tempSensor) switches a Tasmota or Shelly plug on when it gets cold and off once the room is warm — alongside the Nord Pool price schedule."
permalink: /en/blog/wifi-thermostat-heating/
date: 2026-12-08
---

A heater on a plug that only switches on during the cheapest hours saves a lot. But
there is a catch: if the price stays above your cap for several days in a row, the plug
hardly ever switches on and the room gets cold. Raising the cap means overpaying on
ordinary days. The answer is a Wi-Fi temperature sensor acting as a safety thermostat:
it switches the plug on when it gets too cold and off once the room is warm again.

## How it works

- **Spot Price Plugs** writes a schedule into the plug: on during the cheapest hours,
  off after them.
- **The sensor** sends the plug a command by itself when the temperature crosses a
  threshold:
  - below the minimum → "on";
  - above the target → "off".
- The command is a **webhook**: a plain HTTP request (a URL) to the plug over your home
  network.
- The plug follows the last command it got — from the schedule or from the sensor. No
  phone, cloud or Home Assistant is involved.

## Which sensors work

You need a Wi-Fi sensor that can open a URL on a "temperature below / above" condition.
For example:

- **Shelly H&T Gen3** (and Shelly Plus H&T). Device settings → *Actions* → temperature
  event, condition *less than* or *greater than*, threshold and URL.
- **BleBox tempSensor / tempSensor PRO**. In the wBox app → *Actions*: condition
  "Temperature lower than" or "Temperature higher than", threshold, action type
  "Call URL".
- **Any Tasmota device with a sensor** (e.g. DS18B20) — with a rule and `WebSend`, see
  below.

Place the sensor in the room, not next to the heater, or it will "warm up" before the
room does.

## Webhooks for the plugs

Replace `192.168.1.50` with your plug's IP address.

**Tasmota** (and OpenBeken):

```
On:   http://192.168.1.50/cm?cmnd=Power%20On
Off:  http://192.168.1.50/cm?cmnd=Power%20Off
```

**Shelly Gen2 / Gen3** (Plus Plug S, Plug S Gen3, Plug M Gen3 …):

```
On:            http://192.168.1.50/rpc/Switch.Set?id=0&on=true
Off:           http://192.168.1.50/rpc/Switch.Set?id=0&on=false
On for 1 hour: http://192.168.1.50/rpc/Switch.Set?id=0&on=true&toggle_after=3600
```

**Shelly Gen1** (Shelly Plug, Plug S):

```
On:            http://192.168.1.50/relay/0?turn=on
Off:           http://192.168.1.50/relay/0?turn=off
On for 1 hour: http://192.168.1.50/relay/0?turn=on&timer=3600
```

Try the link in the browser of a phone on your home Wi-Fi: the plug should click.

**A Tasmota sensor** controls the plug with a rule (in the console of the device with
the sensor):

```
Rule1 ON DS18B20#Temperature<17 DO WebSend [192.168.1.50] Power On ENDON
      ON DS18B20#Temperature>21 DO WebSend [192.168.1.50] Power Off ENDON
Rule1 1
```

(Enter the rule as one line.) If the plug is a Shelly, put the path after the address:
`WebSend [192.168.1.50] /relay/0?turn=on`.

## Choosing the thresholds

- **Off** — the temperature you want, e.g. **21 °C** (the same as on the heater's own
  thermostat).
- **On** — the minimum you must not drop below, e.g. **17 °C**.
- A gap of 2–4 °C keeps the plug from clicking every few minutes.

What you get:

- **During cheap hours** the schedule switches the plug on and the room heats up to
  21 °C. If it gets warmer, the sensor switches the plug off early — fine, the room is
  already warm.
- **During expensive hours** the plug stays off until the room drops below 17 °C. Then
  the sensor switches it on and it heats up to 21 °C.

Want the emergency heating to be short? On a Shelly, use **on for a while**
(`toggle_after` or `timer`) instead of an on/off pair: after 30–60 minutes the plug
switches off by itself and the cheap-hour schedule is left untouched.

## No sensor?

Spot Price Plugs 1.1 has a **guaranteed minimum of hours**. The name
`Radiator EE 6h max0.10 min2h` means: up to 6 hours a day at no more than
0.10 €/kWh, but never less than 2 hours a day. On a day when nothing gets that cheap,
the 2 cheapest hours of that day are switched on. The same can be set in the plug card:
"Edit" → "Min h/day".

The minimum and a sensor complement each other: the first keeps the house from
cooling down on expensive days, the second is a safety net when it gets really cold.

## Checklist

1. Give the plug a **fixed IP address** in your router (DHCP reservation) — otherwise
   the link in the sensor will stop working one day.
2. The plug must have **no web-UI password** (the app needs that too).
3. The sensor and the plug are on the **same home network**.
4. A battery sensor uses noticeably more power for actions — run it on USB if you can.
5. Test both thresholds: breathe on the sensor or take it somewhere cool and check that
   the plug reacts.
