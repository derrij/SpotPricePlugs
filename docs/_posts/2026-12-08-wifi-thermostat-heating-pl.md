---
layout: default
lang: pl
title: "Ogrzewanie w najtańszych godzinach: czujnik temperatury Wi-Fi jako termostat gniazdka"
description: "Czujnik Wi-Fi (Shelly H&T, BleBox tempSensor) włącza gniazdko Tasmota lub Shelly, gdy robi się zimno, i wyłącza, gdy pomieszczenie się nagrzeje — razem z harmonogramem cen Nord Pool."
permalink: /pl/blog/wifi-thermostat-heating/
date: 2026-12-08
---

Grzejnik w gniazdku, które włącza się tylko w najtańszych godzinach, pozwala dużo
zaoszczędzić. Jest jednak ryzyko: jeśli przez kilka dni z rzędu cena nie spada poniżej
Twojego limitu, gniazdko prawie się nie włącza i w pomieszczeniu robi się zimno.
Podniesienie limitu oznacza przepłacanie w zwykłe dni. Rozwiązaniem jest czujnik
temperatury Wi-Fi w roli termostatu zabezpieczającego: włącza gniazdko, gdy robi się za
zimno, i wyłącza je, gdy pomieszczenie się nagrzeje.

## Jak to działa

- **Spot Price Plugs** zapisuje w gniazdku harmonogram: włączyć w najtańszych godzinach,
  wyłączyć po nich.
- **Czujnik** sam wysyła gniazdku polecenie, gdy temperatura przekroczy próg:
  - poniżej minimalnej → „włącz”;
  - powyżej docelowej → „wyłącz”.
- Polecenie to **webhook**: zwykłe żądanie HTTP (URL) do gniazdka w sieci domowej.
- Gniazdko wykonuje ostatnie otrzymane polecenie — z harmonogramu albo z czujnika.
  Telefon, chmura ani Home Assistant nie są potrzebne.

## Jakie czujniki się nadają

Potrzebny jest czujnik Wi-Fi, który przy warunku „temperatura poniżej / powyżej” potrafi
otworzyć adres URL. Na przykład:

- **Shelly H&T Gen3** (także Shelly Plus H&T). Ustawienia urządzenia → *Actions* →
  zdarzenie temperatury, warunek *less than* lub *greater than*, próg i URL.
- **BleBox tempSensor / tempSensor PRO**. W aplikacji wBox → *Akcje*: warunek
  „Temperatura niższa niż” lub „Temperatura wyższa niż”, próg, typ akcji „Wywołaj URL”.
- **Dowolne urządzenie z Tasmotą i czujnikiem** (np. DS18B20) — regułą z `WebSend`,
  przykład poniżej.

Umieść czujnik w pokoju, a nie obok grzejnika — inaczej „nagrzeje się” wcześniej niż
pokój.

## Webhooki dla gniazdek

Zamiast `192.168.1.50` wpisz adres IP swojego gniazdka.

**Tasmota** (i OpenBeken):

```
Włącz:   http://192.168.1.50/cm?cmnd=Power%20On
Wyłącz:  http://192.168.1.50/cm?cmnd=Power%20Off
```

**Shelly Gen2 / Gen3** (Plus Plug S, Plug S Gen3, Plug M Gen3 …):

```
Włącz:              http://192.168.1.50/rpc/Switch.Set?id=0&on=true
Wyłącz:             http://192.168.1.50/rpc/Switch.Set?id=0&on=false
Włącz na 1 godzinę: http://192.168.1.50/rpc/Switch.Set?id=0&on=true&toggle_after=3600
```

**Shelly Gen1** (Shelly Plug, Plug S):

```
Włącz:              http://192.168.1.50/relay/0?turn=on
Wyłącz:             http://192.168.1.50/relay/0?turn=off
Włącz na 1 godzinę: http://192.168.1.50/relay/0?turn=on&timer=3600
```

Sprawdź link w przeglądarce telefonu połączonego z domowym Wi-Fi: gniazdko powinno
kliknąć.

**Czujnik z Tasmotą** steruje gniazdkiem za pomocą reguły (w konsoli urządzenia z
czujnikiem):

```
Rule1 ON DS18B20#Temperature<17 DO WebSend [192.168.1.50] Power On ENDON
      ON DS18B20#Temperature>21 DO WebSend [192.168.1.50] Power Off ENDON
Rule1 1
```

(Regułę wpisz w jednej linii.) Jeśli gniazdko to Shelly, po adresie podaj ścieżkę:
`WebSend [192.168.1.50] /relay/0?turn=on`.

## Jak dobrać progi

- **Wyłączenie** — temperatura, którą chcesz uzyskać, np. **21 °C** (tyle samo, co na
  termostacie grzejnika).
- **Włączenie** — minimum, poniżej którego nie wolno zejść, np. **17 °C**.
- Różnica 2–4 °C sprawia, że gniazdko nie klika co kilka minut.

Co z tego wynika:

- **W tanich godzinach** gniazdko włącza harmonogram, a pokój nagrzewa się do 21 °C. Jeśli
  zrobi się cieplej, czujnik wyłączy gniazdko wcześniej — to normalne, jest już ciepło.
- **W drogich godzinach** gniazdko jest wyłączone, dopóki w pokoju nie zrobi się zimniej
  niż 17 °C. Wtedy czujnik je włączy i będzie grzało do 21 °C.

Chcesz, żeby awaryjne grzanie było krótkie? W Shelly zamiast pary „włącz / wyłącz” użyj
**włączenia na czas** (`toggle_after` lub `timer`): po 30–60 minutach gniazdko wyłączy
się samo, a harmonogram tanich godzin pozostanie nietknięty.

## Bez czujnika?

Spot Price Plugs 1.1 ma **gwarantowane minimum godzin**. Nazwa
`Radiator EE 6h max0.10 min2h` oznacza: do 6 godzin na dobę w cenie nie wyższej niż
0,10 €/kWh, ale nie mniej niż 2 godziny każdego dnia. Jeśli któregoś dnia nie ma tak
taniego prądu, włączane są 2 najtańsze godziny tej doby. To samo można ustawić na
karcie gniazdka: „Edytuj” → „Min. h/dzień”.

Minimum godzin i czujnik dobrze się uzupełniają: pierwsze nie pozwala domowi wychłodzić
się w drogie dni, drugi zabezpiecza, gdy zrobi się naprawdę zimno.

## Lista kontrolna

1. Nadaj gniazdku w routerze **stały adres IP** (rezerwacja DHCP) — inaczej link w
   czujniku któregoś dnia przestanie działać.
2. Interfejs webowy gniazdka **nie może mieć hasła** (wymaga tego też aplikacja).
3. Czujnik i gniazdko są w **tej samej sieci domowej**.
4. Czujnik na baterie zużywa na akcje zauważalnie więcej energii — jeśli możesz, zasilaj
   go przez USB.
5. Sprawdź oba progi: chuchnij na czujnik lub przenieś go w chłodne miejsce i zobacz, czy
   gniazdko reaguje.
