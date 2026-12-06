# Military Arsenal

Fabric-Mod für **Minecraft Java 26.3** mit militärischen Waffen, Fahrzeugen und Raketensystemen. Alles ist craftbar und halbwegs balanced.

![Bunker nach einem Raketenangriff](docs/raketen-treffer.jpg)

## Inhalt

**Handfeuerwaffen**: Pistole, Maschinenpistole, Sturmgewehr, Schrotflinte, Scharfschützengewehr (.50).
Das Scharfschützengewehr hat ein echtes Zielfernrohr: Schleichen zoomt hinein (4×, 8× oder 12×, umschalten mit dem Mausrad), mit Mil-Dot-Absehen und Entfernungsmesser. Durch das Zielfernrohr trifft es genau, aus der Hüfte streut es stark.
Die Waffen werden über Magazine nachgeladen (Pistole, MP, STANAG, Scharfschütze). Munition gibt es in 9 mm, 5,56 mm, .50 BMG und Kaliber 12.

**Schwere Waffen**
- Raketenwerfer (Panzerfaust)
- Lenkwaffensystem mit Lenkflugkörpern
- Handgranaten
- Artillerie-Funkgerät: ruft Raketenartillerie auf ein Ziel

**Fahrzeuge**
- Fahrbarer Kampfpanzer mit 120-mm-Kanone.
- **Kampfjet**: W/S regeln den Schub, gelenkt wird mit der Maus (der Jet dreht dorthin, wohin du schaust). Ab etwa 65 km/h die Nase hochziehen und abheben, Höchstgeschwindigkeit etwa 160 km/h. Wer zu langsam wird, verliert den Auftrieb. Wer zu hart aufsetzt oder gegen eine Wand fliegt, stürzt ab.
  - Linksklick: Bordkanone (.50-BMG-Patronen aus dem Inventar)
  - Rechtsklick: Rakete abfeuern oder Bombe abwerfen, **V** wechselt die Waffe
  - Beladen: den Jet mit Raketen (bis 8) oder Fliegerbomben (bis 6) rechtsklicken. Ein Eisenblock repariert ihn.
  - Wer in der Luft aussteigt, wird mit dem Schleudersitz herauskatapultiert und schwebt langsam zu Boden.
- **Dampfkatapult**: Ein Jet, der mit mehr als halbem Schub auf diesem Block steht, ist sofort auf Startgeschwindigkeit.

**Gunship (AC-130-artig)**
- Viermotorige fliegende Feuerleitzentrale mit 5 Plätzen. Rechtsklick steigt ein, **G** wechselt zum nächsten freien Platz.
  - **Pilot**: W/S regeln den Schub, gelenkt wird mit der Maus. Abheben ab etwa 35 km/h, Höchstgeschwindigkeit etwa 100 km/h. Mit vollem Schub steigt es auch steil, ohne in den Strömungsabriss zu geraten.
  - **25-mm-Gatling**, **40-mm-Bofors** und **105-mm-Haubitze**: Linksklick feuert, das Mausrad zoomt die Sensorkamera (×1 bis ×8). Die Geschütze decken nur die linke Seite ab.
  - **Feuerleitstand**: Linksklick feuert Raketen. Rechtsklick öffnet das Radar, ein Klick ins Radarbild legt einen neuen Orbit fest.
  - **Zielen** (alle Waffenplätze): Jeder Platz schaut durch eine Sensorkamera, die links unter dem Rumpf hängt (beim Feuerleitstand die Sensorkugel unter der Nase). Das Flugzeug ist also nicht im Bild. Beim Wechsel an einen Waffenplatz schaltet das Spiel in die Ego-Ansicht, denn nur dort funktioniert der Zoom mit dem Mausrad. Das Bild ist bodenstabilisiert. Der Punkt unter dem Fadenkreuz bleibt dort, während das Gunship kreist, und die Maus verschiebt nur noch den Zielpunkt. Die Schüsse kommen aus den Rohren und treffen den anvisierten Punkt, der Fall der Granaten wird automatisch ausgeglichen. Bei eingeschaltetem Autopilot markiert ein grünes Quadrat den Orbit-Mittelpunkt.
- **Autopilot** (**H**, für Pilot und Feuerleitstand, ab 10 Blöcken Höhe): Das Gunship fliegt eine Linkskurve mit 44 Blöcken Radius um einen Punkt, mindestens 30 Blöcke über dem Boden. So zeigen die Geschütze ständig aufs Ziel und alle Spieler können an die Waffen. Verlässt der Pilot in der Luft das Cockpit, übernimmt der Autopilot automatisch.
- Beladen: Rechtsklick mit .50-BMG-Patronen (4 Gatling-Schuss pro Patrone, bis 1000), 40-mm-Granaten (bis 120), 105-mm-Granaten (bis 40) oder Raketen (bis 16). Ein Eisenblock repariert. Schleichen + leere Hand packt das Gunship samt Munition wieder ein.
- Wer in der Luft aussteigt, schwebt langsam zu Boden. Ohne Pilot und Autopilot gleitet das Gunship zu Boden. Zu langsam, zu hart aufgesetzt oder gegen eine Wand geflogen, stürzt es ab.

**Jagdbomber**
- Fliegt wie der Kampfjet, trägt aber statt Raketen und Bomben **4 Marschflugkörper** unter den Flügeln. Beladen: den Jet mit Marschflugkörpern rechtsklicken.
- **Eigenes Radar** mit 256 Blöcken Reichweite: Flugzeuge, Fahrzeuge, Spieler und Monster, dazu SAM-Stellungen, Raketenabwehr-Batterien und Radarstationen mit ihrem Wirkungsradius (bis 320 Blöcke). Unten rechts im HUD läuft ein Mini-Radar mit, die Nase zeigt nach oben.
- **Ziele markieren** (bis 4):
  - Mittelklick markiert, was unter dem Fadenkreuz liegt (bis 600 Blöcke): ein Fahrzeug oder Lebewesen, sonst den Boden.
  - **V** öffnet die Radarkarte mit Geländebild. Ein Linksklick markiert einen Kontakt, eine Stellung oder einen Punkt am Boden, ein Rechtsklick entfernt eine Markierung.
  - Markierte Ziele erscheinen als Rauten im Bild, mit Nummer und Entfernung.
- **Rechtsklick** feuert einen Marschflugkörper auf das nächste markierte Ziel. Auf der Radarkarte gibt es außerdem **Salve** (einer pro Ziel). Reichweite 24–640 Blöcke, Abschuss nur in der Luft.
- Der Flugkörper fällt kurz vom Pylon, zündet, fliegt im Tiefflug etwa 12 Blöcke über dem Gelände mit 60 Blöcken pro Sekunde und stürzt sich zum Schluss aufs Ziel. Fahrzeuge und Lebewesen verfolgt er im Flug. Eine Raketenabwehr-Batterie kann ihn abfangen.

**Flugzeugträger**
- Liegt als Struktur in Ozeanen vor Anker: etwa 96 Blöcke lang, mit Flugdeck, zwei Katapulten, Hangar, Brücke, Radar, einem geparkten Kampfjet und einer Kiste voller Nachschub.
- Mit dem Item **Flugzeugträger** kannst du selbst einen auf offenes Meer setzen.

**Verteidigung und Aufklärung**
- **Automatischer Geschützturm**: Mit 5,56-mm-Patronen beladen (bis 512). Er schießt auf Monster in 28 Blöcken Umkreis, auf Wunsch auch auf fremde Spieler. Rechtsklick schaltet den Modus um, Schleichen + Rechtsklick entlädt. Nur der Besitzer darf ihn bedienen.
- **SAM-Stellung** (Flugabwehr): Mit Flugabwehrraketen beladen (bis 8). Das Suchradar dreht sich, erfasst Flugzeuge bis 160 Blöcke und feuert ab 144 Blöcken. Die Rakete lenkt mit Vorhalt, hat einen Annäherungszünder und beschädigt keine Blöcke. Rechtsklick (Besitzer) schaltet den Modus um, Schleichen + Rechtsklick entlädt.
  - Modi: fremde Flugzeuge + fliegende Monster (Standard), nur fliegende Monster, alles in der Luft (auch eigene Flugzeuge), aus.
  - Ziele: Kampfjet, Jagdbomber, Gunship (mindestens 3 Blöcke über dem Boden), Spieler mit Elytren sowie Phantome, Ghasts, Lohen, Plagegeister, Wither und Enderdrache.
  - Vor dem Schuss braucht sie 1,5 Sekunden zum Aufschalten. Die Besatzung des Ziels hört dabei einen Warnton und sieht im HUD, aus welcher Richtung erfasst wird.
- **Täuschkörper (Flares, Taste B)**: Im Kampfjet, im Jagdbomber und im Gunship (Pilot und Feuerleitstand). Sie lenken anfliegende Flugabwehrraketen mit 65 % (Jets) bzw. 50 % (Gunship) Wahrscheinlichkeit ab, danach 5 Sekunden Nachladezeit. Fliegt eine Rakete auf dich zu, warnt das HUD mit „RAKETE“, Entfernung und einem schnellen Piepton.
- **Radarstation**: Rechtsklick öffnet einen Radarschirm mit 192 Blöcken Reichweite. Er zeigt Raketen, Flugzeuge, Fahrzeuge, Spieler und Monster mit Kurs, bei anfliegenden Raketen auch den berechneten Einschlagpunkt. Solange eine Rakete im Bereich ist, gibt die Station ein Redstone-Signal aus.
- **Spionagesatellit**: Wird wie eine ICBM aus dem Raketensilo oder dem ICBM-Startkomplex gestartet und fliegt senkrecht in den Orbit.
- **Satelliten-Terminal**: Funktioniert, sobald mindestens ein Satellit im Orbit ist. Es macht Aufklärungsbilder von jedem Ort bis 30000 Blöcke entfernt (128 oder 256 Blöcke breit), auch von Gebieten, die noch nie geladen waren. Ein Klick ins Bild wählt ein Ziel, das sich auf den Zielmarkierer übertragen lässt.

**Langstreckenraketen**
- **Raketen-Startrampe**: Mit einer Rakete in der Hand rechtsklicken, um sie zu laden. Schleichen + leere Hand entlädt sie.
- **Raketen-Kommandozentrale**: Konsole für die Zielkoordinaten. Sie steuert alle Startrampen im Umkreis von 16 Blöcken, einzeln oder als Salve.
- **Laser-Zielmarkierer**: Ziel anvisieren (bis 1024 Blöcke) und dann auf die Kommandozentrale übertragen.

| | Marschflugkörper | Ballistische Rakete |
|---|---|---|
| Sprengkraft | 7 | 9, dazu Nachexplosionen und Feuer |
| Reichweite | 48–1500 Blöcke | 64–4000 Blöcke |
| Geschwindigkeit | 20 Blöcke/s | 50 Blöcke/s |

Kurz vor dem Einschlag bekommen Spieler in der Nähe des Ziels eine Luftalarm-Warnung. Eine beladene Startrampe explodiert mit, wenn sie getroffen wird.

**Raketenabwehr-Batterie** (Iron-Dome-artig)
- Mit Abfangraketen beladen (bis 16 Stück). Danach arbeitet sie selbstständig.
- Fängt anfliegende Langstreckenraketen ab, deren Ziel im Umkreis von 100 Blöcken liegt, außerdem Artillerieraketen in der Nähe. Marschflugkörper vom Jagdbomber nimmt sie schon ab 160 Blöcken Entfernung ins Visier.
- Trefferchance pro Abfangrakete: Marschflugkörper 85 %, ballistisch 60 %, ICBM 30 %. Gegen schwere Raketen setzt sie mehrere Abfangraketen ein.

**Raketen-LKW (mobiler Werfer)**
- Fährt wie der Panzer und trägt 2 Marschflugkörper oder ballistische Raketen.
- Linksklick öffnet den Feuerleitstand. Zum Starten muss der LKW stehen, dann richtet er die Startschiene auf.

**Interkontinentalrakete mit Atomsprengkopf**
- Braucht den **ICBM-Startkomplex**: Er baut beim Platzieren eine 9×9-Startplattform und einen 26 Blöcke hohen Startturm mit Zugangsarmen.
- Reichweite 500–30000 Blöcke. Start nur mit Bestätigung und 10 Sekunden Countdown.
- Einschlag: Krater mit etwa 30 Blöcken Radius, Druckwelle bis 90 Blöcke, Brände, Pilzwolke und eine radioaktive Fallout-Wolke.

**Unterirdisches Raketensilo**
- Beim Platzieren gräbt es neben sich einen 5×5-Schacht, 23 Blöcke tief, mit Betonwänden, Lampen und einer Luke an der Oberfläche.
- Nimmt eine ICBM oder einen Spionagesatelliten auf. Gestartet wird über die Konsole (Rechtsklick auf das Silo) mit 10 Sekunden Countdown.
- Die Luke öffnet sich beim Countdown und schließt sich einige Sekunden nach dem Start wieder.

## Rezepte der Großwaffen

- **Abfangrakete** (×4): Stahl, Elektronik, Schwarzpulver
- **Raketenabwehr-Batterie**: Stahl, Beobachter, Elektronik, Komparator, 3 Eisenblöcke
- **Raketen-LKW**: Stahl, Startrampe, Elektronik, Schmelzofen, 3 Eisenblöcke
- **Atomsprengkopf**: Netherstern, 2 Netheritbarren, 2 Eisenblöcke, 4 TNT
- **Interkontinentalrakete**: Atomsprengkopf, 2 ballistische Raketen, Elektronik, Stahl
- **ICBM-Startkomplex**: 5 Eisenblöcke, Elektronik, 2 Startrampen, Kommandozentrale
- **Raketensilo**: 4 Obsidian, Elektronik, 2 Startrampen, Kommandozentrale, Eisenblock
- **Spionagesatellit**: 2 Tageslichtsensoren, Fernrohr, 2 Elektronik, Enderauge, ballistische Rakete
- **Satelliten-Terminal**: 3 Glasscheiben, 2 Elektronik, Enderauge, 2 Stahl, Diamant
- **Radarstation**: 4 Stahl, Blitzableiter, 2 Elektronik, Kompass, Eisenblock
- **Geschützturm**: 4 Stahl, Waffenlauf, 2 Elektronik, Beobachter, Eisenblock
- **Kampfjet**: Elektronik, 2 Stahl, Eisenblock, 2 Schmelzöfen, Waffenlauf
- **Fliegerbombe** (×2): Stahl, 2 TNT
- **Dampfkatapult** (×4): 2 Stahl, Kolben, 3 Eisenbarren
- **Flugzeugträger**: 2 Stahl, Radarstation, 2 Dampfkatapulte, Eichenboot, 3 Eisenblöcke
- **Gunship**: 2 Stahl, Radarstation, 2 Kampfjets, Eisenblock, 2 Waffenläufe, Kommandozentrale
- **Flugabwehrrakete** (×2): 3 Stahl, Elektronik, 2 Schwarzpulver, TNT
- **SAM-Stellung**: 2 Stahl, Radarstation, 2 Elektronik, Kolben, 3 Eisenblöcke
- **Jagdbomber**: 3 Elektronik, Radarstation, 2 Stahl, Kampfjet
- **40-mm-Granate** (×4): 3 Stahl, Schwarzpulver, Kupferbarren
- **105-mm-Granate** (×2): 6 Stahl, TNT, Schwarzpulver, Kupferbarren

## Voraussetzungen

- Minecraft Java 26.3
- Fabric Loader ≥ 0.20.1
- Fabric API
- Java 25

## Bauen

```bash
./gradlew build
```

Die fertige Mod liegt danach in `build/libs/`.

Die Texturen und JSON-Ressourcen werden mit Skripten erzeugt:

```bash
python3 tools/gen_textures.py
python3 tools/gen_resources.py
```

## Lizenz

MIT, siehe [LICENSE](LICENSE).
