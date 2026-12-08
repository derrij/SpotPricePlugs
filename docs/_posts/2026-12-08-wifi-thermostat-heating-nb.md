---
layout: default
lang: nb
title: "Oppvarming i de billigste timene: en Wi-Fi-temperaturføler som termostat for kontakten"
description: "En Wi-Fi-føler (Shelly H&T, BleBox tempSensor) slår på en Tasmota- eller Shelly-kontakt når det blir kaldt, og av når rommet er varmt — sammen med Nord Pool-planen."
permalink: /nb/blog/wifi-thermostat-heating/
date: 2026-12-08
---

En ovn på en kontakt som bare slås på i de billigste timene, sparer mye. Men det er en
risiko: hvis prisen ligger over pristaket ditt flere dager på rad, slås kontakten nesten
aldri på, og rommet blir kaldt. Å heve taket betyr å betale for mye på vanlige dager.
Løsningen er en Wi-Fi-temperaturføler som sikkerhetstermostat: den slår på kontakten når
det blir for kaldt, og av når rommet har blitt varmt.

## Slik fungerer det

- **Spot Price Plugs** skriver en plan inn i kontakten: på i de billigste timene, av
  etter dem.
- **Føleren** sender selv kontakten en kommando når temperaturen krysser en terskel:
  - under minimum → «på»;
  - over ønsket nivå → «av».
- Kommandoen er en **webhook**: en vanlig HTTP-forespørsel (URL) til kontakten i
  hjemmenettet.
- Kontakten følger den siste kommandoen den fikk — fra planen eller fra føleren. Verken
  telefon, sky eller Home Assistant trengs.

## Hvilke følere fungerer

Du trenger en Wi-Fi-føler som kan åpne en URL ved betingelsen «temperatur under / over».
For eksempel:

- **Shelly H&T Gen3** (og Shelly Plus H&T). Enhetens innstillinger → *Actions* →
  temperaturhendelse, betingelse *less than* eller *greater than*, terskel og URL.
- **BleBox tempSensor / tempSensor PRO**. I appen wBox → *Handlinger*: betingelse
  «Temperatur lavere enn» eller «Temperatur høyere enn», terskel, handlingstype
  «Kall URL».
- **Hvilken som helst Tasmota-enhet med føler** (f.eks. DS18B20) — med en regel og
  `WebSend`, se nedenfor.

Plasser føleren i rommet, ikke ved siden av ovnen — ellers «blir den varm» før rommet.

## Webhooks for kontaktene

Erstatt `192.168.1.50` med kontaktens IP-adresse.

**Tasmota** (og OpenBeken):

```
På:  http://192.168.1.50/cm?cmnd=Power%20On
Av:  http://192.168.1.50/cm?cmnd=Power%20Off
```

**Shelly Gen2 / Gen3** (Plus Plug S, Plug S Gen3, Plug M Gen3 …):

```
På:             http://192.168.1.50/rpc/Switch.Set?id=0&on=true
Av:             http://192.168.1.50/rpc/Switch.Set?id=0&on=false
På i 1 time:    http://192.168.1.50/rpc/Switch.Set?id=0&on=true&toggle_after=3600
```

**Shelly Gen1** (Shelly Plug, Plug S):

```
På:             http://192.168.1.50/relay/0?turn=on
Av:             http://192.168.1.50/relay/0?turn=off
På i 1 time:    http://192.168.1.50/relay/0?turn=on&timer=3600
```

Prøv lenken i nettleseren på en telefon på hjemmets Wi-Fi: kontakten skal klikke.

**En Tasmota-føler** styrer kontakten med en regel (i konsollen på enheten med føleren):

```
Rule1 ON DS18B20#Temperature<17 DO WebSend [192.168.1.50] Power On ENDON
      ON DS18B20#Temperature>21 DO WebSend [192.168.1.50] Power Off ENDON
Rule1 1
```

(Skriv regelen på én linje.) Hvis kontakten er en Shelly, legg stien etter adressen:
`WebSend [192.168.1.50] /relay/0?turn=on`.

## Velge terskler

- **Av** — temperaturen du ønsker, f.eks. **21 °C** (det samme som på ovnens egen
  termostat).
- **På** — minimum du ikke må gå under, f.eks. **17 °C**.
- En forskjell på 2–4 °C hindrer kontakten i å klikke med noen minutters mellomrom.

Resultatet:

- **I billige timer** slår planen på kontakten, og rommet varmes opp til 21 °C. Blir det
  varmere, slår føleren av kontakten tidligere — det er greit, rommet er allerede varmt.
- **I dyre timer** er kontakten av til rommet blir kaldere enn 17 °C. Da slår føleren den
  på, og den varmer opp til 21 °C.

Vil du at nødvarmen skal være kort? På en Shelly kan du bruke **på i en periode**
(`toggle_after` eller `timer`) i stedet for et på/av-par: etter 30–60 minutter slår
kontakten seg av selv, og planen for billige timer forblir urørt.

## Ingen føler?

Spot Price Plugs 1.1 har et **garantert minimum av timer**. Navnet
`Radiator EE 6h max0.10 min2h` betyr: opptil 6 timer i døgnet til høyst 0,10 €/kWh, men
aldri under 2 timer hver dag. En dag der ingenting blir så billig, slås døgnets 2
billigste timer på. Det samme kan stilles inn i kontaktens kort: «Rediger» →
«Min t/døgn».

Minimumstimene og en føler utfyller hverandre: de første hindrer huset i å kjøles ned på
dyre dager, den andre er et sikkerhetsnett når det blir skikkelig kaldt.

## Sjekkliste

1. Gi kontakten en **fast IP-adresse** i ruteren (DHCP-reservasjon) — ellers slutter
   lenken i føleren å virke en dag.
2. Kontaktens nettgrensesnitt må **ikke ha passord** (det krever appen også).
3. Føleren og kontakten er på **samme hjemmenettverk**.
4. En batteridrevet føler bruker merkbart mer strøm på handlinger — bruk USB-strøm om du
   kan.
5. Test begge tersklene: pust på føleren eller sett den et kjølig sted, og sjekk at
   kontakten reagerer.
