# Military Arsenal

Fabric-Mod für **Minecraft Java 26.3** mit militärischen Waffen, Fahrzeugen und Raketensystemen. Alles ist craftbar und halbwegs balanced.

![Bunker nach einem Raketenangriff](docs/raketen-treffer.jpg)

## Inhalt

**Handfeuerwaffen**: Pistole, Maschinenpistole, Sturmgewehr, Schrotflinte, Scharfschützengewehr (.50).
Die Waffen werden über Magazine nachgeladen (Pistole, MP, STANAG, Scharfschütze). Munition gibt es in 9 mm, 5,56 mm, .50 BMG und Kaliber 12.

**Schwere Waffen**
- Raketenwerfer (Panzerfaust)
- Lenkwaffensystem mit Lenkflugkörpern
- Handgranaten
- Artillerie-Funkgerät: ruft Raketenartillerie auf ein Ziel

**Fahrzeuge**: ein fahrbarer Kampfpanzer mit 120-mm-Kanone.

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
- Fängt anfliegende Langstreckenraketen ab, deren Ziel im Umkreis von 100 Blöcken liegt, außerdem Artillerieraketen in der Nähe.
- Trefferchance pro Abfangrakete: Marschflugkörper 85 %, ballistisch 60 %, ICBM 30 %. Gegen schwere Raketen setzt sie mehrere Abfangraketen ein.

**Raketen-LKW (mobiler Werfer)**
- Fährt wie der Panzer und trägt 2 Marschflugkörper oder ballistische Raketen.
- Linksklick öffnet den Feuerleitstand. Zum Starten muss der LKW stehen, dann richtet er die Startschiene auf.

**Interkontinentalrakete mit Atomsprengkopf**
- Braucht den **ICBM-Startkomplex**: Er baut beim Platzieren eine 9×9-Startplattform und einen 26 Blöcke hohen Startturm mit Zugangsarmen.
- Reichweite 500–30000 Blöcke. Start nur mit Bestätigung und 10 Sekunden Countdown.
- Einschlag: Krater mit etwa 30 Blöcken Radius, Druckwelle bis 90 Blöcke, Brände, Pilzwolke und eine radioaktive Fallout-Wolke.

## Rezepte der Großwaffen

- **Abfangrakete** (×4): Stahl, Elektronik, Schwarzpulver
- **Raketenabwehr-Batterie**: Stahl, Beobachter, Elektronik, Komparator, 3 Eisenblöcke
- **Raketen-LKW**: Stahl, Startrampe, Elektronik, Schmelzofen, 3 Eisenblöcke
- **Atomsprengkopf**: Netherstern, 2 Netheritbarren, 2 Eisenblöcke, 4 TNT
- **Interkontinentalrakete**: Atomsprengkopf, 2 ballistische Raketen, Elektronik, Stahl
- **ICBM-Startkomplex**: 5 Eisenblöcke, Elektronik, 2 Startrampen, Kommandozentrale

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
