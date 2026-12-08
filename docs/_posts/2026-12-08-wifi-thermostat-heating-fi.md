---
layout: default
lang: fi
title: "Lämmitys halvimpina tunteina: Wi-Fi-lämpöanturi pistorasian termostaattina"
description: "Wi-Fi-anturi (Shelly H&T, BleBox tempSensor) kytkee Tasmota- tai Shelly-pistorasian päälle, kun tulee kylmä, ja pois, kun huone on lämmin — yhdessä Nord Pool -hinta-aikataulun kanssa."
permalink: /fi/blog/wifi-thermostat-heating/
date: 2026-12-08
---

Lämmitin pistorasiassa, joka kytkeytyy päälle vain halvimpina tunteina, säästää paljon.
Siinä on kuitenkin riski: jos hinta pysyy useana päivänä peräkkäin hintakattosi
yläpuolella, pistorasia tuskin kytkeytyy päälle ja huone kylmenee. Katon nostaminen taas
tarkoittaa ylimaksua tavallisina päivinä. Ratkaisu on Wi-Fi-lämpöanturi
varmistustermostaattina: se kytkee pistorasian päälle, kun tulee liian kylmä, ja pois,
kun huone on lämmennyt.

## Miten se toimii

- **Spot Price Plugs** kirjoittaa pistorasiaan aikataulun: päälle halvimpina tunteina,
  niiden jälkeen pois.
- **Anturi** lähettää pistorasialle itse komennon, kun lämpötila ylittää kynnyksen:
  - alle minimin → ”päälle”;
  - yli tavoitteen → ”pois”.
- Komento on **webhook**: tavallinen HTTP-pyyntö (URL) pistorasialle kotiverkossa.
- Pistorasia noudattaa viimeisintä saamaansa komentoa — aikataululta tai anturilta.
  Puhelinta, pilveä tai Home Assistantia ei tarvita.

## Mitkä anturit sopivat

Tarvitset Wi-Fi-anturin, joka osaa avata URL-osoitteen ehdolla ”lämpötila alle / yli”.
Esimerkiksi:

- **Shelly H&T Gen3** (myös Shelly Plus H&T). Laitteen asetukset → *Actions* →
  lämpötilatapahtuma, ehto *less than* tai *greater than*, kynnys ja URL.
- **BleBox tempSensor / tempSensor PRO**. wBox-sovelluksessa → *Toiminnot*: ehto
  ”Lämpötila alle” tai ”Lämpötila yli”, kynnys, toiminnon tyyppi ”URL-kutsu”.
- **Mikä tahansa Tasmota-laite anturilla** (esim. DS18B20) — säännöllä ja `WebSend`illä,
  esimerkki alla.

Sijoita anturi huoneeseen, ei lämmittimen viereen — muuten se ”lämpenee” ennen huonetta.

## Webhookit pistorasioille

Korvaa `192.168.1.50` pistorasiasi IP-osoitteella.

**Tasmota** (ja OpenBeken):

```
Päälle:  http://192.168.1.50/cm?cmnd=Power%20On
Pois:    http://192.168.1.50/cm?cmnd=Power%20Off
```

**Shelly Gen2 / Gen3** (Plus Plug S, Plug S Gen3, Plug M Gen3 …):

```
Päälle:            http://192.168.1.50/rpc/Switch.Set?id=0&on=true
Pois:              http://192.168.1.50/rpc/Switch.Set?id=0&on=false
Päälle 1 tunniksi: http://192.168.1.50/rpc/Switch.Set?id=0&on=true&toggle_after=3600
```

**Shelly Gen1** (Shelly Plug, Plug S):

```
Päälle:            http://192.168.1.50/relay/0?turn=on
Pois:              http://192.168.1.50/relay/0?turn=off
Päälle 1 tunniksi: http://192.168.1.50/relay/0?turn=on&timer=3600
```

Kokeile linkkiä kotiverkon Wi-Fiin yhdistetyn puhelimen selaimessa: pistorasian pitäisi
naksahtaa.

**Tasmota-anturi** ohjaa pistorasiaa säännöllä (anturilaitteen konsolissa):

```
Rule1 ON DS18B20#Temperature<17 DO WebSend [192.168.1.50] Power On ENDON
      ON DS18B20#Temperature>21 DO WebSend [192.168.1.50] Power Off ENDON
Rule1 1
```

(Syötä sääntö yhdelle riville.) Jos pistorasia on Shelly, lisää polku osoitteen perään:
`WebSend [192.168.1.50] /relay/0?turn=on`.

## Kynnysten valinta

- **Pois** — haluamasi lämpötila, esim. **21 °C** (sama kuin lämmittimen omassa
  termostaatissa).
- **Päälle** — minimi, jonka alle ei saa mennä, esim. **17 °C**.
- 2–4 °C:n ero estää pistorasiaa naksumasta muutaman minuutin välein.

Lopputulos:

- **Halpoina tunteina** aikataulu kytkee pistorasian päälle ja huone lämpenee 21 °C:een.
  Jos tulee lämpimämpää, anturi kytkee pistorasian pois aiemmin — se on kunnossa, huone
  on jo lämmin.
- **Kalliina tunteina** pistorasia on pois päältä, kunnes huone jäähtyy alle 17 °C:n.
  Silloin anturi kytkee sen päälle ja se lämmittää 21 °C:een.

Haluatko, että hätälämmitys on lyhyt? Käytä Shellyssä päälle/pois-parin sijaan
**ajastettua päällekytkentää** (`toggle_after` tai `timer`): 30–60 minuutin kuluttua
pistorasia kytkeytyy itse pois ja halpojen tuntien aikataulu säilyy ennallaan.

## Ei anturia?

Spot Price Plugs 1.1:ssä on **taattu vähimmäistuntimäärä**. Nimi
`Radiator EE 6h max0.10 min2h` tarkoittaa: enintään 6 tuntia vuorokaudessa hintaan
korkeintaan 0,10 €/kWh, mutta vähintään 2 tuntia joka päivä. Jos jonain päivänä ei ole
niin halpaa, päälle kytketään vuorokauden 2 halvinta tuntia. Saman voi asettaa
pistorasian kortissa: ”Muokkaa” → ”Väh. h/vrk”.

Vähimmäistunnit ja anturi täydentävät toisiaan: ensimmäinen estää taloa jäähtymästä
kalliina päivinä, jälkimmäinen on turvaverkko, jos tulee todella kylmä.

## Tarkistuslista

1. Anna pistorasialle reitittimessä **kiinteä IP-osoite** (DHCP-varaus) — muuten
   anturissa oleva linkki lakkaa jonain päivänä toimimasta.
2. Pistorasian verkkokäyttöliittymässä **ei saa olla salasanaa** (sitä vaatii myös
   sovellus).
3. Anturi ja pistorasia ovat **samassa kotiverkossa**.
4. Paristokäyttöinen anturi kuluttaa toimintoihin selvästi enemmän virtaa — käytä
   USB-virtaa, jos mahdollista.
5. Testaa molemmat kynnykset: henkäise anturiin tai vie se viileään paikkaan ja
   tarkista, että pistorasia reagoi.
