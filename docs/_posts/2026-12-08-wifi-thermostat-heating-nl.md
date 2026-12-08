---
layout: default
lang: nl
title: "Verwarmen in de goedkoopste uren: een wifi-temperatuursensor als thermostaat voor de stekker"
description: "Een wifi-sensor (Shelly H&T, BleBox tempSensor) zet een Tasmota- of Shelly-stekker aan als het koud wordt en uit als de kamer warm is — samen met het Nord Pool-schema."
permalink: /nl/blog/wifi-thermostat-heating/
date: 2026-12-08
---

Een kachel op een slimme stekker die alleen in de goedkoopste uren aangaat, bespaart
veel. Maar er is een risico: als de prijs meerdere dagen achter elkaar boven je
prijsgrens blijft, gaat de stekker bijna niet aan en koelt de kamer af. De grens
verhogen betekent op gewone dagen te veel betalen. De oplossing is een
wifi-temperatuursensor als veiligheidsthermostaat: die zet de stekker aan als het te
koud wordt en uit als de kamer weer warm is.

## Hoe het werkt

- **Spot Price Plugs** schrijft een schema in de stekker: aan in de goedkoopste uren,
  daarna uit.
- **De sensor** stuurt de stekker zelf een opdracht als de temperatuur een drempel
  passeert:
  - onder het minimum → „aan”;
  - boven de gewenste waarde → „uit”.
- De opdracht is een **webhook**: een gewoon HTTP-verzoek (URL) naar de stekker via het
  thuisnetwerk.
- De stekker volgt de laatste opdracht die hij kreeg — van het schema of van de sensor.
  Telefoon, cloud of Home Assistant zijn niet nodig.

## Welke sensoren geschikt zijn

Je hebt een wifi-sensor nodig die bij de voorwaarde „temperatuur onder / boven” een URL
kan openen. Bijvoorbeeld:

- **Shelly H&T Gen3** (en Shelly Plus H&T). Apparaatinstellingen → *Actions* →
  temperatuurgebeurtenis, voorwaarde *less than* of *greater than*, drempel en URL.
- **BleBox tempSensor / tempSensor PRO**. In de app wBox → *Acties*: voorwaarde
  „Temperatuur lager dan” of „Temperatuur hoger dan”, drempel, actietype „URL aanroepen”.
- **Elk Tasmota-apparaat met sensor** (bijv. DS18B20) — met een regel en `WebSend`, zie
  hieronder.

Zet de sensor in de kamer, niet naast de kachel — anders „wordt hij warm” voordat de
kamer dat is.

## Webhooks voor de stekkers

Vervang `192.168.1.50` door het IP-adres van je stekker.

**Tasmota** (en OpenBeken):

```
Aan:  http://192.168.1.50/cm?cmnd=Power%20On
Uit:  http://192.168.1.50/cm?cmnd=Power%20Off
```

**Shelly Gen2 / Gen3** (Plus Plug S, Plug S Gen3, Plug M Gen3 …):

```
Aan:            http://192.168.1.50/rpc/Switch.Set?id=0&on=true
Uit:            http://192.168.1.50/rpc/Switch.Set?id=0&on=false
Aan voor 1 uur: http://192.168.1.50/rpc/Switch.Set?id=0&on=true&toggle_after=3600
```

**Shelly Gen1** (Shelly Plug, Plug S):

```
Aan:            http://192.168.1.50/relay/0?turn=on
Uit:            http://192.168.1.50/relay/0?turn=off
Aan voor 1 uur: http://192.168.1.50/relay/0?turn=on&timer=3600
```

Probeer de link in de browser van een telefoon op de thuis-wifi: de stekker moet klikken.

**Een Tasmota-sensor** stuurt de stekker aan met een regel (in de console van het
apparaat met de sensor):

```
Rule1 ON DS18B20#Temperature<17 DO WebSend [192.168.1.50] Power On ENDON
      ON DS18B20#Temperature>21 DO WebSend [192.168.1.50] Power Off ENDON
Rule1 1
```

(Voer de regel op één regel in.) Is de stekker een Shelly, zet dan het pad achter het
adres: `WebSend [192.168.1.50] /relay/0?turn=on`.

## Drempels kiezen

- **Uit** — de temperatuur die je wilt, bijv. **21 °C** (hetzelfde als op de eigen
  thermostaat van de kachel).
- **Aan** — het minimum waar je niet onder mag komen, bijv. **17 °C**.
- Een verschil van 2–4 °C voorkomt dat de stekker om de paar minuten klikt.

Het resultaat:

- **In goedkope uren** zet het schema de stekker aan en wordt de kamer verwarmd tot
  21 °C. Wordt het warmer, dan zet de sensor de stekker eerder uit — prima, de kamer is
  al warm.
- **In dure uren** blijft de stekker uit tot de kamer onder 17 °C zakt. Dan zet de sensor
  hem aan en verwarmt hij tot 21 °C.

Wil je dat de noodverwarming kort duurt? Gebruik bij een Shelly in plaats van een
aan/uit-paar **aan voor een bepaalde tijd** (`toggle_after` of `timer`): na 30–60 minuten
gaat de stekker vanzelf uit en blijft het schema voor de goedkope uren ongemoeid.

## Geen sensor?

Spot Price Plugs 1.1 heeft een **gegarandeerd minimum aantal uren**. De naam
`Radiator EE 6h max0.10 min2h` betekent: tot 6 uur per dag voor hooguit 0,10 €/kWh, maar
nooit minder dan 2 uur per dag. Op een dag waarop niets zo goedkoop wordt, gaan de 2
goedkoopste uren van die dag aan. Hetzelfde stel je in op de kaart van de stekker:
„Bewerken” → „Min. u/dag”.

De minimumuren en een sensor vullen elkaar aan: de eerste voorkomt dat het huis op dure
dagen afkoelt, de tweede is een vangnet als het echt koud wordt.

## Checklist

1. Geef de stekker een **vast IP-adres** in de router (DHCP-reservering) — anders werkt de
   link in de sensor op een dag niet meer.
2. De webinterface van de stekker mag **geen wachtwoord** hebben (dat vraagt de app ook).
3. Sensor en stekker zitten op **hetzelfde thuisnetwerk**.
4. Een sensor op batterijen verbruikt merkbaar meer stroom voor acties — voed hem via USB
   als dat kan.
5. Test beide drempels: adem op de sensor of zet hem op een koele plek en controleer of
   de stekker reageert.
