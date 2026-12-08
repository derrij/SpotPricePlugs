---
layout: default
lang: ee
title: "Küte odavatel tundidel: Wi-Fi temperatuuriandur pistiku termostaadina"
description: "Wi-Fi andur (Shelly H&T, BleBox tempSensor) lülitab Tasmota või Shelly pistiku jahedaga sisse ja soojaga välja — koos Nord Pooli hinnagraafikuga."
permalink: /ee/blog/wifi-thermostat-heating/
date: 2026-12-08
---

Küttekeha pistikus, mis lülitub sisse ainult odavaimatel tundidel, säästab palju. Kuid
on üks oht: kui hind püsib mitu päeva järjest üle teie hinnalae, lülitub pistik harva
sisse ja ruum jahtub. Hinnalae tõstmine tähendab aga tavalistel päevadel ülemaksmist.
Lahendus on Wi-Fi temperatuuriandur turvatermostaadina: see lülitab pistiku sisse, kui
läheb liiga külmaks, ja välja, kui ruum on soojaks saanud.

## Kuidas see töötab

- **Spot Price Plugs** kirjutab pistikusse graafiku: sisse odavaimatel tundidel, pärast
  neid välja.
- **Andur** saadab pistikule ise käsu, kui temperatuur ületab läve:
  - alla miinimumi → „sisse“;
  - üle soovitud taseme → „välja“.
- Käsk on **veebikonks** (webhook): tavaline HTTP-päring (URL) pistikule koduvõrgu kaudu.
- Pistik täidab viimase saadud käsu — graafikult või andurilt. Telefoni, pilve ega Home
  Assistanti pole vaja.

## Millised andurid sobivad

Vaja on Wi-Fi andurit, mis oskab tingimusel „temperatuur alla / üle“ avada URL-i.
Näiteks:

- **Shelly H&T Gen3** (ka Shelly Plus H&T). Seadme seaded → *Actions* →
  temperatuurisündmus, tingimus *less than* või *greater than*, lävi ja URL.
- **BleBox tempSensor / tempSensor PRO**. Rakenduses wBox → *Toimingud*: tingimus
  „Temperatuur madalam kui“ või „Temperatuur kõrgem kui“, lävi, toimingu tüüp
  „URL-i väljakutse“.
- **Iga Tasmota seade anduriga** (nt DS18B20) — reegli ja `WebSend` abil, vt allpool.

Pange andur tuppa, mitte küttekeha kõrvale, muidu „soojeneb“ see enne ruumi.

## Veebikonksud pistikutele

Asendage `192.168.1.50` oma pistiku IP-aadressiga.

**Tasmota** (ja OpenBeken):

```
Sisse:  http://192.168.1.50/cm?cmnd=Power%20On
Välja:  http://192.168.1.50/cm?cmnd=Power%20Off
```

**Shelly Gen2 / Gen3** (Plus Plug S, Plug S Gen3, Plug M Gen3 …):

```
Sisse:          http://192.168.1.50/rpc/Switch.Set?id=0&on=true
Välja:          http://192.168.1.50/rpc/Switch.Set?id=0&on=false
Sisse 1 tunniks: http://192.168.1.50/rpc/Switch.Set?id=0&on=true&toggle_after=3600
```

**Shelly Gen1** (Shelly Plug, Plug S):

```
Sisse:          http://192.168.1.50/relay/0?turn=on
Välja:          http://192.168.1.50/relay/0?turn=off
Sisse 1 tunniks: http://192.168.1.50/relay/0?turn=on&timer=3600
```

Proovige linki koduvõrgus oleva telefoni brauseris: pistik peaks klõpsatama.

**Tasmota andur** juhib pistikut reegliga (anduriga seadme konsoolis):

```
Rule1 ON DS18B20#Temperature<17 DO WebSend [192.168.1.50] Power On ENDON
      ON DS18B20#Temperature>21 DO WebSend [192.168.1.50] Power Off ENDON
Rule1 1
```

(Reegel sisestage ühel real.) Kui pistik on Shelly, lisage aadressi järele tee:
`WebSend [192.168.1.50] /relay/0?turn=on`.

## Kuidas lävesid valida

- **Väljalülitus** — soovitud temperatuur, nt **21 °C** (sama, mis küttekeha enda
  termostaadil).
- **Sisselülitus** — miinimum, millest allapoole minna ei tohi, nt **17 °C**.
- 2–4 °C vahe hoiab ära, et pistik iga paari minuti järel ei klõpsuks.

Tulemus:

- **Odavatel tundidel** lülitab pistiku sisse graafik ja ruum soojeneb 21 °C-ni. Kui
  läheb soojemaks, lülitab andur pistiku varem välja — see on korras, ruum on juba soe.
- **Kallitel tundidel** on pistik väljas, kuni ruum jahtub alla 17 °C. Siis lülitab
  andur selle sisse ja see kütab 21 °C-ni.

Soovite, et hädaküte oleks lühike? Shelly puhul kasutage sisse/välja paari asemel
**ajaga sisselülitust** (`toggle_after` või `timer`): 30–60 minuti pärast lülitub
pistik ise välja ja odavate tundide graafik jääb puutumata.

## Kui andurit pole

Spot Price Plugs 1.1 pakub **garanteeritud miinimumtunde**. Nimi
`Radiaator EE 6h max0.10 min2h` tähendab: kuni 6 tundi päevas hinnaga kuni
0,10 €/kWh, kuid mitte vähem kui 2 tundi päevas. Kui mõnel päeval nii odavat elektrit
ei tule, lülitatakse sisse selle päeva 2 odavaimat tundi. Sama saab määrata pistiku
kaardil: „Muuda“ → „Min h/päevas“.

Miinimumtunnid ja andur täiendavad teineteist: esimene ei lase majal kallitel päevadel
jahtuda, teine on turvavõrk, kui läheb päris külmaks.

## Kontrollnimekiri

1. Andke pistikule ruuteris **püsiv IP-aadress** (DHCP reserveerimine) — muidu lakkab
   anduris olev link ühel päeval töötamast.
2. Pistiku veebiliidesel **ei tohi olla parooli** (seda vajab ka rakendus).
3. Andur ja pistik on **samas koduvõrgus**.
4. Patareitoitel andur kulutab toimingutele märgatavalt rohkem energiat — võimalusel
   toitke seda USB kaudu.
5. Kontrollige mõlemat läve: hingake andurile või viige see jahedasse kohta ja vaadake,
   kas pistik reageerib.
