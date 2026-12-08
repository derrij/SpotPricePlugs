---
layout: default
lang: fr
title: "Chauffer aux heures les moins chères : un capteur de température Wi-Fi comme thermostat pour la prise"
description: "Un capteur Wi-Fi (Shelly H&T, BleBox tempSensor) allume une prise Tasmota ou Shelly quand il fait froid et l'éteint quand la pièce est chaude — en complément du planning Nord Pool."
permalink: /fr/blog/wifi-thermostat-heating/
date: 2026-12-08
---

Un radiateur branché sur une prise qui ne s'allume qu'aux heures les moins chères fait
économiser beaucoup. Mais il y a un risque : si le prix reste au-dessus de votre plafond
plusieurs jours de suite, la prise ne s'allume presque pas et la pièce se refroidit.
Relever le plafond, c'est payer trop cher les jours ordinaires. La solution : un capteur
de température Wi-Fi dans le rôle de thermostat de sécurité. Il allume la prise quand il
fait trop froid et l'éteint quand la pièce s'est réchauffée.

## Comment ça marche

- **Spot Price Plugs** écrit un planning dans la prise : allumée aux heures les moins
  chères, éteinte ensuite.
- **Le capteur** envoie lui-même une commande à la prise quand la température franchit
  un seuil :
  - sous le minimum → « allumer » ;
  - au-dessus de la consigne → « éteindre ».
- La commande est un **webhook** : une simple requête HTTP (URL) vers la prise sur le
  réseau domestique.
- La prise suit la dernière commande reçue — du planning ou du capteur. Ni téléphone, ni
  cloud, ni Home Assistant ne sont nécessaires.

## Quels capteurs conviennent

Il faut un capteur Wi-Fi capable d'ouvrir une URL sur la condition « température
inférieure / supérieure ». Par exemple :

- **Shelly H&T Gen3** (et Shelly Plus H&T). Paramètres de l'appareil → *Actions* →
  événement de température, condition *less than* ou *greater than*, seuil et URL.
- **BleBox tempSensor / tempSensor PRO**. Dans l'application wBox → *Actions* : condition
  « Température inférieure à » ou « Température supérieure à », seuil, type d'action
  « Appeler une URL ».
- **Tout appareil Tasmota avec capteur** (par ex. DS18B20) — avec une règle et
  `WebSend`, voir ci-dessous.

Placez le capteur dans la pièce, pas à côté du radiateur — sinon il « se réchauffera »
avant la pièce.

## Webhooks pour les prises

Remplacez `192.168.1.50` par l'adresse IP de votre prise.

**Tasmota** (et OpenBeken) :

```
Allumer :  http://192.168.1.50/cm?cmnd=Power%20On
Éteindre : http://192.168.1.50/cm?cmnd=Power%20Off
```

**Shelly Gen2 / Gen3** (Plus Plug S, Plug S Gen3, Plug M Gen3 …) :

```
Allumer :         http://192.168.1.50/rpc/Switch.Set?id=0&on=true
Éteindre :        http://192.168.1.50/rpc/Switch.Set?id=0&on=false
Allumer 1 heure : http://192.168.1.50/rpc/Switch.Set?id=0&on=true&toggle_after=3600
```

**Shelly Gen1** (Shelly Plug, Plug S) :

```
Allumer :         http://192.168.1.50/relay/0?turn=on
Éteindre :        http://192.168.1.50/relay/0?turn=off
Allumer 1 heure : http://192.168.1.50/relay/0?turn=on&timer=3600
```

Testez le lien dans le navigateur d'un téléphone connecté au Wi-Fi de la maison : la
prise doit cliquer.

**Un capteur Tasmota** commande la prise avec une règle (dans la console de l'appareil
qui porte le capteur) :

```
Rule1 ON DS18B20#Temperature<17 DO WebSend [192.168.1.50] Power On ENDON
      ON DS18B20#Temperature>21 DO WebSend [192.168.1.50] Power Off ENDON
Rule1 1
```

(Saisissez la règle sur une seule ligne.) Si la prise est une Shelly, ajoutez le chemin
après l'adresse : `WebSend [192.168.1.50] /relay/0?turn=on`.

## Choisir les seuils

- **Extinction** — la température souhaitée, par ex. **21 °C** (la même que sur le
  thermostat du radiateur).
- **Allumage** — le minimum à ne pas franchir, par ex. **17 °C**.
- Un écart de 2 à 4 °C évite que la prise claque toutes les quelques minutes.

Le résultat :

- **Aux heures bon marché**, le planning allume la prise et la pièce chauffe jusqu'à
  21 °C. S'il fait plus chaud, le capteur éteint la prise plus tôt — c'est normal, la
  pièce est déjà chaude.
- **Aux heures chères**, la prise reste éteinte tant que la pièce ne descend pas sous
  17 °C. Le capteur l'allume alors et elle chauffe jusqu'à 21 °C.

Vous voulez que le chauffage de secours soit bref ? Sur une Shelly, utilisez **allumer
pour une durée** (`toggle_after` ou `timer`) au lieu d'une paire allumer / éteindre :
au bout de 30 à 60 minutes, la prise s'éteint d'elle-même et le planning des heures
bon marché reste intact.

## Pas de capteur ?

Spot Price Plugs 1.1 propose un **minimum d'heures garanti**. Le nom
`Radiator EE 6h max0.10 min2h` signifie : jusqu'à 6 heures par jour à 0,10 €/kWh au
plus, mais jamais moins de 2 heures par jour. Un jour où rien n'est aussi bon marché, les
2 heures les moins chères de la journée sont allumées. On peut régler la même chose dans
la fiche de la prise : « Modifier » → « Min. h/jour ».

Le minimum d'heures et un capteur se complètent : le premier empêche la maison de se
refroidir les jours chers, le second sert de filet de sécurité quand il fait vraiment
froid.

## Liste de contrôle

1. Donnez à la prise une **adresse IP fixe** dans le routeur (réservation DHCP) — sinon
   le lien dans le capteur cessera un jour de fonctionner.
2. L'interface web de la prise ne doit **pas avoir de mot de passe** (l'application
   l'exige aussi).
3. Le capteur et la prise sont sur le **même réseau domestique**.
4. Un capteur sur piles consomme nettement plus pour les actions — alimentez-le en USB si
   possible.
5. Testez les deux seuils : soufflez sur le capteur ou mettez-le dans un endroit frais et
   vérifiez que la prise réagit.
