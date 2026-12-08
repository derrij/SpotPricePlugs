---
layout: default
lang: da
title: "Opvarmning i de billigste timer: en Wi-Fi-temperaturføler som termostat for stikket"
description: "En Wi-Fi-føler (Shelly H&T, BleBox tempSensor) tænder et Tasmota- eller Shelly-stik, når det bliver koldt, og slukker, når rummet er varmt — sammen med Nord Pool-tidsplanen."
permalink: /da/blog/wifi-thermostat-heating/
date: 2026-12-08
---

En radiator på et stik, der kun tænder i de billigste timer, sparer meget. Men der er en
risiko: hvis prisen ligger over dit prisloft flere dage i træk, tænder stikket næsten
aldrig, og rummet bliver koldt. At hæve loftet betyder at betale for meget på
almindelige dage. Løsningen er en Wi-Fi-temperaturføler som sikkerhedstermostat: den
tænder stikket, når det bliver for koldt, og slukker det, når rummet er blevet varmt.

## Sådan virker det

- **Spot Price Plugs** skriver en tidsplan ind i stikket: tændt i de billigste timer,
  slukket efter dem.
- **Føleren** sender selv stikket en kommando, når temperaturen krydser en tærskel:
  - under minimum → „tænd“;
  - over det ønskede → „sluk“.
- Kommandoen er en **webhook**: en almindelig HTTP-forespørgsel (URL) til stikket på
  hjemmenetværket.
- Stikket følger den seneste kommando, det har fået — fra tidsplanen eller fra føleren.
  Hverken telefon, sky eller Home Assistant er nødvendig.

## Hvilke følere virker

Du skal bruge en Wi-Fi-føler, der kan åbne en URL ved betingelsen „temperatur under /
over“. For eksempel:

- **Shelly H&T Gen3** (og Shelly Plus H&T). Enhedens indstillinger → *Actions* →
  temperaturhændelse, betingelse *less than* eller *greater than*, tærskel og URL.
- **BleBox tempSensor / tempSensor PRO**. I appen wBox → *Handlinger*: betingelse
  „Temperatur lavere end“ eller „Temperatur højere end“, tærskel, handlingstype
  „Kald URL“.
- **Enhver Tasmota-enhed med føler** (f.eks. DS18B20) — med en regel og `WebSend`, se
  nedenfor.

Placer føleren i rummet, ikke ved siden af radiatoren — ellers „bliver den varm“ før
rummet.

## Webhooks til stikkene

Erstat `192.168.1.50` med dit stiks IP-adresse.

**Tasmota** (og OpenBeken):

```
Tænd:   http://192.168.1.50/cm?cmnd=Power%20On
Sluk:   http://192.168.1.50/cm?cmnd=Power%20Off
```

**Shelly Gen2 / Gen3** (Plus Plug S, Plug S Gen3, Plug M Gen3 …):

```
Tænd:             http://192.168.1.50/rpc/Switch.Set?id=0&on=true
Sluk:             http://192.168.1.50/rpc/Switch.Set?id=0&on=false
Tænd i 1 time:    http://192.168.1.50/rpc/Switch.Set?id=0&on=true&toggle_after=3600
```

**Shelly Gen1** (Shelly Plug, Plug S):

```
Tænd:             http://192.168.1.50/relay/0?turn=on
Sluk:             http://192.168.1.50/relay/0?turn=off
Tænd i 1 time:    http://192.168.1.50/relay/0?turn=on&timer=3600
```

Prøv linket i browseren på en telefon på hjemmets Wi-Fi: stikket skal klikke.

**En Tasmota-føler** styrer stikket med en regel (i konsollen på enheden med føleren):

```
Rule1 ON DS18B20#Temperature<17 DO WebSend [192.168.1.50] Power On ENDON
      ON DS18B20#Temperature>21 DO WebSend [192.168.1.50] Power Off ENDON
Rule1 1
```

(Indtast reglen på én linje.) Hvis stikket er en Shelly, så sæt stien efter adressen:
`WebSend [192.168.1.50] /relay/0?turn=on`.

## Valg af tærskler

- **Sluk** — den temperatur, du ønsker, f.eks. **21 °C** (det samme som på radiatorens
  egen termostat).
- **Tænd** — minimum, du ikke må komme under, f.eks. **17 °C**.
- En forskel på 2–4 °C forhindrer stikket i at klikke med få minutters mellemrum.

Resultatet:

- **I billige timer** tænder tidsplanen stikket, og rummet varmes op til 21 °C. Bliver
  det varmere, slukker føleren stikket tidligere — det er fint, rummet er allerede varmt.
- **I dyre timer** er stikket slukket, indtil rummet bliver koldere end 17 °C. Så tænder
  føleren det, og det varmer op til 21 °C.

Vil du have, at nødvarmen er kort? På en Shelly kan du bruge **tænd i en periode**
(`toggle_after` eller `timer`) i stedet for et tænd/sluk-par: efter 30–60 minutter
slukker stikket af sig selv, og tidsplanen for billige timer forbliver urørt.

## Ingen føler?

Spot Price Plugs 1.1 har et **garanteret minimum af timer**. Navnet
`Radiator EE 6h max0.10 min2h` betyder: op til 6 timer i døgnet til højst 0,10 €/kWh,
men aldrig under 2 timer hver dag. En dag, hvor intet bliver så billigt, tændes døgnets
2 billigste timer. Det samme kan indstilles i stikkets kort: „Rediger“ → „Min t/døgn“.

Minimumstimerne og en føler supplerer hinanden: de første forhindrer huset i at køle ned
på dyre dage, den anden er et sikkerhedsnet, når det bliver rigtig koldt.

## Tjekliste

1. Giv stikket en **fast IP-adresse** i routeren (DHCP-reservation) — ellers holder
   linket i føleren op med at virke en dag.
2. Stikkets webgrænseflade må **ikke have adgangskode** (det kræver appen også).
3. Føleren og stikket er på **samme hjemmenetværk**.
4. En batteridrevet føler bruger mærkbart mere strøm på handlinger — forsyn den via USB,
   hvis du kan.
5. Test begge tærskler: pust på føleren eller sæt den et køligt sted, og tjek, at stikket
   reagerer.
