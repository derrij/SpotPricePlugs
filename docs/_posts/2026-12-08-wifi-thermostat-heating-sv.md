---
layout: default
lang: sv
title: "Uppvärmning under de billigaste timmarna: en Wi-Fi-temperaturgivare som termostat för uttaget"
description: "En Wi-Fi-givare (Shelly H&T, BleBox tempSensor) slår på ett Tasmota- eller Shelly-uttag när det blir kallt och stänger av när rummet är varmt — tillsammans med Nord Pool-schemat."
permalink: /sv/blog/wifi-thermostat-heating/
date: 2026-12-08
---

Ett element på ett uttag som bara slås på under de billigaste timmarna sparar mycket.
Men det finns en risk: om priset ligger över ditt pristak flera dagar i rad slås uttaget
nästan aldrig på och rummet blir kallt. Att höja taket innebär att betala för mycket
vanliga dagar. Lösningen är en Wi-Fi-temperaturgivare som säkerhetstermostat: den slår på
uttaget när det blir för kallt och stänger av det när rummet har blivit varmt.

## Så fungerar det

- **Spot Price Plugs** skriver ett schema till uttaget: på under de billigaste timmarna,
  av efter dem.
- **Givaren** skickar själv ett kommando till uttaget när temperaturen passerar en
  tröskel:
  - under minimum → ”på”;
  - över önskad nivå → ”av”.
- Kommandot är en **webhook**: en vanlig HTTP-förfrågan (URL) till uttaget i hemnätet.
- Uttaget följer det senaste kommandot det fått — från schemat eller från givaren.
  Varken telefon, moln eller Home Assistant behövs.

## Vilka givare fungerar

Du behöver en Wi-Fi-givare som kan öppna en URL vid villkoret ”temperatur under / över”.
Till exempel:

- **Shelly H&T Gen3** (och Shelly Plus H&T). Enhetens inställningar → *Actions* →
  temperaturhändelse, villkor *less than* eller *greater than*, tröskel och URL.
- **BleBox tempSensor / tempSensor PRO**. I appen wBox → *Åtgärder*: villkor
  ”Temperatur lägre än” eller ”Temperatur högre än”, tröskel, åtgärdstyp ”Anropa URL”.
- **Vilken Tasmota-enhet som helst med givare** (t.ex. DS18B20) — med en regel och
  `WebSend`, se nedan.

Placera givaren i rummet, inte bredvid elementet — annars ”blir den varm” före rummet.

## Webhooks för uttagen

Ersätt `192.168.1.50` med uttagets IP-adress.

**Tasmota** (och OpenBeken):

```
På:  http://192.168.1.50/cm?cmnd=Power%20On
Av:  http://192.168.1.50/cm?cmnd=Power%20Off
```

**Shelly Gen2 / Gen3** (Plus Plug S, Plug S Gen3, Plug M Gen3 …):

```
På:              http://192.168.1.50/rpc/Switch.Set?id=0&on=true
Av:              http://192.168.1.50/rpc/Switch.Set?id=0&on=false
På i 1 timme:    http://192.168.1.50/rpc/Switch.Set?id=0&on=true&toggle_after=3600
```

**Shelly Gen1** (Shelly Plug, Plug S):

```
På:              http://192.168.1.50/relay/0?turn=on
Av:              http://192.168.1.50/relay/0?turn=off
På i 1 timme:    http://192.168.1.50/relay/0?turn=on&timer=3600
```

Testa länken i webbläsaren på en telefon i hemmets Wi-Fi: uttaget ska klicka.

**En Tasmota-givare** styr uttaget med en regel (i konsolen på enheten med givaren):

```
Rule1 ON DS18B20#Temperature<17 DO WebSend [192.168.1.50] Power On ENDON
      ON DS18B20#Temperature>21 DO WebSend [192.168.1.50] Power Off ENDON
Rule1 1
```

(Skriv regeln på en rad.) Om uttaget är en Shelly, lägg sökvägen efter adressen:
`WebSend [192.168.1.50] /relay/0?turn=on`.

## Välja trösklar

- **Av** — den temperatur du vill ha, t.ex. **21 °C** (samma som på elementets egen
  termostat).
- **På** — minimum du inte får gå under, t.ex. **17 °C**.
- En skillnad på 2–4 °C hindrar uttaget från att klicka med några minuters mellanrum.

Resultatet:

- **Under billiga timmar** slår schemat på uttaget och rummet värms till 21 °C. Blir det
  varmare stänger givaren av uttaget tidigare — det är okej, rummet är redan varmt.
- **Under dyra timmar** är uttaget avstängt tills rummet blir kallare än 17 °C. Då slår
  givaren på det och det värmer till 21 °C.

Vill du att nödvärmen ska vara kort? På en Shelly, använd **på under en viss tid**
(`toggle_after` eller `timer`) i stället för ett på/av-par: efter 30–60 minuter stänger
uttaget av sig självt och schemat för billiga timmar lämnas orört.

## Ingen givare?

Spot Price Plugs 1.1 har ett **garanterat minsta antal timmar**. Namnet
`Radiator EE 6h max0.10 min2h` betyder: upp till 6 timmar per dygn till högst
0,10 €/kWh, men aldrig mindre än 2 timmar varje dag. En dag då inget blir så billigt
slås dygnets 2 billigaste timmar på. Samma sak kan ställas in i uttagets kort:
”Redigera” → ”Min h/dygn”.

Minimitimmarna och en givare kompletterar varandra: de första hindrar huset från att
svalna dyra dagar, den andra är ett skyddsnät när det blir riktigt kallt.

## Checklista

1. Ge uttaget en **fast IP-adress** i routern (DHCP-reservation) — annars slutar länken i
   givaren fungera en dag.
2. Uttagets webbgränssnitt får **inte ha något lösenord** (det kräver även appen).
3. Givaren och uttaget är i **samma hemnätverk**.
4. En batteridriven givare drar märkbart mer ström för åtgärder — driv den via USB om du
   kan.
5. Testa båda trösklarna: andas på givaren eller ställ den på en sval plats och
   kontrollera att uttaget reagerar.
