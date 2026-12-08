---
layout: default
lang: lv
title: "Apkure lētākajās stundās: Wi-Fi temperatūras sensors kā kontaktligzdas termostats"
description: "Wi-Fi sensors (Shelly H&T, BleBox tempSensor) ieslēdz Tasmota vai Shelly kontaktligzdu, kad kļūst auksti, un izslēdz, kad telpa sasilusi, — kopā ar Nord Pool cenu grafiku."
permalink: /lv/blog/wifi-thermostat-heating/
date: 2026-12-08
---

Sildītājs kontaktligzdā, kas ieslēdzas tikai lētākajās stundās, ietaupa daudz. Taču ir
risks: ja vairākas dienas pēc kārtas cena nenokrītas zem jūsu limita, kontaktligzda
gandrīz neieslēdzas un telpā kļūst auksti. Paaugstināt limitu nozīmē pārmaksāt parastajās
dienās. Risinājums ir Wi-Fi temperatūras sensors drošības termostata lomā: tas ieslēdz
kontaktligzdu, kad kļūst pārāk auksti, un izslēdz, kad telpa ir sasilusi.

## Kā tas darbojas

- **Spot Price Plugs** ieraksta kontaktligzdā grafiku: ieslēgt lētākajās stundās,
  pēc tām izslēgt.
- **Sensors** pats nosūta kontaktligzdai komandu, kad temperatūra šķērso slieksni:
  - zem minimālās → „ieslēgt”;
  - virs vēlamās → „izslēgt”.
- Komanda ir **tīmekļa āķis** (webhook): parasts HTTP pieprasījums (URL) kontaktligzdai
  mājas tīklā.
- Kontaktligzda izpilda pēdējo saņemto komandu — no grafika vai no sensora. Tālrunis,
  mākonis un Home Assistant nav vajadzīgi.

## Kādi sensori der

Vajadzīgs Wi-Fi sensors, kas pie nosacījuma „temperatūra zem / virs” prot atvērt URL.
Piemēram:

- **Shelly H&T Gen3** (arī Shelly Plus H&T). Ierīces iestatījumi → *Actions* →
  temperatūras notikums, nosacījums *less than* vai *greater than*, slieksnis un URL.
- **BleBox tempSensor / tempSensor PRO**. Lietotnē wBox → *Darbības*: nosacījums
  „Temperatūra zemāka par” vai „Temperatūra augstāka par”, slieksnis, darbības veids
  „URL izsaukums”.
- **Jebkura Tasmota ierīce ar sensoru** (piemēram, DS18B20) — ar noteikumu un `WebSend`,
  piemērs zemāk.

Novietojiet sensoru telpā, nevis blakus sildītājam, — citādi tas „sasils” agrāk nekā
telpa.

## Tīmekļa āķi kontaktligzdām

`192.168.1.50` vietā ierakstiet savas kontaktligzdas IP adresi.

**Tasmota** (un OpenBeken):

```
Ieslēgt:  http://192.168.1.50/cm?cmnd=Power%20On
Izslēgt:  http://192.168.1.50/cm?cmnd=Power%20Off
```

**Shelly Gen2 / Gen3** (Plus Plug S, Plug S Gen3, Plug M Gen3 …):

```
Ieslēgt:             http://192.168.1.50/rpc/Switch.Set?id=0&on=true
Izslēgt:             http://192.168.1.50/rpc/Switch.Set?id=0&on=false
Ieslēgt uz 1 stundu: http://192.168.1.50/rpc/Switch.Set?id=0&on=true&toggle_after=3600
```

**Shelly Gen1** (Shelly Plug, Plug S):

```
Ieslēgt:             http://192.168.1.50/relay/0?turn=on
Izslēgt:             http://192.168.1.50/relay/0?turn=off
Ieslēgt uz 1 stundu: http://192.168.1.50/relay/0?turn=on&timer=3600
```

Pārbaudiet saiti tālruņa pārlūkā, kas pieslēgts mājas Wi-Fi: kontaktligzdai jānoklikšķ.

**Tasmota sensors** vada kontaktligzdu ar noteikumu (ierīces ar sensoru konsolē):

```
Rule1 ON DS18B20#Temperature<17 DO WebSend [192.168.1.50] Power On ENDON
      ON DS18B20#Temperature>21 DO WebSend [192.168.1.50] Power Off ENDON
Rule1 1
```

(Noteikumu ievadiet vienā rindā.) Ja kontaktligzda ir Shelly, pēc adreses norādiet ceļu:
`WebSend [192.168.1.50] /relay/0?turn=on`.

## Kā izvēlēties sliekšņus

- **Izslēgšana** — vēlamā temperatūra, piemēram, **21 °C** (tāpat kā sildītāja
  termostatā).
- **Ieslēgšana** — minimums, zem kura nedrīkst noslīdēt, piemēram, **17 °C**.
- 2–4 °C starpība neļauj kontaktligzdai klikšķēt ik pēc dažām minūtēm.

Rezultāts:

- **Lētajās stundās** kontaktligzdu ieslēdz grafiks, un telpa sasilst līdz 21 °C. Ja
  kļūst siltāks, sensors izslēgs kontaktligzdu agrāk — tas ir normāli, siltums jau ir.
- **Dārgajās stundās** kontaktligzda ir izslēgta, līdz telpā kļūst aukstāks par 17 °C.
  Tad sensors to ieslēdz, un tā silda līdz 21 °C.

Gribat, lai avārijas apkure būtu īsa? Shelly gadījumā pāra „ieslēgt / izslēgt” vietā
izmantojiet **ieslēgšanu uz laiku** (`toggle_after` vai `timer`): pēc 30–60 minūtēm
kontaktligzda izslēgsies pati, un lēto stundu grafiks paliks neskarts.

## Ja sensora nav

Spot Price Plugs 1.1 ir **garantētais minimālais stundu skaits**. Nosaukums
`Radiator EE 6h max0.10 min2h` nozīmē: līdz 6 stundām dienā par cenu ne augstāku kā
0,10 €/kWh, bet ne mazāk kā 2 stundas katru dienu. Ja kādā dienā tik lēti nav, tiek
ieslēgtas 2 šīs dienas lētākās stundas. To pašu var iestatīt kontaktligzdas kartītē:
„Rediģēt” → „Min. h/dienā”.

Minimālās stundas un sensors labi papildina viens otru: pirmās neļauj mājai atdzist
dārgās dienās, otrais apdrošina, ja kļūst pavisam auksti.

## Kontrolsaraksts

1. Piešķiriet kontaktligzdai maršrutētājā **pastāvīgu IP adresi** (DHCP rezervācija) —
   citādi saite sensorā kādu dienu pārstās darboties.
2. Kontaktligzdas tīmekļa saskarnei **nedrīkst būt paroles** (tas vajadzīgs arī
   lietotnei).
3. Sensors un kontaktligzda ir **vienā mājas tīklā**.
4. Sensors ar baterijām darbībām tērē manāmi vairāk enerģijas — ja iespējams, barojiet
   to no USB.
5. Pārbaudiet abus sliekšņus: uzelpojiet uz sensoru vai aiznesiet to vēsā vietā un
   pārliecinieties, ka kontaktligzda reaģē.
