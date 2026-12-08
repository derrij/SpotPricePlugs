---
layout: default
lang: lt
title: "Šildymas pigiausiomis valandomis: Wi-Fi temperatūros jutiklis kaip lizdo termostatas"
description: "Wi-Fi jutiklis (Shelly H&T, BleBox tempSensor) įjungia Tasmota ar Shelly lizdą, kai atvėsta, ir išjungia, kai patalpa sušyla, — kartu su Nord Pool kainų grafiku."
permalink: /lt/blog/wifi-thermostat-heating/
date: 2026-12-08
---

Šildytuvas lizde, kuris įsijungia tik pigiausiomis valandomis, sutaupo daug. Tačiau yra
rizika: jei kelias dienas iš eilės kaina nenukrenta žemiau jūsų ribos, lizdas beveik
neįsijungia ir patalpoje pasidaro šalta. Pakelti ribą reiškia permokėti įprastomis
dienomis. Sprendimas — Wi-Fi temperatūros jutiklis kaip apsauginis termostatas: jis
įjungia lizdą, kai pasidaro per šalta, ir išjungia, kai patalpa sušyla.

## Kaip tai veikia

- **Spot Price Plugs** įrašo į lizdą grafiką: įjungti pigiausiomis valandomis, po jų
  išjungti.
- **Jutiklis** pats siunčia lizdui komandą, kai temperatūra peržengia slenkstį:
  - žemiau minimalios → „įjungti“;
  - aukščiau norimos → „išjungti“.
- Komanda yra **žiniatinklio kablys** (webhook): paprasta HTTP užklausa (URL) lizdui
  namų tinkle.
- Lizdas vykdo paskutinę gautą komandą — iš grafiko arba iš jutiklio. Telefono, debesies
  ar Home Assistant nereikia.

## Kokie jutikliai tinka

Reikia Wi-Fi jutiklio, kuris pagal sąlygą „temperatūra žemesnė / aukštesnė“ moka
atidaryti URL. Pavyzdžiui:

- **Shelly H&T Gen3** (taip pat Shelly Plus H&T). Įrenginio nustatymai → *Actions* →
  temperatūros įvykis, sąlyga *less than* arba *greater than*, slenkstis ir URL.
- **BleBox tempSensor / tempSensor PRO**. Programėlėje wBox → *Veiksmai*: sąlyga
  „Temperatūra žemesnė nei“ arba „Temperatūra aukštesnė nei“, slenkstis, veiksmo tipas
  „URL iškvietimas“.
- **Bet koks Tasmota įrenginys su jutikliu** (pvz., DS18B20) — taisykle su `WebSend`,
  pavyzdys žemiau.

Jutiklį statykite kambaryje, o ne šalia šildytuvo, — kitaip jis „sušils“ anksčiau nei
kambarys.

## Žiniatinklio kabliai lizdams

Vietoj `192.168.1.50` įrašykite savo lizdo IP adresą.

**Tasmota** (ir OpenBeken):

```
Įjungti:   http://192.168.1.50/cm?cmnd=Power%20On
Išjungti:  http://192.168.1.50/cm?cmnd=Power%20Off
```

**Shelly Gen2 / Gen3** (Plus Plug S, Plug S Gen3, Plug M Gen3 …):

```
Įjungti:             http://192.168.1.50/rpc/Switch.Set?id=0&on=true
Išjungti:            http://192.168.1.50/rpc/Switch.Set?id=0&on=false
Įjungti 1 valandai:  http://192.168.1.50/rpc/Switch.Set?id=0&on=true&toggle_after=3600
```

**Shelly Gen1** (Shelly Plug, Plug S):

```
Įjungti:             http://192.168.1.50/relay/0?turn=on
Išjungti:            http://192.168.1.50/relay/0?turn=off
Įjungti 1 valandai:  http://192.168.1.50/relay/0?turn=on&timer=3600
```

Patikrinkite nuorodą telefono, prijungto prie namų Wi-Fi, naršyklėje: lizdas turi
spragtelėti.

**Tasmota jutiklis** valdo lizdą taisykle (įrenginio su jutikliu konsolėje):

```
Rule1 ON DS18B20#Temperature<17 DO WebSend [192.168.1.50] Power On ENDON
      ON DS18B20#Temperature>21 DO WebSend [192.168.1.50] Power Off ENDON
Rule1 1
```

(Taisyklę įveskite viena eilute.) Jei lizdas yra Shelly, po adreso nurodykite kelią:
`WebSend [192.168.1.50] /relay/0?turn=on`.

## Kaip pasirinkti slenksčius

- **Išjungimas** — norima temperatūra, pvz., **21 °C** (tiek pat, kiek šildytuvo
  termostate).
- **Įjungimas** — minimumas, žemiau kurio nusileisti negalima, pvz., **17 °C**.
- 2–4 °C skirtumas neleidžia lizdui spragsėti kas kelias minutes.

Kas gaunasi:

- **Pigiomis valandomis** lizdą įjungia grafikas, ir kambarys sušyla iki 21 °C. Jei
  pasidaro šilčiau, jutiklis išjungs lizdą anksčiau — tai normalu, šilta jau yra.
- **Brangiomis valandomis** lizdas išjungtas, kol kambaryje nepasidaro šalčiau nei
  17 °C. Tada jutiklis jį įjungia, ir jis šildo iki 21 °C.

Norite, kad avarinis šildymas būtų trumpas? Shelly atveju vietoj poros „įjungti /
išjungti“ naudokite **įjungimą tam tikram laikui** (`toggle_after` arba `timer`): po
30–60 minučių lizdas išsijungs pats, o pigių valandų grafikas liks nepaliestas.

## Jei jutiklio nėra

Spot Price Plugs 1.1 turi **garantuotą minimalų valandų skaičių**. Pavadinimas
`Radiator EE 6h max0.10 min2h` reiškia: iki 6 valandų per parą už kainą ne didesnę nei
0,10 €/kWh, bet ne mažiau kaip 2 valandas kasdien. Jei kurią dieną taip pigiai nebūna,
įjungiamos 2 pigiausios tos paros valandos. Tą patį galima nustatyti lizdo kortelėje:
„Redaguoti“ → „Min. val./d.“.

Minimalios valandos ir jutiklis puikiai papildo vienas kitą: pirmosios neleidžia namams
atvėsti brangiomis dienomis, antrasis apdraudžia, jei pasidaro visai šalta.

## Kontrolinis sąrašas

1. Maršrutizatoriuje suteikite lizdui **pastovų IP adresą** (DHCP rezervacija) — kitaip
   nuoroda jutiklyje vieną dieną nustos veikti.
2. Lizdo žiniatinklio sąsaja **neturi turėti slaptažodžio** (to reikia ir programėlei).
3. Jutiklis ir lizdas yra **tame pačiame namų tinkle**.
4. Jutiklis su baterijomis veiksmams sunaudoja pastebimai daugiau energijos — jei galite,
   maitinkite jį per USB.
5. Patikrinkite abu slenksčius: pakvėpuokite į jutiklį arba nuneškite jį į vėsią vietą
   ir įsitikinkite, kad lizdas reaguoja.
