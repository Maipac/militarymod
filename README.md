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

**Schutzausrüstung**
- **Gefechtshelm** (Kopf, 2 Rüstungspunkte): 15 % weniger Schaden durch Kugeln, und Treffer am Kopf bringen keinen Bonusschaden mehr. Rezept: 5 Stahlbarren, 1 Leder.
- **Kevlarweste** (Brust, 5 Rüstungspunkte): 30 % weniger Schaden durch Kugeln. Rezept: 6 Fäden, 2 Stahlbarren.
- Zusammen nehmen Helm und Weste 45 % aus jeder Kugel, die normalen Rüstungspunkte kommen noch dazu. Gegen Explosionen und die Bordkanonen (A-10) helfen nur die Rüstungspunkte. Repariert wird mit Stahlbarren.
- **Nachtsichtgerät** (Kopf): **I** (änderbar unter Steuerung) schaltet die Nachtsicht an und aus, das Bild wird grün. Rezept: 2 Leder, 1 Stahlbarren, 2 Glasscheiben, 1 Militärelektronik.
- **Helm mit Nachtsichtgerät**: Gefechtshelm und Nachtsichtgerät zusammen in die Werkbank legen. Abnutzung und Verzauberungen des Helms bleiben erhalten.
- Alle Teile gibt es auch am Nachschub-Terminal (Helm 150, Weste 250, Nachtsichtgerät 200 Credits).

**Fahrzeuge**
- Fahrbarer Kampfpanzer mit 120-mm-Kanone.
- **Jagdpanzer**: der zweite Panzertyp, siehe Konvoi-Fahrzeuge.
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

**Kampfhubschrauber**
- Zweisitziger Angriffshubschrauber mit Tandem-Cockpit (Bordschütze vorn, Pilot hinten). Rechtsklick auf ebenen Boden stellt ihn ab, Rechtsklick steigt ein (der Pilotensitz ist zuerst dran), **G** wechselt zum anderen Platz, Schleichen steigt aus.
  - **Pilot**: Die Maus dreht den Hubschrauber, **W/S** fliegen vor und zurück, **A/D** gleiten seitwärts, **Leertaste** steigt, **Strg** (Sprinten) sinkt. Ohne Eingabe schwebt er auf der Stelle. Der Rotor braucht ein paar Sekunden zum Hochdrehen, dann hebt er senkrecht ab. Höchstgeschwindigkeit etwa 80 km/h, der Rumpf neigt sich in Flugrichtung und legt sich in die Kurve.
  - **Waffen** (beide Plätze): Linksklick feuert die **.50-BMG-Bordkanone** unter der Nase (Patronen aus dem Inventar, halten für Dauerfeuer). Rechtsklick feuert die **Raketenbehälter** (16 Raketen, die beiden Behälter feuern abwechselnd) oder, nach **V**, eine **Lenkrakete** (4 Stück): Sie sucht sich das Lebewesen im Fadenkreuz (7°-Kegel, 24 bis 220 Blöcke, freie Sicht) und fliegt ihm hinterher, ohne Ziel fliegt sie geradeaus. Die Waffen schwenken mit dem Blick, aber nur begrenzt: der Pilot 32°, der Bordschütze 100° zur Seite, beide 12° nach oben und 70° nach unten.
  - **Bordschütze**: Zoom-Sicht mit dem Mausrad (×1 bis ×8) in der Ego-Ansicht, mit Sensor-Rahmen und Entfernungsanzeige. Setzt sich der Pilot auf den Schützenplatz (**G**), übernimmt ein **Schwebemodus**: Der Hubschrauber hält seine Position, du kannst also auch allein fliegen und schießen.
  - **Täuschkörper** (**B**, beide Plätze): lenken anfliegende Flugabwehrraketen mit 60 % Wahrscheinlichkeit ab, danach 5 Sekunden Nachladezeit.
- Beladen: Rechtsklick mit Raketen (bis 16) oder Lenkraketen (bis 4). Ein Eisenblock repariert 25 Punkte der Panzerung. Schleichen + leere Hand packt den Hubschrauber samt Munition wieder ein (nur wenn niemand drinsitzt und er mindestens halb heil ist).
- Gefahren: Gegen eine Wand geflogen oder mit dem Rumpf über einen Block tief im Wasser stürzt er ab. Wer in der Luft aussteigt, schwebt langsam zu Boden. Ohne Besatzung läuft der Rotor aus, der Hubschrauber sinkt in Autorotation. Kugeln richten nur 60 % Schaden an (das Gunship steckt sie besser weg, 30 %), die Besatzung ist wie in den anderen Fahrzeugen geschützt.
- Er zählt für SAM-Stellungen, Radarstationen und die Luftabwehr der Schiffe als Flugzeug (mindestens 3 Blöcke über dem Boden). Die Besatzung hört die Raketenwarnung.
- **Flugzeugträger**: Der Hangar nimmt auch Hubschrauber. Rechtsklick auf den Träger mit dem Hubschrauber in der Hand lädt ihn ein (mit Raketen und Lenkraketen, die bleiben erhalten), **V** wählt ihn aus, Linksklick lässt ihn senkrecht vom Deck starten. Zum Landen schwebst du langsam (höchstens 36 km/h relativ zum Träger) und niedrig (höchstens 3 Blöcke) über das Deck, dann holt dich das Fangseil wie beim Jet.

**Flugzeugträger**
- Liegt als Struktur in Ozeanen vor Anker: etwa 96 Blöcke lang, mit Flugdeck, zwei Katapulten, Hangar, Brücke, Radar, einem geparkten Kampfjet und einer Kiste voller Nachschub.
- Mit dem Item **Flugzeugträger** kannst du selbst einen auf offenes Meer setzen.

**Militärwelt (eigener Welttyp)**

![Großstadt in der Militärwelt](docs/militaerwelt.jpg)

- Beim Erstellen einer neuen Welt unter **Welt → Welttyp** die **Militärwelt** wählen (Einzelspieler). Welten anderer Typen ändern sich dadurch nicht.
- Eine flache, **endlose** Welt auf Höhe 63, die wie ein großes Land aussieht: Alle 768 Blöcke liegt eine Zelle mit einer **Großstadt** (464 × 464, Wolkenkratzer), **Stadt** (320 × 320), **Kleinstadt** (192 × 192), **Militärbasis** oder offenem Land mit Feldern und Höfen. **Autobahnen** verbinden die Gegenden (über schmales Wasser als Brücken), auf dem Land stehen Tankstellen. Irgendwo liegt ein **großes Meer** (etwa 2 000 Blöcke breit), dazu Wälder, Schnee und Wüste.
- Jede Region hat ihren Stil: **amerikanisch** (Hochhäuser, gerades Raster, Vorstadthäuser mit Auto) oder **europäisch** (Altstadthäuser, Marktplatz, Kirche, Fernsehturm). Rund um den Startpunkt liegen immer eine Großstadt, eine Basis und besetzte Städte.
- **Begehbar** sind nur manche Gebäude (Holz-Türen statt Eisentüren): Wohnungen, Büros, Krankenhaus, Polizei, Rathaus, Supermarkt, Lagerhallen, mit Treppen oder Leitern und Kisten.
- **Besetzte Städte** (etwa ein Drittel): Soldaten, Scharfschützen auf den Dächern, Kontrollposten, Panzer, Geschütztürme und Luftabwehr. **Befreien:** Die Verteidiger rund um den Kommandoposten (Fahne in der Stadtmitte) ausschalten und dort etwa 10 Sekunden bleiben. Dann wechselt die Fahne auf deine Teamfarbe, die restliche Besatzung läuft über oder verschwindet, und es gibt Erfahrung. Das bleibt gespeichert.
- **Zivilisten**: In den Städten sind Menschen unterwegs (16 Aussehen), in der Großstadt bis zu 36, in der Stadt 24, in der Kleinstadt 14, nachts und in besetzten Städten nur wenige. Auf den Feldwegen gibt es tagsüber Bauern. **Rechtsklick** mit leerer Hand: Sie erzählen etwas, auch wo die nächste besetzte Stadt liegt. Vor Schüssen, Explosionen, Monstern und zielenden Soldaten laufen sie weg, nach einer Befreiung jubeln sie. Soldaten und Geschütztürme greifen sie nicht an, Minen reagieren aber auch auf sie. Abschalten: `/gamerule militarymod:civilians false`. Die früheren Dorfbewohner entstehen in neu erzeugten Städten nicht mehr.
- `/arsenal city` zeigt die nächsten Städte mit Entfernung, Richtung und Koordinaten, `/arsenal city occupied` nur die besetzten.

![Flughafen, Luftwaffenstützpunkt, Hafen, Marinebasis und Inseln](docs/militaerwelt-orte.jpg)

- **Flughafen:** Terminal mit Check-in, Gepäckband und Café, drei begehbare Verkehrsflugzeuge, Tower, Frachthalle mit C-130, Parkplatz und Reisende.
- **Luftwaffenstützpunkt:** getarnte Flugzeugbunker mit bemannten Jets und Warthogs, Halle für Tarnkappenbomber, schwerer Bomber, C-130, Hubschrauber, Tower, Bombenbunker, Langstreckenradar, Luftabwehr und Minen.
- **Hafen:** Kai mit Containerkränen, ein begehbares Frachtschiff, Lagerhallen, Stege mit Schnellbooten, Mole mit Leuchtturm.
- **Marinebasis:** Flugzeugträger, Zerstörer, Raketenkreuzer, U-Boot im Bunker und U-Jagd-Boot an den Piers, dahinter Kasernen, Hubschrauber und Luftabwehr.
- **Inseln:** Palmeninsel mit Hütten, Wrack und vergrabenem Schatz, Leuchtturminsel, Inselfestung oder Insel mit Flugfeld. An jeder liegt ein Boot.
- Stützpunkte, Marinebasen und Militärinseln gehören je einem Team (in `/arsenal places` in Klammern). Wer nicht dazugehört, wird dort beschossen.
- `/arsenal places` zeigt den nächsten Ort jeder Art, `/arsenal places airport|airbase|harbor|navy|island` die vier nächsten einer Art. Klick auf die Zeile trägt den Teleport-Befehl in den Chat ein.
- **Schon gespielte Welten:** Die neuen Orte entstehen nur dort, wo noch nie jemand war. Beim ersten Öffnen merkt sich die Mod die erkundeten Gegenden (`militarymod_explored.json` im Weltordner), dort bleibt alles wie bisher: nichts wird abgeschnitten, und Städte bleiben besetzt oder frei wie vorher. Erst in neuen Gegenden ist von jeder Stadtgröße etwa ein Drittel besetzt (früher: alle Kleinstädte, keine Großstadt).

![Feindliche Hochburg](docs/hochburg.jpg)

**Feindliche Hochburgen (Endgegner)**

- In der Militärwelt stehen weit verstreut schwer bewachte **Hochburgen** der Roten: eine liegt 1 bis 5 Kilometer vom Start, weitere etwa alle 3 Kilometer. `/arsenal hochburg` zeigt die nächsten, auf der Herrschaftskarte (**M**) haben sie eine **Krone**.
- Rund 116 × 116 Blöcke: dicke, 8 Blöcke hohe Mauer mit Tor und sechs Wachtürmen, außen ein Minenfeld (die Zufahrt ist frei), im Hof zwei Panzer, Kaserne, Lazarett, Funkraum und Kantine, dazu SAM-Stellungen, C-RAM, Geschütznester und Langstreckenradar. In der Mitte der **Bergfried** mit Kriegsraum, Offiziersetage und Tresor.
- Im Kriegsraum wartet der **General** (400 Leben, Lebensbalken oben am Bildschirm). Er ruft **Granatsalven**, ab zwei Dritteln Leben einen **Feuerschlag** (raus aus dem Flammenring!) und zweimal **Verstärkung**. Unter einem Drittel wird er schneller und härter. Explosionen wirken auf ihn nur schwach, und kein Treffer zieht mehr als 30 Leben ab. Lässt man ihn 30 Sekunden in Ruhe, erholt er sich. Der Sanitäter, den er ruft, flickt ihn wieder zusammen: den zuerst ausschalten.
- **Belohnung:** Generalsorden, Railgun mit 12 Geschossen, 10 Diamanten, Netheritschrott, goldene Äpfel, Spezialtrupp-Funk, ein Elitesoldat, 3000 Credits und Erfahrung. Dazu vier Kisten im **Tresor** hinter dem Schreibtisch.
- **Einnehmen** geht erst, wenn der General besiegt ist: dann die Wachen am Kommandoposten im Kriegsraum ausschalten und dort bleiben. Die Hochburg zahlt 800 Credits pro Tag.
- **Schon gespielte Welten:** Hochburgen entstehen nur in Gegenden, in denen noch nie jemand war. In deiner alten Welt musst du also ins Unbekannte reisen.

**Herrschaftskarte (Taste M)**

Die Taste **M** (änderbar unter Steuerung) öffnet in der Oberwelt eine Karte der weiten Umgebung (rund 4 600 Blöcke in jede Richtung).

- Sie zeigt Städte, Militärbasen, Luftwaffen- und Marinestützpunkte, Flughäfen, Häfen, Inseln und Außenposten **in der Farbe des Teams, dem sie gehören**. Was deinem Team gehört, hat einen weißen Rahmen, neutrale Orte sind grau. Links zählt die Liste, was dein Team in diesem Gebiet hält und wie viel davon selbst erobert ist.
- Deine **Einheiten** (Taste J) stehen mit Standort, Stützpunkt (Fähnchen) und Ziel (gepunktete Linie) auf der Karte. Ort anklicken und Einheit wählen: *einnehmen* bzw. *verteidigen* schickt sie hin, *Hier stationieren* macht einen eigenen Ort zu ihrem Stützpunkt.
- Ziehen verschiebt die Karte, das Mausrad zoomt, ein Klick zeigt Art, Besitzer, Entfernung und Koordinaten.
- Außerhalb der Militärwelt gibt es kein Geländebild und keine Städte, nur Außenposten und Militärbasen.

**Orte einnehmen**
- **Basen, Stützpunkte und Außenposten** (fremde): Die Besatzung (Soldaten und Panzer) rund um den Kommandoposten ausschalten und dort etwa 10 Sekunden bleiben. Bei Militärbasen ist das der Exerzierplatz. Danach gehören Ort, Fußsoldaten, Fahrzeuge, Geschütze, Minen und Fahnen deinem Team.
- **Neutrale Orte** (freie Städte, Flughäfen, Häfen, Inseln): Es muss zusätzlich ein eigener Soldat am Kommandoposten stehen.
- **Besetzte Städte** befreist du wie bisher.
- Deine Einheiten können einen Ort auch allein einnehmen: auf der Karte *einnehmen*, oder *Ziel stürmen* auf eine fremde Basis oder einen Außenposten. Sie gehen zum Kommandoposten und spüren die restliche Besatzung auf. Gegen Panzer brauchst du eigene Panzer oder viele Soldaten.
- **Unterwegs:** Fußsoldaten marschieren auch weite Strecken. Vor Mauern und Gebäuden bleiben sie nicht stehen, sondern suchen den Weg außen herum (auch durch Holztüren). Nur wenn es gar keinen gibt, klettern sie beim Marschieren drüber. Fahrzeuge mit Soldaten am Steuer **fahren Bäume um** (nur natürlich gewachsene). Abschalten: `/gamerule militarymod:units_fell_trees false`. Kommen sie beim Angriff nicht durch, steigt die Besatzung aus und geht zu Fuß weiter.
- Was du hältst, holt sich die Gegenseite (noch) nicht zurück.

**Startausrüstung**
- Wer eine Welt zum ersten Mal im **Überlebens- oder Abenteuermodus** spielt, kommt in ein Team (Militärwelt: Blau, sonst Rot; ein schon gewähltes Team bleibt), die Teamkasse bekommt **500 Credits**, und im Inventar liegen: eine geladene Pistole mit 2 vollen Magazinen und 48 Schuss 9 mm, ein Eisenschwert, 2 Handgranaten, 16 Brote, ein Nachschub-Terminal zum Einkaufen und ein Team-Abzeichen.
- Jeder Spieler bekommt das einmal pro Welt (auch in bestehenden Welten), nach dem Tod nicht erneut. Abschalten: `/gamerule militarymod:starter_kit false`.

**Steuern, Nachschub-Terminal und Beute**
- Jeder **selbst eingenommene** Ort zahlt deinem Team einmal pro Minecraft-Tag (20 Minuten) Credits: Großstadt 400, Stadt 200, Kleinstadt 100, Militärbasis, Luftwaffen- und Marinestützpunkt 300, Festung, Flughafen und Hafen 250, Insel 150, Außenposten 100, Hochburg 800. Spieler ohne Team nutzen das Standardteam der Militärwelt.
- Bei jeder neuen Einnahme stellt sich am Kommandoposten ein **Nachschub-Terminal** auf. Du kannst es auch selbst bauen (4 Eisenbarren, 1 Glasscheibe, 1 Redstone, 3 Bretter). Rechtsklick öffnet den Laden: Munition, Bomben, Material, Waffen, Soldaten, Fahrzeuge, Luftwaffe, Marine, Stellungen und Strategisches, einzeln oder fünffach. Im Kreativmodus ist alles gratis.
- **Beute:** Besiegte feindliche Soldaten, Panzer und Fahrzeuge lassen Munition fallen und bringen Credits (Soldaten 10 bis 30, Fahrzeuge 75, Panzer 150).
- `/arsenal money` zeigt Guthaben und Einnahmen, `/arsenal money add <Credits>` (nur mit Spielleiter-Rechten) ändert das Guthaben.

**Wiederaufbau**
- Städte, Basen, Außenposten, Häfen, Flughäfen, Inseln, die Träger der Weltgenerierung und die Autobahnen der Militärwelt **bauen sich wieder auf**. Wurde dort zwei Minuten lang nicht gekämpft (in etwa 40 Blöcken Umkreis), wachsen die zerstörten Blöcke von unten nach oben nach, auch nach einem Atombombenkrater. Brände aus dem Kampf werden dabei gelöscht.
- Zurück kommt nur, was **im Kampf** kaputtging (Explosionen, Feuer, Waffen der Mod). Was du selbst abbaust, bleibt weg, und wo du selbst etwas hinbaust, gehört der Platz dir. Freies Land außerhalb der Orte bleibt, wie es ist.
- Geschütze und Minen eines eingenommenen Orts gehören nach dem Wiederaufbau dem neuen Besitzer. Kisten kommen leer zurück (ihr Inhalt fällt beim Zerstören heraus), und was wiederaufgebaut wird, lässt keine Blöcke als Items fallen. Soldaten und Fahrzeuge kommen nicht zurück.
- Schäden, die schon vor diesem Update da waren, bleiben.
- Spielregeln: `militarymod:repair_places` (aus: nichts wird repariert), `militarymod:repair_delay_seconds` (Ruhezeit, Standard 120). `/arsenal repair` (Spielleiter) baut sofort alles Geladene wieder auf.

**Feindliche Außenposten**
- Liegen als Struktur an Land (Ebenen, Wälder, Taiga, Savanne, Wüste, Hügel), nur auf trockenem, ziemlich ebenem Gelände, selten und nie in der Nähe von Dörfern.
- Jeder Außenposten gehört einem zufälligen Team, dessen Farbe an Fahne und Torpfeilern zu sehen ist: Mauerring mit Zinnen und Tor, Wachturm, Geschützturm-Nest, Hütte mit Vorratskiste, Lagerfeuer, Munitionslager und rundherum ein Minenfeld. Die Gasse vor dem Tor ist frei von Minen.
- Die Besatzung (Scharfschütze auf dem Turm, zwei bis drei Schützen, ein MG-Schütze, manchmal ein Sanitäter) greift jeden Spieler an, der nicht im selben Team ist, auch Spieler ohne Team. Wer im Team des Außenpostens ist, wird von Soldaten, Geschützturm und Minen in Ruhe gelassen.
- Der **Geschützturm** ist mit 192 Schuss geladen und schießt auf alle Fremden. Er gehört keinem Spieler: Jeder darf ihn bedienen, also umschalten (Rechtsklick), entladen (Schleichen + Rechtsklick) oder abbauen.
- Die Minen tragen die Farbe des Außenpostens und lassen sich wie alle Minen entschärfen (Schleichen + leere Hand, mit 20 % Risiko für Fremde).
- Die **Kiste** in der Hütte enthält Munition, Magazine, Granaten, Minen, Sprengstoff, Waffen, Soldaten und Verpflegung.

**Riesige Militärbasis**
- Eine sehr seltene, riesige Struktur an Land, die sich die Plätze mit den Außenposten teilt (sie erscheint also nie auf einem Außenposten). Nur in Ebenen, Wäldern, Taiga, Savanne, Wüste und Mesa, nie am Wasser und nie nahe Dörfern. Das Gelände darf etwas hügelig sein, die Basis planiert den Boden selbst. Finden mit `/locate structure militarymod:military_base`.
- Etwa 233 × 151 Blöcke, gehört einem zufälligen Team (Farbe an Tor, Bannern, Hangar-Sturz und Betten). Rundherum Mauer mit Zaun und **zehn Wachtürmen** (Scharfschützen), ein Tor im Norden und zwei Öffnungen an den Rollfeld-Enden. Im Süden liegt das **Rollfeld** (225 Blöcke lang, 25 breit, mit Mittellinie, Randlichtern, Schwellen- und Aufsetzmarkierungen), daneben ein 19 Blöcke breites Rollband mit Haltelinie, dahinter **drei große Hangars** (35 Blöcke tief, Giebeldach, Lampen im Boden, Werkstatt an der Rückwand) und dazwischen der **Kontrollturm** mit Radar. Im Norden: vier **Kasernen** mit echten Betten, Kantine, Lazarett, Hauptquartier, Funkstelle mit Radar, Fuhrpark mit Carports, Exerzierplatz mit Fahnenmasten, Munitionsdepot und Tanklager. Zur Abwehr gibt es sieben SAM-Stellungen, zwei Raketenabwehr-Batterien, sieben C-RAM und acht Geschützturm-Nester. Außen herum liegt ein Minenfeld, nur die Gasse vor dem Tor und die Rollfeld-Enden sind frei. Ein Befehl `/arsenal base [red|blue|green|yellow]` (Operator) baut sie dir direkt vor die Nase, `/arsenal alarm` löst den Alarm aus.
- **Flugzeuge mit viel Platz**: Hangar 1 drei Jagdjets und zwei F-22 Raptor (12 Blöcke pro Stand), Hangar 2 vier A-10 Warthog (16 Blöcke pro Stand), Hangar 3 zwei schwere Bomber (42 Blöcke pro Stand, die Spannweite von 37 passt entspannt). Auf zwei Landeplätzen am West- und am Ostende stehen vier Kampfhubschrauber und zwei Jagdbomber. Alle sind bewaffnet und lassen sich klauen: Der Spieler rollt mit **S** im Stand langsam rückwärts aus dem Hangar, dreht auf dem Rollband und startet auf dem Rollfeld.
- **Alarmpiloten**: Sechs Jets (zwei Jagdjets und die zwei F-22 Raptor aus Hangar 1 sowie die zwei A-10 aus Hangar 2 neben dem Tower) haben einen Piloten im Cockpit. Kommt ein Feind (auch ein Spieler ohne Team) näher als etwa 190 Blöcke, **rollen sie nacheinander aus dem Hangar, reihen sich am Rollfeld ein und starten**, bekämpfen ihn, landen danach wieder (bevorzugt vom Tower her), rollen zum Hangar und **parken rückwärts wieder ein**. Die Piloten fliegen nur, solange die Gegend um die Basis geladen ist.
- **Panzer und Fahrzeuge**: Sechs Panzer drehen den Turm selbst, zielen mit Vorhalt auf alle Fremden (auch Spieler ohne Team) und feuern alle fünf Sekunden; im Fuhrpark stehen außerdem Mannschaftstransporter, Jeeps, Flugabwehr-LKW, Haubitze, Raketenabwehr und Kommandofahrzeug. Sobald ein Spieler einsteigt, gehört das Fahrzeug ihm.
- Die Besatzung besteht aus etwa 55 Soldaten (Scharfschützen auf den Türmen, Schützen, MG-Schützen, Sanitäter). Wer im Team der Basis ist, wird von Soldaten, Panzern, SAM-Stellungen, Geschützturm-Nestern und Minen in Ruhe gelassen.
- Kisten (je eine pro Hangar, zwei im Hauptquartier, Kantine, Munitionsdepot) enthalten Munition für alles von der Pistole bis zum Panzer, Bomben, Raketen, Flugabwehrraketen, Sprengstoff, Waffen, Soldaten und Verpflegung.

**Feindliche Patrouillen**
- Alle 7 bis 15 Minuten (die erste nach 3 bis 6 Minuten) taucht in der Nähe eines zufälligen Spielers eine Patrouille auf, 58 bis 86 Blöcke entfernt auf offenem Gelände an der Oberfläche. Sie marschiert eine Route von etwa 5 Wegpunkten ab, die an dir vorbeiführt, und dann wieder zurück. Pro Spieler gibt es nur eine Patrouille auf einmal (nie näher als 160 Blöcke zueinander), pro Welt höchstens 14 Patrouillen-Soldaten. Wenn kein Spieler mehr im Umkreis von 144 Blöcken ist, verschwindet sie.
- Jede Patrouille kämpft für ein Team, das nicht deins ist (ohne eigenes Team: irgendeins). Sie greift jeden Spieler an, der nicht in ihrem Team ist, außerdem Monster und Soldaten anderer Teams.
- **Fußtrupp** (meistens): drei bis sechs Soldaten, zwei Schützen und ein MG-Schütze, dazu manchmal ein Sanitäter, ein Scharfschütze oder ein dritter Schütze. Sie laufen zusammen und bleiben an den Wegpunkten kurz gemeinsam stehen.
- **Jeep-Patrouille** (selten): ein Aufklärungsjeep mit Schütze und MG-Schütze, der die Route selbst fährt. **Schützenpanzer-Patrouille** (sehr selten): ein APC mit vier Soldaten (Kugeln richten kaum etwas aus, eine Panzerfaust dagegen schon). Wird ein Feind gesichtet, hält das Fahrzeug an und dreht sich zu ihm, die Soldaten schießen aus dem Fahrzeug. Bleibt es stecken, setzt es erst zurück und probiert es noch einmal oder mit dem nächsten Wegpunkt, danach parkt es und die Soldaten steigen aus und patrouillieren zu Fuß weiter. Wird es zerstört, steigen die Überlebenden der Explosion aus und laufen zu Fuß weiter. Solange Feinde darin sitzen, kann niemand außer ihrem Team einsteigen. Ist die Besatzung erledigt, gehört das Fahrzeug demjenigen, der als Erster einsteigt oder es einpackt.
- Wer einen Soldaten der Patrouille erledigt, bekommt ein paar 5,56-mm-Patronen.
- Abschalten mit `/gamerule militarymod:enemy_patrols false`. Zum Ausprobieren ruft `/arsenal patrol [foot|jeep|apc]` (nur mit Operator-Rechten) sofort eine Patrouille 35 bis 50 Blöcke entfernt, egal was die Spielregel sagt.

**Verteidigung und Aufklärung**
- **Automatischer Geschützturm**: Mit 5,56-mm-Patronen beladen (bis 512). Er schießt auf Monster in 28 Blöcken Umkreis, auf Wunsch auch auf fremde Spieler. Rechtsklick schaltet den Modus um, Schleichen + Rechtsklick entlädt. Nur der Besitzer darf ihn bedienen.
- **SAM-Stellung** (Flugabwehr): Mit Flugabwehrraketen beladen (bis 8). Das Suchradar dreht sich, erfasst Flugzeuge bis 160 Blöcke und feuert ab 144 Blöcken. Die Rakete lenkt mit Vorhalt, hat einen Annäherungszünder und beschädigt keine Blöcke. Rechtsklick (Besitzer) schaltet den Modus um, Schleichen + Rechtsklick entlädt.
  - Modi: fremde Flugzeuge + fliegende Monster (Standard), nur fliegende Monster, alles in der Luft (auch eigene Flugzeuge), aus.
  - Ziele: Kampfjet, Jagdbomber, Gunship, Kampfhubschrauber (mindestens 3 Blöcke über dem Boden), Spieler mit Elytren sowie Phantome, Ghasts, Lohen, Plagegeister, Wither und Enderdrache.
  - Vor dem Schuss braucht sie 1,5 Sekunden zum Aufschalten. Die Besatzung des Ziels hört dabei einen Warnton und sieht im HUD, aus welcher Richtung erfasst wird.
- **Täuschkörper (Flares, Taste B)**: Im Kampfjet, im Jagdbomber, im Gunship (Pilot und Feuerleitstand) und im Kampfhubschrauber (beide Plätze). Sie lenken anfliegende Flugabwehrraketen mit 65 % (Jets), 60 % (Hubschrauber) bzw. 50 % (Gunship) Wahrscheinlichkeit ab, danach 5 Sekunden Nachladezeit. Fliegt eine Rakete auf dich zu, warnt das HUD mit „RAKETE“, Entfernung und einem schnellen Piepton.
- **Radarstation**: Rechtsklick öffnet einen Radarschirm mit 192 Blöcken Reichweite. Er zeigt Raketen, Flugzeuge, Fahrzeuge, Spieler und Monster mit Kurs, bei anfliegenden Raketen auch den berechneten Einschlagpunkt. Solange eine Rakete im Bereich ist, gibt die Station ein Redstone-Signal aus.
- **Langstreckenradar** (Turm mit großer, sich drehender Radarschüssel, zwei Blöcke hoch, die Schüssel ragt darüber hinaus): Rechtsklick öffnet einen Radarschirm mit **768 Blöcken** Reichweite. Flugzeuge, Hubschrauber und Raketen sieht er schon aus dieser Entfernung, alles andere (Fahrzeuge, Schiffe, Spieler, Monster) nur bis 192 Blöcke wie die Radarstation. Wie bei jedem Radar gilt: Er sieht nur, was geladen ist (Flugzeuge in der Nähe von Spielern, Chunks mit Spawn oder `/forceload`). Kleine Radarsignatur schrumpft die Reichweite (Spionageflugzeug nur 192 Blöcke), den Tarnkappenbomber sieht er nie. Auf dem Schirm lässt sich wie bei der Radarstation ein Kontakt oder Punkt anklicken und auf den **Zielspeicher** übertragen, die Ringe sind beschriftet.
  - **Frühwarnung**: Taucht ein fremdes Flugzeug oder eine Rakete im Bereich auf, meldet der Turm die erste Sichtung (Entfernung, Himmelsrichtung, Höhe) per Action-Bar und Ton an den Besitzer, sein Team und alle, die höchstens 64 Blöcke entfernt stehen. Die Schüssel dreht sich dann doppelt so schnell. Solange so ein Kontakt im Bereich ist, gibt der Turm **Redstone-Signal 15** ab, ein **Komparator** liest die Nähe des nächsten Kontakts (1 am Rand, 15 direkt darüber).
  - **Eigene Flugzeuge** (Besitzer und sein Team, Maschinen mit ihm als Besatzung) lösen keinen Alarm aus. Ein **Team-Abzeichen** gibt dem Turm ein festes Team wie bei den Abwehrtürmen, auch auf dem oberen Teil des Turms. Radarwarner (Kampfjet, Spionageflugzeug) sehen ihn als Radarquelle mit 768 Blöcken Radius.
- **Spionagesatellit**: Wird wie eine ICBM aus dem Raketensilo oder dem ICBM-Startkomplex gestartet und fliegt senkrecht in den Orbit.
- **Satelliten-Terminal**: Funktioniert, sobald mindestens ein Satellit im Orbit ist. Es macht Aufklärungsbilder von jedem Ort bis 30000 Blöcke entfernt (128 oder 256 Blöcke breit), auch von Gebieten, die noch nie geladen waren. Ein Klick ins Bild wählt ein Ziel, das sich auf den **Zielspeicher** übertragen lässt. Der Knopf **Orbitalwaffen** öffnet die Liste aller Satelliten im Orbit.

**Weltraum: Kampfsatelliten und Anti-Satelliten-Raketen**
- **Satelliten haben einen Besitzer.** Wer mit einem Team startet, dem gehört der Satellit: Nur sein Team nutzt ihn (Aufklärungsbilder, Waffen). Satelliten von Spielern ohne Team gehören allen. Satelliten aus Welten von vor diesem Update zählen als freie Aufklärer. Die Liste im Satelliten-Terminal zeigt alle Satelliten mit Art, Besitzer und Zustand.
- **Kampfsatellit** (Trägerrakete): Kommt wie der Spionagesatellit in Silo oder ICBM-Startkomplex und braucht kein Ziel. Im Orbit hat er zwei Waffen, die vom Satelliten-Terminal aus auf das Ziel vom **Zielspeicher** feuern (Ziel im Satellitenbild wählen, auf den Zielspeicher übertragen, **Orbitalwaffen**, Satellit und Waffe wählen, zur Sicherheit **zweimal klicken**). Nur in der Oberwelt.
  - **Orbital-Laser**: 5 Sekunden Aufladung: Ein Ring und ein feiner Strahl markieren das Ziel, alle in der Nähe bekommen Alarm und Countdown. Dann steht 8 Sekunden lang ein Strahl aus dem All auf dem Ziel (4,5 Blöcke Radius), der alles darin schwer verletzt und anzündet, einen Schacht bis 28 Blöcke tief in den Boden brennt und ringsum Feuer legt. Abklingzeit des Satelliten: **3 Minuten**.
  - **Gottesstab**: Ein Wolframstab fällt aus dem Orbit. 6 Sekunden Warnung (roter Ring, Countdown, Alarm), dann zieht er zwei Sekunden lang einen Feuerstreifen über den Himmel und schlägt mit Sprengkraft 18 ein, dazu ein Ring von Nachexplosionen. Abklingzeit: **10 Minuten**.
  - Die Spielregel `militarymod:orbital_block_damage` (Standard an) schaltet den Blockschaden beider Waffen ab, sie verletzen dann trotzdem alles in ihrer Reichweite.
- **Anti-Satelliten-Rakete (ASAT)**: Wird wie eine ICBM in Silo oder ICBM-Startkomplex geladen. An der Konsole wählt man den Satelliten (Knopf klickt durch die Liste, Satelliten des eigenen Teams fehlen), dann **Anti-Satelliten-Rakete starten**: 10 Sekunden Countdown, die Rakete steigt sichtbar in den Himmel und holt den Satelliten herunter. Aufklärer trifft sie zu **90 %**, einen Kampfsatelliten zu **60 %** (er wehrt sich), eine Raumstation zu **75 %** (siehe unten, jeder Treffer nimmt 34 % der Hülle). Das Ergebnis (abgeschossen oder verfehlt, wer geschossen hat) sehen alle Spieler im Chat.
- **Raumstation** (Raumstation-Modul als Trägerrakete, aus Silo oder ICBM-Startkomplex wie die Satelliten, ohne Ziel): Im Orbit ist sie Aufklärer und Kampfsatellit in einem und lässt sich **betreten**: Am Satelliten-Terminal unter **Orbitalwaffen** die Station wählen und **Zur Raumstation** klicken (nur das Team der Station, freie Stationen alle; nur aus der Oberwelt).
  - **Die Halle** ist eine eigene Dimension (wird beim ersten Besuch gebaut): Luftschleuse mit zwei Eisentüren, in der Mitte der **Stationskern** (Leuchtfeuer), am Fenster zum All das Kommandodeck mit einem **Satelliten-Terminal**, an der Westwand fünf Kojen mit Spinden, an der Ostwand Werkbank, Öfen, Amboss, Schmiedetisch, Verzauberungstisch, Endertruhe und Vorratskisten, dazwischen eine Messe. Die **Schwerkraft ist niedrig** (hohe Sprünge, kein Fallschaden). Türen, Kern, Terminal und Fenster lassen sich im Überlebensmodus nicht abbauen, in den Betten kann man schlafen und den Spawnpunkt setzen.
  - **Zurück zur Erde**: Rechtsklick auf eine Eisentür der Schleuse bringt dich an die Stelle, von der du gestartet bist.
  - Das Terminal in der Station arbeitet auf die Oberwelt: Aufklärungsbilder, Ziel auf den Zielspeicher, Orbital-Laser und Gottesstab. **Mit mindestens einer Person an Bord ist die Abklingzeit nur halb so lang** (90 Sekunden Laser, 5 Minuten Gottesstab).
  - **Hülle**: Eine Station hat 100 % Hülle. Trifft sie eine Anti-Satelliten-Rakete (75 %), gehen **34 %** verloren, die Besatzung bekommt Alarm, Schwindel und Meldung. Bei 0 % ist die Station zerstört: Die Besatzung wird mit der Rettungskapsel zurück zur Erde gebracht, die Halle samt Kisten ist weg. **Reparatur**: Am Kern **Stahlbarren** in die Hand nehmen und rechtsklicken (+10 % pro Barren), ohne Barren zeigt der Rechtsklick den Zustand.
- **Befehl** `/arsenal space` (Operator): `list`, `add <recon|weapon|station> [red|blue|green|yellow]` (Satellit sofort in den Orbit, ohne Rakete), `remove <id>`, `clear`, `ready` (alle Kampfsatelliten und Stationen schussbereit), `board <id>` (zur Raumstation), `hull <id> <prozent>` (Hülle setzen, 0 zerstört die Station) und `strike <laser|rod> <x y z>` (Orbitalschlag ohne Satellit). Rezept des Moduls: Netherit, Eisenblock, Elektronik, Kampfsatellit, Diamantblock, Leuchtfeuer.

**Langstreckenraketen**
- **Raketen-Startrampe**: Mit einer Rakete in der Hand rechtsklicken, um sie zu laden. Schleichen + leere Hand entlädt sie.
- **Raketen-Kommandozentrale**: Konsole für die Zielkoordinaten. Sie steuert alle Startrampen im Umkreis von 16 Blöcken, einzeln oder als Salve.
- **Laser-Zielmarkierer**: Rechtsklick halten zum Zielen (bis 1024 Blöcke), loslassen markiert. Die Markierung bleibt auf dem Markierer und geht erst per Taste (Standard **U**, einstellbar) auf den **Zielspeicher**. So landet nichts aus Versehen auf einer Waffe.
- **Zielspeicher**: siehe unten bei *Zielsystem*.

| | Marschflugkörper | Ballistische Rakete |
|---|---|---|
| Sprengkraft | 7 | 9, dazu Nachexplosionen und Feuer |
| Reichweite | 48–1500 Blöcke | 64–4000 Blöcke |
| Geschwindigkeit | 20 Blöcke/s | 50 Blöcke/s |

Kurz vor dem Einschlag bekommen Spieler in der Nähe des Ziels eine Luftalarm-Warnung. Eine beladene Startrampe explodiert mit, wenn sie getroffen wird.

**Zielsystem (Auswähler und Zielspeicher)**
- **Auswähler** wählen ein Ziel, speichern es aber nicht an einer Waffe: Radarstation und Radar-/Kommandofahrzeug (Kontakt oder Punkt auf dem Schirm anklicken, Knopf "Auf Zielspeicher übertragen"), Satelliten-Terminal (Klick ins Bild, Knopf), Radar von Spionageflugzeug und Kampfjet (Markierung wählen, Knopf; beim Spionageflugzeug auch Rechtsklick), Aufklärungsdrohne und Aufklärungs-Jeep (Markieren schreibt sofort auf den Speicher) und der Laser-Zielmarkierer (Übertragungstaste, Standard **U**).
- **Zielspeicher** (craftbar: Stahl, Elektronik, Papier, Redstone): hält ein Ziel (X, Y, Z), wählt aber nie selbst etwas. Ein neues Ziel überschreibt das alte, das Ziel bleibt nach dem Übertragen gespeichert. Rechtsklick zeigt es, Schleichen + Rechtsklick löscht es. Wer mehrere Ziele braucht, trägt mehrere Speicher.
- **Schussplattformen** übernehmen das Ziel von selbst, sobald du sie mit einem Zielspeicher im Inventar benutzt (Hand oder Rucksack): Raketen-Kommandozentrale, Raketensilo und ICBM-Komplex (beim Öffnen der Konsole), Raketen-LKW (beim Öffnen des Feuerleitstands), Mörser und Haubitze und Selbstfahrhaubitze (beim Rechtsklick, einmal je neuem Ziel, und beim Schießen), Raketenkreuzer (beim Rechtsklick und beim Abschuss). Auch der Befehls-Tablet-Modus *Stürmen* nimmt das Ziel vom Speicher.
- Der Laser-Zielmarkierer gibt seine Markierung nicht mehr direkt an Konsolen oder Geschütze weiter. Alte Markierungen auf einem Markierer wandern mit der Übertragungstaste auf den Zielspeicher.

**Raketenabwehr-Batterie** (Iron-Dome-artig)
- Mit Abfangraketen beladen (bis 16 Stück). Danach arbeitet sie selbstständig.
- Fängt anfliegende Langstreckenraketen ab, deren Ziel im Umkreis von 100 Blöcken liegt, außerdem Artillerieraketen in der Nähe. Marschflugkörper vom Jagdbomber nimmt sie schon ab 160 Blöcken Entfernung ins Visier.
- Trefferchance pro Abfangrakete: Marschflugkörper 85 %, ballistisch 60 %, ICBM 30 %. Gegen schwere Raketen setzt sie mehrere Abfangraketen ein.
- Schießt auch auf scharfe Kamikaze-Drohnen und Falken, die gesteuert auf die Batterie zufliegen (bis 110 Blöcke). Drohnen des Besitzers und seines Teams lässt sie in Ruhe. Batterien ohne Besitzer (Weltgenerierung, ältere Spielstände) schießen auf alle.

**C-RAM-Nahbereichsabwehr** (schnelle Gatling zum Hinstellen)
- Mit .50-BMG-Patronen laden (Rechtsklick mit den Patronen, 1 Item = 4 Schuss, bis 1000 Schuss). Danach arbeitet sie selbstständig, ihr Radar sucht alle 4 Ticks neu. Rechtsklick ohne Item (Besitzer) schaltet den Modus um (Raketen, Granaten und Drohnen / nur Raketen und Granaten / aus), Schleichen + Rechtsklick entlädt. Sie schießt 40 Schuss pro Sekunde, die Läufe drehen sich beim Feuern.
- Ziele im Umkreis von 80 Blöcken: Raketen, Lenkflugkörper, Artillerieraketen, Haubitzen- und Mörsergranaten, die im Umkreis von 40 Blöcken herunterkommen, Marschflugkörper im Endanflug auf diese Zone (brauchen 3 Treffer) sowie gesteuerte scharfe Drohnen, die auf sie zufliegen, und zuletzt Aufklärungsdrohnen. Sie nimmt zuerst, was am schnellsten ankommt.
- Die Trefferchance pro Schuss sinkt mit der Entfernung (bis 50 % nah, 18 % am Rand). Sie muss sich auf jedes neue Ziel erst drehen: Ein einzelnes Geschoss holt sie meist herunter, bei einer großen Salve kommt etwas durch. Abgeschossene Raketen und Granaten platzen in der Luft ohne Blockschaden, eine scharfe Drohne geht an Ort und Stelle hoch. Sie braucht freie Sicht aufs Ziel.
- Eigene Drohnen und Geschosse von dir und deinem Team lässt sie in Ruhe. Sie ergänzt die Raketenabwehr-Batterie (die kommt mit Langstreckenraketen zurecht) und ersetzt sie nicht. Craftbar: 2 Gewehrläufe, Radarstation, 2 Elektronik, Waffenmechanismus, 2 Stahl, Eisenblock.

**Raketen-LKW (mobiler Werfer)**
- Fährt wie der Panzer und trägt 2 Marschflugkörper oder ballistische Raketen.
- Linksklick öffnet den Feuerleitstand. Zum Starten muss der LKW stehen, dann richtet er die Startschiene auf.
- Statt einer Rakete kann jede der zwei Schienen auch eine **Falken-Drohne** tragen (siehe Drohnen): Item auf den LKW rechtsklicken lädt sie. **Rechtsklick als Fahrer** (im Stand) schwenkt die Schiene auf etwa 30° hoch und schießt die Drohne ab, danach fliegst du sie selbst.

**Konvoi-Fahrzeuge** (sieben fahrbare Fahrzeuge für einen Verband)
- Alle Fahrzeuge fahren wie der Panzer: Item auf den Boden rechtsklicken, Rechtsklick auf das Fahrzeug steigt ein, **W/S** Gas und Rückwärtsgang, **A/D** lenken, Schleichen steigt aus. Wer es aufstellt, ist der Besitzer, dazu darf auch das eigene Mod-Team einsteigen und bedienen (im Kreativmodus jeder). Rechtsklick mit Munition lädt das Fahrzeug, ein Eisenblock repariert 25 % der Panzerung, Schleichen + leere Hand packt es samt Munition wieder ein (nur wenn es mindestens halb heil ist). Die Besatzung ist geschützt: Schaden geht auf das Fahrzeug über. Wird es zerstört, fliegt die Besatzung heraus, und die Munition geht in einer Kette hoch (ohne Blockschaden). Tretminen und Claymores reagieren auch auf Konvoi-Fahrzeuge.
- Zeilen im HUD unten zeigen Munition und Zustand, darunter steht eine Tastenhilfe für deinen Platz.
- **Raketenabwehr-Fahrzeug** (Iron Dome auf Rädern): 12 Abfangraketen (Rechtsklick mit dem Item). Es schießt wie die Raketenabwehr-Batterie und das Schiff auf anfliegende Marschflugkörper, ballistische Raketen, Raketen, Lenkflugkörper und Artilleriegranaten, die in der Nähe herunterkommen (Schutzzone 64 Blöcke, bei Granaten 22 Blöcke), und lässt Eigenbeschuss in Ruhe. Die Abwehr arbeitet auch während der Fahrt. Die Besatzung bekommt eine Warnung, sobald es eine Rakete bekämpft.
- **Flugabwehr-Fahrzeug** (mobile SAM): 8 Flugabwehrraketen (Rechtsklick mit dem Item). Es hat dieselben Regeln, Ziele und Modi wie die SAM-Stellung: Suchradar bis 140 Blöcke, Abschuss ab 124 Blöcken, 1,5 Sekunden Aufschalten mit Warnton für die Besatzung des Ziels, danach 2,5 Sekunden Nachladezeit. **X** schaltet den Modus durch (fremde Flugzeuge + fliegende Monster, nur fliegende Monster, alles in der Luft, aus). Der Radarteller auf dem Turm dreht sich, und der Turm folgt dem Ziel. Gestartet wird auch während der Fahrt.
- **Selbstfahrhaubitze** (mobile Artillerie): 6 Haubitzgranaten (Rechtsklick mit 105-mm-Granaten), Reichweite 48 bis 380 Blöcke, Nachladen 6,5 Sekunden. Sie schießt auf das Ziel vom **Zielspeicher**, wie die Haubitze: Rechtsklick auf das Fahrzeug übernimmt das Ziel (Zielspeicher im Inventar), als Fahrer reicht ein **Linksklick**. Zum Schießen muss sie **stehen**: Sie schwenkt Turm und Rohr aufs Ziel und feuert, sobald das Rohr sitzt und nachgeladen ist. Fährt sie los, hört sie auf zu schießen.
- **Truppentransporter** (APC): 5 Plätze (Fahrer, MG-Schütze, drei Passagiere). Die Besatzung wird im Stand langsam geheilt (ein halbes Herz alle 2,5 Sekunden). Wer einsteigt, nimmt den nächsten freien Platz, der erste ist der Fahrer. Der **MG-Schütze** (Platz 2) hält **Linksklick** gedrückt und schießt mit dem Dach-MG (5,56-mm-Patronen aus seinem Inventar, 90 Blöcke Reichweite), der Turm folgt seinem Blick.
- **Radar-/Kommandofahrzeug**: 2 Plätze. Sobald es **steht**, fährt der Mast aus (1,5 Sekunden), erst dann arbeitet das Radar. Rechtsklick öffnet den Radarschirm der Radarstation (192 Blöcke Reichweite, Raketen, Flugzeuge, Fahrzeuge, Spieler und Monster mit Kurs). Fährt es los, fährt der Mast wieder ein. Solange der Mast ausgefahren ist, warnt ein Alarm die Besatzung vor anfliegenden Langstreckenraketen. Auf dem Schirm lässt sich ein Kontakt oder ein Punkt anklicken und mit dem Knopf auf den **Zielspeicher** übertragen.
- **Aufklärungs-Jeep**: Das schnellste und leichteste Fahrzeug, aber nur 70 Lebenspunkte. 2 Plätze: Der Fahrer markiert mit **Rechtsklick** das Ziel unter dem Fadenkreuz direkt auf seinem **Zielspeicher** (Lebewesen leuchten 10 Sekunden für alle), der Beifahrer hat ein MG wie beim APC. So gibt der Jeep der Selbstfahrhaubitze oder dem Mörser ihre Ziele.
- **Jagdpanzer** (der zweite Panzertyp neben dem Kampfpanzer): niedrig, schnell (rund 20 % schneller als der Kampfpanzer) und mit 150 Rumpf deutlich leichter, dafür mit der härtesten Kanone. Die lange Kanone sitzt in der Frontplatte und schwenkt nur **16° zur Seite** (8° nach unten, 14° nach oben): Sie folgt deinem Blick, aber nur so weit, den Rest musst du die ganze Wanne drehen (**A/D**). Am Anschlag meldet das HUD „Anschlag: Wanne drehen!“. 2 Plätze: Platz 1 fährt und schießt, **Platz 2 ist der Ladeschütze**, mit ihm an Bord lädt die Kanone in 1,3 statt 2,3 Sekunden nach. **Linksklick** feuert eine **panzerbrechende Granate**: sehr schnell und fast ohne Flugbahn-Senkung, 55 Schaden direkt, aber nur ein kleiner Krater (Sprengkraft 1,4 statt 3,0 beim Kampfpanzer). Das Fahrzeug nimmt 10 Granaten auf (Rechtsklick mit der Granate, im Kreativmodus unbegrenzt). **Rechtsklick** schießt Nebelkerzen (Nebelwand um das Fahrzeug, 30 Sekunden Pause), hinter der Soldaten und Türme nicht mehr zielen. Panzerung nach Richtung: von vorn nur 55 % des Schadens, von der Seite voll, von hinten 140 %. Die Granate kann von Raketenabwehr und C-RAM nicht abgefangen werden.
- Zusammenspiel: Der Jeep spürt Feinde auf, das Kommandofahrzeug behält den Luftraum im Blick, die Haubitze schießt auf Zuruf, Raketenabwehr und Flugabwehr decken den Konvoi nach oben, der APC bringt Soldaten und Sanitäter nach vorn, der Panzer und der Raketen-LKW sind die Faust.

**Interkontinentalrakete mit Atomsprengkopf**
- Braucht den **ICBM-Startkomplex**: Er baut beim Platzieren eine 9×9-Startplattform und einen 26 Blöcke hohen Startturm mit Zugangsarmen.
- Reichweite 500–30000 Blöcke. Start nur mit Bestätigung und 10 Sekunden Countdown.
- Einschlag: Krater mit etwa 30 Blöcken Radius, Druckwelle bis 90 Blöcke, Brände, Pilzwolke und eine radioaktive Fallout-Wolke.

**Unterirdisches Raketensilo**
- Beim Platzieren gräbt es neben sich einen 5×5-Schacht, 23 Blöcke tief, mit Betonwänden, Lampen und einer Luke an der Oberfläche.
- Nimmt eine ICBM oder einen Spionagesatelliten auf. Gestartet wird über die Konsole (Rechtsklick auf das Silo) mit 10 Sekunden Countdown.
- Die Luke öffnet sich beim Countdown und schließt sich einige Sekunden nach dem Start wieder.

**Teams**
- Es gibt vier Mod-Teams: **Rot, Blau, Grün, Gelb**. Sie sind unabhängig von den Scoreboard-Teams von Minecraft.
- **Team-Abzeichen**: Rechtsklick in die Luft wechselt dein Team (Rot → Blau → Grün → Gelb → keins), Rechtsklick auf einen deiner Soldaten steckt den Soldaten in das aktuell gewählte Team (Rolle, Leben und Waffe bleiben). Rechtsklick auf einen eigenen Abwehrturm (MG-Turm, SAM-Stellung, Raketenabwehr, C-RAM) gibt ihm ein festes Team: jeder Klick schaltet weiter (Rot → Blau → Grün → Gelb → folgt wieder dem Besitzer), Schleichen zeigt nur das Team. Ein Turm mit festem Team verschont nur noch dieses Team und greift dich an, wenn du nicht dazugehörst (zum Beispiel zum Testen). Alternativ: `/arsenal team <Farbe>`.
- Gleiche Farbe ist Freund, jede andere Farbe ist Feind. Monster sind für alle Feinde. Spieler und Fahrzeuge ohne Team sind neutral.
- Die Teams gelten für Soldaten, Minen, Claymores, Geschützturm, Radarstation, Raketenabwehr und die Konvoi-Fahrzeuge: Sie greifen nur Feinde an.

**Kriegsschiffe (experimenteller Zweig)**
- Drei fahrende Schiffe mit je 4 Plätzen. Rechtsklick mit dem Schiff auf offenes Wasser lässt es vom Stapel (es braucht Platz für den ganzen Rumpf und mindestens 2 Blöcke Wassertiefe), Rechtsklick auf das Schiff steigt ein. **W/S** regeln die Fahrt (das Schiff beschleunigt langsam und läuft nach), **A/D** das Ruder (es dreht nur in Fahrt), **Linksklick** feuert die Waffe des Platzes, **V** wechselt sie, Schleichen steigt aus. Kielwasser und Bugwelle sind sichtbar. Läuft der Bug auf Land, bleibt das Schiff stehen.
- Alle Schiffe haben eine **automatische Luftabwehr**: Mit SAM-Raketen beladen (Rechtsklick mit Flugabwehrraketen, 8 beim Zerstörer und Kreuzer, 4 beim Träger) schießen sie automatisch auf Flugzeuge mit Pilot, Spieler mit Elytren und fliegende Monster. Mit **X** schaltest du den Modus durch, es sind dieselben wie bei der SAM-Stellung: fremde Flugzeuge + fliegende Monster (Standard), nur fliegende Monster, alles in der Luft (auch eigene Flugzeuge) und aus. Ein Eisenblock repariert 20 % der Panzerung, Schleichen + leere Hand packt ein leeres Schiff wieder ein (nur wenn es mindestens halb heil ist). Nur dein Team darf an Bord.
- Dazu kommt eine **Raketenabwehr**: Mit **Abfangraketen** beladen (Rechtsklick mit dem Item, 8 beim Zerstörer und Träger, 16 beim Raketenkreuzer) schießt das Schiff auf anfliegende Marschflugkörper, ballistische Raketen, Raketen, Lenkflugkörper, Haubitzen- und Mörsergranaten, die auf den Rumpf herunterkommen. Eigene Geschosse (Besatzung, Besitzer, Team) werden in Ruhe gelassen. Die Besatzung bekommt eine rote Warnung, sobald eine Rakete bekämpft wird, und das HUD zeigt die verbleibenden Abfangraketen. Die Raketenabwehr arbeitet immer, solange Abfangraketen geladen sind, und hängt nicht am SAM-Modus.
- **Zerstörer** (schnell): Wie beim Gunship gibt es feste Plätze, die du mit **G** durchwechselst (der nächste freie Platz): **Brücke** (Steuerstand), **Hauptgeschütz** und **Flak**. An den beiden Geschützen schaust du in Ego-Ansicht durch das Visier und zielst mit der Maus. Das **Mausrad zoomt** (1x/2x/4x/8x). Linksklick feuert das 127-mm-Hauptgeschütz (Haubitzgranaten aus dem Inventar), an der Flak hältst du Linksklick gedrückt (40-mm-Granaten). Der Kapitän, also der erste Spieler an Bord, steuert von jedem Platz aus mit W/S/A/D, so kannst du auch allein fahren und feuern. Jedes Geschütz dreht sich nach dem Blick seines Schützen. Zwei Spieler können also gleichzeitig mit beiden Geschützen schießen.
- **Raketenkreuzer**: 8 Senkrechtstartzellen im Vorschiff. Marschflugkörper und ballistische Raketen von Hand in die Zellen laden, das Ziel kommt vom **Zielspeicher** im Inventar (Rechtsklick aufs Schiff übernimmt es, ebenso beim Abschuss), Linksklick startet die Rakete (Mindest- und Höchstreichweite wie bei der Startrampe), **V** wählt die Raketenart. Die Raketen steigen senkrecht auf und stürzen aus großer Höhe aufs Ziel.
- **Flugzeugträger** (groß, langsam, zäh): Der Hangar fasst 6 Flugzeuge (Kampfjets, Jagdbomber, Spionageflugzeuge, Kampfhubschrauber, A-10 Warthog, F-22 Raptor). Jet mit dem Flugzeug in der Hand rechtsklicken lädt ihn in den Hangar, die geparkten Maschinen stehen sichtbar auf dem Deck. Linksklick katapultiert das gewählte Flugzeug vom Bug, du sitzt schon am Steuer und fliegst mit Startgeschwindigkeit los (**V** wählt die Art, die Geschwindigkeit des Trägers kommt obendrauf). **Landen**: Wer langsam und niedrig über das Deck fliegt, wird von den Fangseilen geholt, das Flugzeug kommt zurück in den Hangar und du an Bord. Ein frisch gestartetes Flugzeug wird 7 Sekunden lang nicht wieder eingefangen. Das **Landehilfe-HUD** erscheint im Umkreis von 320 Blöcken: ein Rahmen markiert die Deckmitte („Deck 96 m“), das Statusfeld oben zeigt Entfernung, Höhe über dem Deck und die Geschwindigkeit *relativ zum Träger* (bis 86 km/h) sowie den Zustand (Anflug, **FREI – Fangseil**, zu schnell, zu hoch (über 9 m), zu tief, Hangar voll, fremder Träger). Das Seil fängt dich ab, sobald du über dem Deck bist (Länge/2 + 6 Blöcke, Breite/2 + 3 Blöcke) und der Zustand auf FREI steht. Entscheidend ist der Geschwindigkeitsunterschied zum Schiff, einen fahrenden Träger fliegst du also am besten von hinten an. Das Deck selbst ist nicht begehbar, man fährt auf den festen Plätzen mit. Der fahrende Träger ist 72 Blöcke lang und 20 breit (900 Rumpf, Panzerung 16), der Katapultstart liegt vorn am Bug.
- **Unter Deck** (alle drei Schiffe): Ein eigener Innenraum aus Blöcken, den du zu Fuß betrittst. Stell dich nah an den Rumpf (bis 8 Blöcke) und drück **G**, dann stehst du unter Deck. Sitzt du schon im Schiff, geht es mit **Shift+G** (einfaches **G** wechselt beim Zerstörer weiter den Platz). Drinnen bringt dich **G** wieder hinaus, auf einen freien Platz des Schiffes, oder in die Nähe des Rumpfes. Jedes Schiff hat seinen eigenen Raum, der in der Welt gespeichert wird und beim Einpacken am Schiffsitem hängen bleibt (Schiff einpacken geht nur, wenn niemand drin ist). Geht das Schiff unter, werden alle im Raum aufs Wasser gesetzt und der Inhalt der Kisten treibt als Gegenstände auf dem Meer.
  - **Zerstörer und Kreuzer**: Kojen mit Betten (Schlafen setzt den Wiedereinstiegspunkt in den Raum), Kisten, Messe mit Tisch, Kombüse mit Werkbank, Öfen und Fässern und eine Werkstatt mit Amboss, Schleifstein, Schmiedetisch, Verzauberungstisch und Endertruhe.
  - **Flugzeugträger: Mini-Basis (20 x 20 Blöcke)**: 6 Betten mit Teppichen und Kisten dazwischen, Messe mit Tisch und Kombüse (Werkbank, Öfen, Räucherofen, Fässer), Werkstatt mit Amboss, Schleifstein, Schmiedetisch, Verzauberungstisch und Endertruhe, 4 Vorratskisten an der Südwand und ein **Dock** für ein kleines Boot. Ältere Träger-Räume (die große Halle) werden beim nächsten Betreten zur Mini-Basis umgebaut, der Inhalt der alten Kisten wandert in die neuen.
  - **Dock (nur Träger)**: Im Dock liegt von Anfang an ein **Schnellboot**. Setz dich hinein (Rechtsklick) und drück **G**: das Boot wird neben dem Träger ins Wasser gesetzt und du fährst los zur Küste. Zurück: Mit einem Boot (ein gewöhnliches Boot reicht auch) dicht an den Träger fahren (bis 8 Blöcke) und im Boot **G** drücken, dann machst du am Dock fest und stehst auf dem Anleger. Es passt ein Boot ins Dock, Boote mit Kiste passen nicht; ist das Dock belegt, gehst du ohne dein Boot hinein und es bleibt draußen.
  - **Schnellboot**: kleines, schnelles Boot mit Außenborder für 2 Personen (vorn der Fahrer, hinten der Beifahrer), etwa doppelt so schnell wie ein Holzboot. Gesteuert wird wie bei jedem Boot (W vorwärts, A/D lenken), es braucht Wasser. Rezept siehe unten, es lässt sich als Item einpacken und überall aufs Wasser setzen.
- Der Schiffsrumpf ist größer als seine Trefferbox: Treffer in der Mitte zählen sicher, die Enden werden von Geschossen manchmal verfehlt. Mannschaft und Treffer: Wird das Schiff zerstört, gehen Munition und Raketen in einer Kette hoch.

**Raketen-U-Boot (ballistisch)**
- Ein 30 Blöcke langes Boot mit Turm und **8 Startrohren** hinter dem Turm (320 Rumpf, Panzerung 12). Es kommt aus dem Item aufs Wasser (Rechtsklick auf tiefes, offenes Wasser; es braucht etwa 30 x 5 Blöcke Platz und 4 Blöcke Tiefe). Rechtsklick auf das Boot steigt ein, bis zu **4 Plätze**: Der Kapitän sitzt im Turm, drei weitere in der Röhre (Besatzung bekommt unter Wasser Luft). Schleichen + leere Hand packt es samt Raketen ein, solange niemand an Bord ist, ein Eisenblock repariert.
- **Steuern** (der Kapitän, das Boot fährt serverseitig): **W/S** Fahrstufe (rückwärts ist langsamer), **A/D** Ruder, **Leertaste** auftauchen, **Strg (Sprint)** abtauchen, ohne Taste hält es die Tiefe. Aufgetaucht schafft es etwa 30 km/h, getaucht etwa 20 km/h. An Felsen und Ufern bleibt es stehen.
- **Beladen**: Marschflugkörper oder ballistische Raketen aufs Boot rechtsklicken (zusammen höchstens 8). Ziel: Ein **Zielspeicher** im Inventar übernimmt sein Ziel beim Rechtsklick aufs Boot und beim Abschuss.
- **Abschuss**: **Linksklick** startet die gewählte Rakete aufs Ziel, **V** wählt zwischen Marschflugkörper und ballistischer Rakete, **H** öffnet die **Feuerleitung** (Koordinaten eintippen, eine Rakete oder eine ganze **Salve**, alle 0,7 Sekunden ein Rohr). Reichweiten wie bei der Startrampe (Marschflugkörper 48 bis 1500, ballistisch 64 bis 4000 Blöcke). Gestartet wird **auch getaucht**: Die Luke des Rohrs schwingt auf, die Rakete steigt unter Wasser auf und bricht durch die Oberfläche, dann geht sie wie beim Raketenkreuzer in den Steigflug. Dafür muss das Boot fast stehen und über ihm der Himmel frei sein (kein Eis, keine Brücke).
- **Tauchen und Radar**: Aufgetaucht sehen Radarstationen, Radarfahrzeuge und Jet-Radare das Boot als Schiff. In Sehrohrtiefe (nur der Turm ragt heraus) bleibt nur ein Drittel der Signatur, ganz getaucht ist das Boot für alle Radare unsichtbar (auch für Abwehrstellungen und Schiffe). Ein Abschuss verrät es etwa 20 Sekunden lang, dann taucht es wieder ab. Auch ein **Sonar-Ping** eines Schiffs verrät es (siehe unten), und das Boot hört jeden Ping und warnt die Besatzung.
- Der Rumpf hat wie die Schiffe eigene Trefferboxen. Gewehrkugeln richten nur ein Zehntel an, und ganz getaucht dämpft das Wasser Explosionen und Geschosse auf 40 Prozent. Torpedos und Seeminen sind die Waffen gegen getauchte Boote: Sie treffen im Wasser mit voller Wucht. Geht das Boot unter, explodieren die Raketen in den Rohren.

**U-Boot-Abwehr: Sonar, U-Jagd-Boot, Torpedos und Seeminen**
- **Sonar** haben jetzt alle Kriegsschiffe: Ein Schiff mit Besatzung sendet alle 2 Sekunden einen Ping und hört, was darauf antwortet (Zerstörer 160, Kreuzer 180, Träger 110 Blöcke, das U-Jagd-Boot 240). Das HUD zeigt unter der Verteidigungszeile eine Sonar-Zeile mit dem nächsten fremden U-Boot (türkis, Entfernung und Kompassrichtung), einer Seemine in der Nähe (orange) oder einem Torpedo im Wasser (rot). Ein **eigenes** U-Boot (dir oder deinem Team gehörend) erscheint grün als "eigenes U-Boot", damit man sieht, dass das Sonar hört, löst aber keine Meldung aus. Ohne Kontakt steht "Sonar: ruhig · Reichweite N m" da. Das Sonar arbeitet nur, wenn jemand an Bord sitzt. Ein neuer Kontakt kommt zusätzlich als Meldung mit einem Piepton.
- **Lärm**: Wie weit man ein U-Boot hört, hängt von seiner Fahrt ab. Ein getaucht stillliegendes Boot wird nur aus der Hälfte der Reichweite gehört, unter voller Fahrt, aufgetaucht oder nach einem Raketenstart aus der ganzen. Stillhalten ist also die Antwort des U-Boots auf ein Sonar. Das U-Boot hört dafür jeden Ping bis zum 1,6-fachen der Sonar-Reichweite und warnt die Besatzung mit Richtung und Entfernung.
- Ein Sonar-Kontakt hält das fremde U-Boot etwa 6 Sekunden lang auf den Radaren (Radarstation, Satellit, Zielspeicher): so lässt es sich mit Raketen oder von der Luftabwehr der Schiffe bekämpfen, auch wenn es sonst unsichtbar wäre.
- **U-Jagd-Boot** (26 x 5 Blöcke, 200 Rumpf, 2 Plätze): das Begleitboot der Trägerkampfgruppe. Es kommt aus dem Item aufs Wasser (Rechtsklick auf offenes Wasser). **Steuern** wie ein Schiff (W/S Fahrt, A/D Ruder), **Linksklick** feuert einen Torpedo oder legt eine Seemine, **V** wechselt die Waffe, **H** sendet einen Sonar-Ping von Hand, **N** wählt das **U-Boot-Ziel**: jeder Druck nimmt das nächste fremde U-Boot, das das Sonar hört, nach dem letzten ist die Wahl wieder aufgehoben. Das gewählte steht als "ZIEL: U-Boot …" im HUD, alle Torpedos gehen genau darauf (auch wenn es weiter als 190 Blöcke weg ist), es bleibt gewählt, wenn das Sonar es bis zu 10 Sekunden lang verliert, und seine Position landet in deinem Zielspeicher. Geladen werden **6 Torpedos** und **8 Seeminen** per Rechtsklick mit dem Item (auf der Heckschiene liegen die Minen sichtbar, die Torpedos kommen aus den zwei Dreifachwerfern neben der Brücke), ein **Zielspeicher** im Inventar gibt das Ziel für Torpedos vor, ein Eisenblock repariert, Schleichen + leere Hand packt es samt Munition wieder ein.
- **Ohne Fahrer** arbeitet das Boot allein: Es begleitet den nächsten eigenen **Flugzeugträger** (Platz seitlich vom Träger, es passt seine Fahrt an), hört mit dem Sonar nach fremden U-Booten, fährt auf einen Kontakt zu und schießt Torpedos darauf. Als fremd gilt jedes U-Boot, das weder dir noch deinem Team gehört. Es weicht Ufern und Felsen aus (und eigenen Minen) und bleibt bei Kontaktverlust beim Träger.
- **Torpedo**: läuft unter Wasser mit etwa 20 Blöcken pro Sekunde (700 Blöcke Treibstoff), geradeaus oder auf das Ziel, und lenkt auf das erste fremde Schiff oder U-Boot in seinem Suchkegel (bis 110 Blöcke) ein. Er sucht sich nur Ziele im Wasser, an der Oberfläche oder an Land läuft er leer. Direkttreffer **120 Schaden** (Panzerung zählt, das Wasser dämpft ihn nicht), dazu eine kleine Unterwasser-Explosion. Eigene Fahrzeuge, Besitzer und Team bleiben verschont, Schiffe hören einen fremden Torpedo über Sonar kommen und warnen die Besatzung.
- **Seemine**: Rechtsklick auf das Wasser legt sie, 1,6 Blöcke unter der Oberfläche (ein tiefer tauchendes U-Boot fährt unten durch). Nach 4 Sekunden ist sie scharf und geht unter jedem fremden Schiff, Boot oder U-Boot in ihrer Nähe hoch (160 Schaden, Panzerung zählt). Eigene Fahrzeuge fahren sicher darüber. Radar sieht sie nicht, ein Sonar hört sie nur aus kurzer Entfernung (Meldung "Seemine voraus"). Jeder Schaden zündet sie und löst Kettenreaktionen aus. Schleichen + leere Hand holt sie zurück (Besitzer und Team), bei einer fremden geht sie mit 25 % Wahrscheinlichkeit los.

**NPC-Soldaten**
- Rekruten gibt es in vier Rollen: **Schütze** (Sturmgewehr, Feuerstöße bis 40 Blöcke), **MG-Schütze** (lange Feuerstöße, Unterdrückungsfeuer bis 32 Blöcke), **Scharfschütze** (ein schwerer Schuss bis 72 Blöcke) und **Sanitäter** (Pistole, heilt verletzte Kameraden und Spieler des Teams).
- Ein Rechtsklick auf den Boden ruft einen Soldaten deines Teams. Ohne Team trittst du dabei automatisch dem roten Team bei (in der Militärwelt dem blauen). Er folgt dir zuerst.
- Leere Hand + Rechtsklick auf den Soldaten zeigt seinen Status, Schleichen + leere Hand entlässt ihn.
- Soldaten kämpfen gegen alle Feinde in Sichtweite. Rauchwolken versperren ihnen die Sicht.
- **Befehlstablet**: Schleichen + Rechtsklick wechselt den Auftrag: *Folgen, Patrouille, Bewachen, Stürmen, Position halten, Verteidigen, Auf-/Absitzen* (und *Einheit wechseln*, sobald es eine Einheit gibt). Rechtsklick vergibt ihn an die gewählte Einheit, sonst an alle eigenen Soldaten ohne Einheit im Umkreis von 48 Blöcken, der anvisierte Block (bis 128 Blöcke) ist Wegpunkt, Posten oder Angriffsziel.
  - *Patrouille*: Jeder Rechtsklick fügt der Route einen Wegpunkt hinzu (bis zu 8), die Soldaten laufen sie der Reihe nach ab.
  - *Bewachen*: Sie beziehen Posten an der Stelle und greifen an, was sich nähert.
  - *Stürmen*: Sie gehen auf das Ziel los. Ein anvisiertes Lebewesen wird gejagt. Zielst du in den Himmel, nehmen sie das Ziel vom Zielspeicher.
- **Soldaten als Piloten**: Ein Soldat-Item auf einen leeren, abgestellten Kampfjet, Jagdbomber, Spionageflugzeug oder Bomber rechtsklicken, dann sitzt ein Soldat deines Teams im Cockpit und fliegt ihn selbst (Schleichen + leere Hand auf den Jet lässt ihn am Boden wieder aussteigen). Das Befehlstablet gilt auch für fliegende Piloten (bis 320 Blöcke):
  - *Position halten*: Der Jet bleibt stehen oder landet. *Folgen*: Er kreist über dir und greift Feinde an. *Patrouille*: Er fliegt die Wegpunkte ab. *Bewachen*: Er kreist um den Posten, ein Wachpilot einer Basis startet erst bei Gefahr. *Stürmen*: Er greift das Ziel an (Kanone, Raketen, Bomben, beim Jagdbomber auch Lenkflugkörper) und landet, wenn die Munition aufgebraucht ist.
  - Er startet und landet selbst. Dazu braucht er freie Bahn: etwa 100 Blöcke ebenes Gelände vorwärts zum Starten und einen freien Gleitpfad zum Landen (Anflug aus etwa 250 Blöcken Entfernung, an einer Piste landet er auf deren Mittellinie). Rollen auf dem Boden kann er nicht: Er startet dort, wo er steht, und bleibt nach der Landung dort stehen.
  - Er weicht Flugabwehrraketen mit Täuschkörpern und scharfen Kurven aus und schießt nicht in die Nähe von Freunden. Kampfpiloten greifen Soldaten, Spieler und Fahrzeuge anderer Teams an, aber keine gewöhnlichen Monster. Fliegt er aus dem geladenen Bereich um dich herum, bleibt er stehen (wie jedes Fahrzeug).

**Soldaten in Fahrzeugen und Schiffen**
- **Besetzen**: Soldat-Item per Rechtsklick auf ein Fahrzeug, einen Panzer, ein Schiff oder U-Boot. Der erste Soldat sitzt am Steuer und fährt selbst, die anderen fahren mit und schießen. Willst du selber fahren: Schleichen + Rechtsklick mit leerer Hand, dann steigen deine Soldaten wieder aus (von Schiffen kommen sie als Item zurück).
- **Auf-/Absitzen ohne Einheit**: Ein Rechtsklick, und die Soldaten in der Nähe steigen in deine Fahrzeuge (zuerst die Fahrer). Noch ein Rechtsklick, und die Truppen steigen ab, die Fahrer bleiben drin.
- **Folgen**: Die Fahrzeuge fahren als Kolonne hinter dir oder deinem Fahrzeug her, Schiffe im Kielwasser.
- **Bewachen, Patrouille, Stürmen**: wie bei Soldaten zu Fuß. Panzer, Jagdpanzer, Haubitze und der Bug des Zerstörers schießen mit Soldatenbesatzung selbst auf Gegner anderer Teams. Kampfpanzer und Jagdpanzer schießen dabei ab 7 Blöcken und auch neben eigene Soldaten (ihnen passiert nichts), aber nicht neben dich (außer im Kreativmodus) oder eigene Fahrzeuge. Hat einer beim Stürmen oder Verteidigen kein freies Schussfeld, fährt er näher heran. Der Jagdpanzer dreht sich selbst zum Ziel. Beide Panzer brauchen mit Soldaten keine Munition, Haubitze und Flugabwehr schon.
- **Verteidigen**: Ziel auf eine Stadt der Militärwelt (oder irgendeinen Ort) und klick. Fahrzeuge stellen sich im Ring auf, Truppentransporter lassen die Mannschaft aussteigen, die Soldaten verteilen sich auf Posten. Kommt ein Gegner in die Stadt (bzw. auf 48 Blöcke heran), rücken sie aus und kehren danach zurück.

**Einheiten (Taste J)**

Eine Einheit hat einen Namen, feste Mitglieder und eigene Aufträge: ein Jägerbataillon, eine Trägerkampfgruppe, ein Luftgeschwader oder was du dir sonst zusammenstellst. Die Taste **J** (änderbar unter Steuerung) öffnet das Menü.

1. **Anlegen**: *+ Neue Einheit*, Namen eintippen, *OK*. Bis zu 16 Einheiten mit je 64 Soldaten.
2. **Dazu holen**: eigene Soldaten in der Nähe einzeln (*+*) oder alle freien auf einmal aufnehmen. Ein Soldat gehört immer nur zu einer Einheit, der Name steht an seinem Namensschild.
3. **Posten geben** (*Soldaten → Posten*): zu Fuß, oder ein bestimmtes Fahrzeug, Schiff oder Flugzeug. Wer als Erster einsteigt, fährt; im Jet ist er der Pilot.
4. **Befehle**: *Mir folgen, Halt, Ziel bewachen, Ziel stürmen, Gebiet verteidigen* (Ziel ist, wohin du beim Öffnen des Menüs geschaut hast), *Aufsitzen* (jeder auf seinen Posten, die übrigen auf freie Plätze), *Absitzen*, *Fahrzeug begleiten* (z. B. deinen Träger), *Städte* und *Zum Stützpunkt*.
- **Stadt einnehmen**: Die Einheit fährt hin, die Truppentransporter lassen die Mannschaft am Kommandoposten raus, und ist der Posten frei von Verteidigern, gehört die Stadt dir. Danach verteidigt die Einheit sie. Du musst dafür nicht dabei sein.
- **Weit weg**: Solange eine Einheit einen Auftrag hat, läuft die Welt um ihre Soldaten weiter (das kostet etwas Leistung). *Halt* beendet das.
- **Gefallene und Nachschub** (*Stützpunkt*): Gefallene bleiben in der Liste. Ist die Einheit an ihrem Stützpunkt, holt *Nachschub* neue Soldaten derselben Art für je ein Soldaten-Item (im Kreativmodus gratis), sie bekommen denselben Posten.
- **Tablet**: Es befiehlt die im Menü gewählte Einheit (oder wähle sie mit dem Auftrag *Einheit wechseln*). Rechtsklick auf einen Soldaten oder ein Fahrzeug nimmt ihn in die Einheit auf, Schleichen + Rechtsklick wieder raus. Ist keine Einheit gewählt, gelten die Befehle für die Soldaten in der Nähe, die zu keiner gehören.

**Spezialeinheiten**
- Vier Elitesoldaten, stärker und besser als die normalen Rekruten. Gepanzert stecken sie Dauerfeuer weg (voller Schaden nur alle halbe Sekunde), sie heilen sich außerhalb des Gefechts selbst und nehmen keinen Fallschaden.
  - **Kommandosoldat** (31 Leben): schallgedämpfter Kommandokarabiner, dazu Granaten gegen Fahrzeuge und Gruppen.
  - **Brecher** (42 Leben): Schrotflinte, Einsatzschild (fängt Beschuss von vorn ab), Blendgranaten. Kommt er beim Stürmen nicht weiter, sprengt er ein Loch in die Wand (nicht, wenn die Spielregel `mobGriefing` aus ist).
  - **Minigun-Schütze** (63 Leben): halbiert den Schaden durch seine Panzerung, seine Treffer machen Gegner langsam.
  - **Railgun-Schütze** (28 Leben): ein Schuss durchschlägt eine ganze Reihe Gegner, doppelter Schaden gegen Fahrzeuge.
- **Einsatzfunk: Spezialtrupp**: Rechtsklick auf einen Ort (bis 192 Blöcke) oder, in den Himmel schauend, auf das Ziel im Zielspeicher. Sechs Soldaten (2 Kommando, 2 Brecher, 1 Minigun, 1 Railgun) springen mit dem Fallschirm ab. Einzeln gibt es sie auch als Soldat-Item.
- **Stürmen und halten:** Mit dem Auftrag *Stürmen* (Funk oder Befehlstablet) nehmen sie das Ziel, spüren versteckte Verteidiger im Umkreis auf, beziehen danach Posten und melden "Ziel gesichert". In der Militärwelt befreien sie so auch besetzte Städte: Du musst in der Stadt sein, und am Kommandoposten reichen dann zwei deiner Elitesoldaten.
- **Waffen auch für dich**: Kommandokarabiner, Minigun (läuft kurz an, 150er Munitionskasten), Railgun (4 Schuss), Granatwerfer (6 Granaten), Blendgranate und Einsatzschild.
- Ohne Team trittst du beim Rufen automatisch einem bei: in der Militärwelt dem **blauen** (die Besatzer sind rot), sonst dem roten.
- Rezepte (Werkbank, formlos): Kommandosoldat = Schütze + Kommandokarabiner + Diamant, Brecher = Schütze + Schrotflinte + Einsatzschild + Blendgranate, Minigun-Schütze = MG-Schütze + Minigun + Eisenblock, Railgun-Schütze = Scharfschütze + Railgun, Einsatzfunk = alle vier + Fallschirm-Rucksack + Militärelektronik.

**Minen und Sprengladungen**
- **Tretmine**: Flache Platte, die unter Menschen und Bodenfahrzeugen (Panzer, LKW, Konvoi-Fahrzeuge) losgeht. Dein eigenes Team ist immun. Schleichen + leere Hand entschärft sie. Bei einer fremden Mine geht sie dabei mit 20 % Wahrscheinlichkeit los.
- **Claymore-Mine**: Richtmine, die beim Platzieren von dir wegzeigt. Sie streut Splitter in einem 38-Grad-Kegel bis 10 Blöcke weit und zündet, wenn ein Feind davor läuft, oder per Funkzünder. Nach dem Platzieren braucht sie eine Sekunde, bis sie scharf ist.
- **C4-Ladung**: Kräftige Sprengladung (Stärke 5, etwas mehr als TNT). Zum Platzieren muss ein Funkzünder im Inventar sein. Sie geht nur per Funkzünder los und lässt sich mit Schleichen + leere Hand wieder aufnehmen.
- **Funkzünder**: C4 und Claymores, die du mit ihm im Inventar platzierst, werden automatisch verbunden (bis 16 Stück). Rechtsklick zündet alle im Umkreis von 256 Blöcken, Schleichen + Rechtsklick vergisst sie.
- **Rauchgranate**: Wird wie eine Handgranate geworfen und erzeugt nach 1,5 Sekunden 30 Sekunden lang eine dichte Rauchwolke. Soldaten und Geschütztürme sehen nicht durch den Rauch.

**Spionageflugzeug (U-2-artig)**
- Unbewaffneter Höhenaufklärer mit langen Gleiterflügeln: träge in den Kurven, leise, ohne Kondensstreifen. Bedienung wie beim Kampfjet.
- **Kleine Radarsignatur**: SAM-Stellungen und Radarstationen sehen es erst aus einem Viertel ihrer Reichweite und brauchen viel länger zum Aufschalten. Täuschkörper sind kaum nötig.
- **Eigenes Radar** mit 448 Blöcken Reichweite, auch nach unten bis zum Boden. Mit der Radarkarte (**V**) lassen sich Kontakte, SAM-Stellungen und Bodenpunkte markieren.
- Rechtsklick überträgt die gewählte Markierung auf einen **Zielspeicher** im Inventar, genau wie beim Satelliten-Terminal. Mittelklick markiert, was im Fadenkreuz liegt.

**Schwerer Bomber**
- Riesig, langsam und zäh, ohne Bordwaffen. Seine einzige Aufgabe ist der gezielte Abwurf schwerer Bomben. Ein Pilot ist zugleich Bombenschütze.
- Der Bombenschacht fasst 24 Bomben in drei Arten. Beladen: den Bomber mit Bomben rechtsklicken.
- Ein **Bombenzielgerät** im HUD zeigt den Aufschlagpunkt. Linksklick (halten) wirft einen **Bombenteppich**, Rechtsklick eine einzelne Bombe, **V** wechselt die Bombenart, **B** stößt Täuschkörper aus.
- Die Bomben schlagen weit vor und unter dem Flugzeug ein, der Aufschlagpunkt liegt deshalb oft außerhalb des Bildes. Das **Mausrad** zieht die Kamera weiter weg oder näher heran. **Z** schaltet die **Bombenvisier-Kamera** ein: Sie schwebt hinter und über dem Bomber und schaut auf den Aufschlagpunkt (Mausrad = Höhe). Gesteuert wird weiter wie gewohnt.
- **Riesenbombe**: eine gewaltige Explosion mit etwa 20 Blöcken Kraterdurchmesser.
- **Brandbombe**: kleinere Explosion, setzt Boden und alles darauf im Umkreis von 10 Blöcken in Brand.
- **Bunkerbrecher**: gräbt sich durch bis zu 16 Blöcke Gestein und geht erst tief unter der Erde los.

**A-10 Warthog (Erdkampfflugzeug)**
- Langsam (Höchsttempo etwa 105 km/h, der Kampfjet schafft 158), wendig und zäh: 160 Rumpf, Panzerung 10, Handfeuerwaffen richten nur 12 % ihres Schadens an. Fliegt wie der Kampfjet (Maus = Kurs, W/S = Schub). Weil er so langsam ist, kommt er gut auf dem Flugzeugträger zurecht: Der Hangar nimmt ihn mit Raketen, Bomben und Maverick auf und startet ihn wieder (Rechtsklick auf den Träger mit dem Flugzeug in der Hand, **V** wählt die Art).
- **Rotationskanone**: Linksklick halten. Die Läufe laufen erst an (etwa 0,4 Sekunden, das HUD zeigt den Anlauf), dann verlässt alle zwei Ticks eine Salve von 6 panzerbrechenden Granaten die Nase (zehn Salven pro Sekunde, 3 Schaden je Granate). Verbraucht .50 BMG, eine Patrone je Salve. Die Granaten haben eine eigene Schadensart (Bordkanone) und werden von Panzern und Fahrzeugen nicht wie Handfeuerwaffen abgeschwächt.
- **Rechtsklick** feuert die gewählte Waffe, **V** wechselt: Raketen (bis 14), Bomben (bis 8, mit Bombenzielgerät im HUD) und **Maverick-Lenkraketen** (bis 4). Beladen: das Flugzeug mit Raketen, Fliegerbomben oder Lenkraketen rechtsklicken. **B** stößt Täuschkörper aus. Ein Eisenblock repariert, Schleichen + leere Hand packt es mit der Ladung ein.
- **Maverick und Zielspeicher**: Die Rakete schaltet auf das Lebewesen oder Fahrzeug auf, das im Fadenkreuz liegt (Kegel von 5 Grad, 24 bis 240 Blöcke, Sichtlinie nötig; ein Rahmen im HUD zeigt die Aufschaltung, Mitglieder deines Teams werden übersprungen). Liegt nichts im Fadenkreuz, nimmt sie das Ziel vom **Zielspeicher** im Inventar (bis 380 Blöcke): Steht dort ein Fahrzeug oder Lebewesen in 10 Blöcken Umkreis, verfolgt sie es, sonst fliegt sie zum gespeicherten Punkt. Im HUD erscheint das gespeicherte Ziel als grüne Raute mit Entfernung. Ohne Speicher und ohne Aufschaltung fliegt sie geradeaus.
- Raketen, Bomben und Lenkraketen sind am Flugzeug unter den Flügeln zu sehen, solange sie geladen sind; die Läufe der Kanone drehen sich beim Feuern. Stürzt das Flugzeug ab oder wird zerstört, explodiert die Ladung mit.

**F-22 Raptor (Luftüberlegenheitsjäger)**
- Der schnellste und wendigste Jäger: Höchsttempo etwa 194 km/h (der Kampfjet schafft 158), kurzer Start, sehr enge Kurven, aber nur 110 Rumpf (Panzerung 6). Fliegt wie der Kampfjet (Maus = Kurs, W/S = Schub), hat die Bordkanone (.50 BMG, Linksklick halten) und **B** stößt Täuschkörper aus. Raketen und Bomben für Bodenziele hat er bewusst nicht: Er ist ein reiner Luftjäger.
- **Tarnkappenform**: Seine Radarsignatur beträgt nur ein Drittel (Faktor 0,35). Radarstationen, Radarfahrzeuge, die Radare anderer Jets, SAM-Stellungen und Schiffe sehen ihn erst auf ein Drittel ihrer Reichweite, und Abwehrstellungen brauchen etwa dreimal so lang zum Aufschalten. Anders als der B-2 ist er nicht unsichtbar.
- **Luft-Luft-Lenkraketen** (in zwei inneren Schächten an der Rumpfunterseite): **6 AIM-120** (Radar, bis 320 Blöcke Aufschaltung) und **2 AIM-9** (Wärmesucher, bis 170 Blöcke). **V** wählt die Art, **Rechtsklick** feuert auf das aufgeschaltete Ziel. Ohne feste Aufschaltung fliegt keine Rakete ab.
- **Aufschalten**: Das Radar sucht in einem Kegel um die Nase (AIM-120: 22 Grad, 320 Blöcke; AIM-9: 36 Grad, 170 Blöcke, es braucht freie Sicht). Das HUD zeigt den Suchkegel als Ring, alle Flugzeuge, Drohnen und fliegenden Monster in Radarreichweite als Rauten mit Entfernung (Freunde, Besatzung und Mitglieder deines Teams werden übersprungen), und um das Ziel im Kegel einen Rahmen mit Fortschrittsbalken. Die Aufschaltung dauert bei der AIM-120 etwa 1,5 Sekunden, bei der AIM-9 etwa 0,7 Sekunden (bei kleiner Signatur entsprechend länger). Ein langsamer Piepton wird schneller und bei fester Aufschaltung **schrill**. Das Ziel darf aus dem Kegel wandern (bis zu 1,6-facher Winkel), ohne dass die Aufschaltung reißt. Unter 24 Blöcken ist das Ziel zu nah für die Raketen, dort bleibt die Kanone. Ein Ziel, das dich anpeilt, löst bei Spielern die **Raketenwarnung** aus (ab 40 % Aufschaltung der Radarrakete).
- **Raketen**: Die AIM-120 beschleunigt auf etwa 280 km/h, fliegt gut 600 Blöcke weit und lenkt mit einer Näherungszündung ein. Die AIM-9 ist kürzer (etwa 370 Blöcke), aber noch wendiger. Beide können von **Täuschkörpern abgelenkt** werden (der Wärmesucher der AIM-9 fällt leicht auf Flares herein, die Radarrakete AIM-120 deutlich seltener), verbrauchen ihren Schub und trudeln dann ab. Wer einem Radarlock entkommen will, löst Flares aus (**B**) und dreht ab. Schaden: AIM-120 62 gegen Flugzeuge, AIM-9 46, gegen Lebewesen deutlich weniger. Eine Rakete hält die Chunks um sich geladen, damit sie auch weit weg ihr Ziel erreicht.
- **Beladen**: AIM-120 oder AIM-9 auf das Flugzeug rechtsklicken, Eisenblock repariert, Schleichen + leere Hand packt es samt Raketen ein. Raketen und Bomben für den Kampfjet passen nicht.
- **Träger und Basis**: Der Flugzeugträger nimmt ihn als sechste Art in den Hangar (inklusive Raketen). In der Militärbasis stehen zwei Raptoren mit Pilot im Jägerhangar; sie starten beim Alarm mit den anderen und schießen auf Feinde zuerst mit Raketen auf Distanz (Radarrakete ab 110 Blöcke, darunter Wärmesucher), dann mit der Kanone.
- **Ehrlich dazu**: Die große Reichweite hilft nur, solange die Gegend zwischen Jäger und Ziel geladen ist (Radar und Raketen arbeiten mit geladenen Entitäten). Mit der normalen Sichtweite sind etwa 160 Blöcke sicher, die Rakete selbst hält den Weg offen.

**B-2 Spirit (Tarnkappenbomber)**
- Ein Nurflügler, 20 Blöcke breit: fliegt hoch und leise (keine Kondensstreifen, Höchsttempo etwa 108 km/h, träge in den Kurven) und hat **keine Radarsignatur**. Radarstationen, Radarfahrzeuge, die Radare anderer Flugzeuge, SAM-Stellungen, Flugabwehr-Fahrzeuge, Kriegsschiffe und feindliche NPC-Jäger erfassen ihn nie und können ihn nicht aufschalten. Auf dem Satellitenbild und im Radar taucht er nicht auf. Normale Geschosse treffen ihn trotzdem (120 Rumpf, Panzerung 6). Er hat keine Bordwaffen, keine Täuschkörper und landet nicht auf dem Träger; eine Piste braucht er.
- **Gelenkte Atombombe**: Der Schacht fasst 2 (Laden: den Bomber mit der Bombe rechtsklicken). Mit **V** öffnet sich die **Satellitenansicht**, ein Aufklärungsbild des Gebiets um das Flugzeug (wie vom Satelliten-Terminal, aber ohne Satelliten im Orbit, Sichtweite 1600 Blöcke). Ein Klick auf die Karte wählt das Ziel, der blaue Kreis zeigt die Reichweite der Bombe (3 Blöcke je Block Flughöhe über dem Ziel, höchstens 1500), der rote Kreis den Mindestabstand von 150 Blöcken (Druckwelle). Der rote Knopf wirft ab (zur Sicherheit zweimal klicken, mindestens 60 Blöcke über dem Boden).
- Nach dem Abwurf folgt die Karte der Bombe: Sie fällt kurz frei, steuert dann mit begrenzter Kurvenrate ins Ziel (bis 2,3 Blöcke je Tick) und explodiert am Boden, im Wasser oder am Ziel. **Ein Klick auf die Karte lenkt sie um**, solange das Ziel in Reichweite bleibt; kurz vor dem Ziel zoomt die Ansicht von selbst ein. Während die Ansicht offen ist, hält das Flugzeug Kurs und Höhe selbst. Die Bombe wird von keiner Luftabwehr verfolgt.
- Die Explosion ist die gleiche Atomexplosion wie beim ICBM (Krater, Druckwelle, Feuerball, Pilz, Fallout). Die Spielregel `militarymod:nuke_block_damage` (Standard: an) schaltet den Blockschaden für beide aus: Druckwelle, Feuerball und Fallout bleiben, aber es gibt keinen Krater und keine versengte Erde.

**Transportflugzeug (C-130-artig)**
- Dickes, träges Frachtflugzeug mit Heckrampe, **ohne Bordwaffen**: Höchsttempo etwa 76 km/h, es hebt schon ab etwa 32 km/h ab und verliert unter 22 km/h den Auftrieb. 180 Rumpf, Panzerung 6, Handfeuerwaffen richten nur ein Viertel ihres Schadens an. Fliegt wie der Kampfjet (Maus = Kurs, W/S = Schub), **B** stößt Täuschkörper aus. Der Rumpf ist innen hohl: Du siehst Bänke, Laderaum und die Besatzung.
- **Plätze (14)**: Rechtsklick auf das Flugzeug setzt dich auf den nächsten freien Platz, zuerst Pilot, dann Kopilot, dann 12 Truppensitze im Laderaum. Nur der Pilot steuert. Deine **Soldaten im Folgen-Modus** (Befehlstablet) im Umkreis von 18 Blöcken steigen mit dem ersten Spieler zu, solange die Rampe geschlossen ist. Schleichen + Soldat-Item auf das leere Flugzeug setzt wie bei den Jets einen Soldaten als (unbewaffneten) Piloten ans Steuer.
- **Rampe (V, nur der Pilot)**: öffnet und schließt die Heckrampe (kurze Animation). Offen am Boden steigen die Soldaten hinten aus, einer nach dem anderen. Offen in der Luft (ab 12 Blöcken über dem Boden) leuchtet das **grüne Licht** im HUD, und die Soldaten **springen im Abstand von etwa einer drittel Sekunde** ab, der hinterste zuerst. Der Fallschirm öffnet sich von selbst. Wer als Spieler in der Luft raus will, braucht die offene Rampe (sonst bleibt er sitzen), dann: Schleichen = Absprung.
- **Fallschirm**: Du steuerst ihn mit der Maus, **W** gleitet schneller (etwa 30 km/h, sinkt 5,4 m/s), **S** bremst (sinkt nur 2,4 m/s), kurz über dem Boden hilft Schleichen beim Absteigen. Die Landung kostet keinen Fallschaden. Mitten in der Luft lässt der Schirm dich nicht los, erst kurz über dem Boden.
- **Fracht**: Schleichen + Rechtsklick mit einem Gegenstand in der Hand lädt den ganzen Stapel in den Laderaum (6 Plätze, jeder Stapel ein Platz), auch Fahrzeuge, Geschütze und Kisten. Schleichen + leere Hand lädt den zuletzt geladenen Stapel wieder aus. **Der Pilot wirft die Fracht mit Rechtsklick ab**, solange die Rampe offen ist und das Flugzeug fliegt: Sie hängt an einem Container-Fallschirm und wird nach der Landung aufgestellt, als hättest du das Item auf den Boden gerechtsklickt (Jeep, Panzer, Geschütz, Kiste); bleibt ein Rest vom Stapel übrig, liegt er daneben. Stürzt das Flugzeug ab, fällt die Fracht heraus.
- Ein Eisenblock repariert (25 Rumpf), Schleichen + leere Hand packt das leere Flugzeug (ohne Fracht und Besatzung, mindestens halber Rumpf) wieder ein. Der Flugzeugträger nimmt es nicht auf.
- **Fallschirm-Rucksack**: In der Hand im freien Fall rechtsklicken öffnet einen Fallschirm (auch ohne Flugzeug, nicht mit Elytren), danach 3 Sekunden Pause.

**Drohnen**
- Rechtsklick mit der Drohne startet sie vor dir, und du schaust durch ihre Kamera. Dein Körper steht währenddessen still und schutzlos da: Nimmt er Schaden, bricht die Verbindung ab, die Drohne schwebt dann auf der Stelle.
- Steuerung: **WASD** fliegen, **Leertaste / Schleichen** hoch und runter, **Sprint** Turbo, **R** zurück in den eigenen Körper (die Drohne schwebt). Ein Rechtsklick auf die Drohne übernimmt sie wieder, Schleichen + Rechtsklick packt sie ein.
- Das Signal wird mit der Entfernung schwächer (Bildrauschen). Außerhalb der Reichweite reißt die Verbindung ab.
- **Aufklärungsdrohne**: langsam und leise, 5 Minuten Akku, 300 Blöcke Reichweite. Linksklick markiert, was die Kamera sieht: Lebewesen leuchten für alle sichtbar, und der Punkt landet auf dem Zielspeicher im Inventar.
- **Kamikaze-Drohne**: schnell, 100 Sekunden Akku, 220 Blöcke Reichweite. Sie fliegt dorthin, wohin du schaust, und explodiert beim Aufprall, bei Linksklick oder wenn der Akku leer ist (Stärke 3,5). Sie unterscheidet nicht zwischen Freund und Feind.
- **Falken-Drohne** (Loitering-Munition): ein kleines Starrflügel-Flugzeug, das nur vom Raketen-LKW startet (Falken-Drohne auf den LKW rechtsklicken = laden, als Fahrer im Stand rechtsklicken = abschießen). Ein Booster schiebt sie 16 Ticks lang vom Gleis (in der Zeit lässt sie sich noch nicht lenken), dann steuerst du sie über die Kamera. Sie schwebt nie, sondern fliegt immer nach vorn: Reisetempo 2,8 Blöcke pro Tick (200 km/h), mit **W** Turbo 3,8 (275 km/h), mit **S** gebremst 1,6 (115 km/h); zum Vergleich: der Kampfjet schafft 2,2. Sie folgt deiner Blickrichtung, aber nur mit begrenzter Kurvenrate (je schneller, desto weiter die Kurven), also früh lenken. 45 Sekunden Treibstoff (Turbo verbraucht doppelt), 450 Blöcke Reichweite, gemessen ab dem Startpunkt. Damit die Welt um die Drohne herum geladen bleibt, fliegt dein Körper unsichtbar und unverwundbar mit (wie ein Zuschauer, der durch ein anderes Wesen schaut); der LKW bleibt stehen. Sobald der Flug endet (Aufprall, Zündung, **R**, Signalverlust), bist du wieder am Startpunkt und sitzt im LKW. Sie explodiert beim Aufprall, bei Linksklick oder wenn der Treibstoff leer ist (Stärke 5, Freund wie Feind). **R** gibt sie frei: Dann kreist sie langsam in 10 bis 40 Blöcken Höhe, bis der Treibstoff leer ist, Rechtsklick auf sie übernimmt sie wieder, Schleichen + Rechtsklick packt sie ein. Der LKW ignoriert deine Fahrtasten, solange du die Drohne fliegst.
- **USB-Funke (Modelcraft RC-Flugsimulator VII)**: Aufklärer, Kamikaze und Falke lassen sich mit dem USB-Sender fliegen, Tastatur und Maus bleiben daneben nutzbar. Der Sender meldet sich als normaler HID-Joystick, es ist kein Treiber nötig (Windows und Mac). Minecraft liest ihn über SDL3. Beim ersten Mal die Taste **K** drücken (änderbar unter Steuerung, Kategorie des Mods): Der Assistent erkennt die Achsen selbst, du bewegst nur nacheinander Gas, Seitenruder, Höhenruder und Querruder, optional den CH5-Drehknopf und den CH6-Schalter, und er misst Mitte und Anschläge und erkennt die Richtung. Danach zeigt die Übersicht Live-Balken zum Testen, pro Kanal gibt es **Invertiert** und **Neu**, dazu Totzone, Expo und Tempo. Gespeichert wird in `config/militarymod-controller.json`; bei mehreren Geräten wählt **Nächstes Gerät** den Sender.
  - **Modus 2**, links Gas und Seitenruder, rechts Höhenruder und Querruder. **Aufklärer**: Gas steigt und sinkt (Mitte hält die Höhe), Seitenruder dreht, Höhenruder fliegt vor und zurück, Querruder seitwärts, CH5 neigt die Kamera (die Maus geht weiter). **Kamikaze**: Gas ist das Tempo (ganz unten schwebt sie), Seitenruder dreht, Höhenruder neigt die Nase (sie fliegt, wohin die Nase zeigt), Querruder seitwärts. **Falke**: Gas unten bremst, Mitte reist, oben Turbo, Querruder und Seitenruder lenken, Höhenruder neigt die Nase.
  - **CH6-Schalter**: Jedes Umlegen markiert ein Ziel (Aufklärer) oder zündet den Sprengkopf (Kamikaze, Falke). Die Stellung beim Start der Verbindung zählt nicht. **R** und Rechtsklick auf die Drohne gelten wie sonst. Im HUD steht „USB-Funke aktiv“, solange der Sender erkannt und kalibriert ist.
  - **Wenn die Drohne von allein wegzieht**: Die Knüppel federn bei billigen Sendern nie genau in die Mitte (Trimmschieber, müde Federn). Deshalb misst das Spiel beim Start jeder Verbindung eine halbe Sekunde lang, wo Seitenruder, Höhenruder und Querruder ruhen, und nimmt diese Stelle für den Flug als Mitte (das HUD sagt dann „Mitte der Knüppel neu gemessen“; Knüppel dabei nicht anfassen). Dazu ist die Totzone jetzt 10 %. Der Gas-Knüppel federt nicht zurück und ist darum **gesperrt**, bis er einmal in der Mitte war (Aufklärer, Falke) bzw. ganz unten (Kamikaze): so sinkt oder rast nichts von allein. In der Übersicht (**K**) setzt **Mitte setzen** die Mitte dauerhaft, wo die Knüppel gerade ruhen.
  - **Springt die Anzeige beim Kalibrieren auf die andere Seite?** Manche Sender melden ihre Achsen als vorzeichenbehaftet, obwohl sie vorzeichenlose Bytes schicken: Der Wert springt dann mitten im Weg eines Knüppels von einem Ende zum anderen. Der Assistent erkennt solche Sprünge beim Kalibrieren, schneidet den Kreis der Werte an einer ungenutzten Stelle auf (`wrap` in `config/militarymod-controller.json`) und rechnet den Sprung heraus. Eine ältere Kalibrierung ohne `wrap` einmal mit **Neu kalibrieren** (oder **Neu** beim betroffenen Kanal) erneuern.
  - **Der Sender „ART TECH GAME.“ wird Byte für Byte gelesen**: Seine Beschreibung gibt den Wertebereich der Achsen falsch an (255 in einem Byte, also −1 mit Vorzeichen). Unter macOS liest SDL die Werte deshalb mit Vorzeichen: Sie springen genau in der Mitte der Knüppelwege (dort, wo die Federn ruhen), und SDL rechnet sie auf die bisher gesehenen Grenzen um, sodass dasselbe Byte bei jedem Start etwas anderes ergibt. Darum öffnet das Spiel diesen Sender selbst über SDLs HID-Zugriff und liest die sechs Bytes jedes Berichts ungeändert (0 bis 255 gleichmäßig auf −1 bis +1). In der Übersicht (**K**) steht dann „[HID]“ hinter dem Gerätenamen. Gelingt das Öffnen nicht (z. B. keine Berechtigung), nimmt das Spiel wie bei allen anderen Geräten SDLs Joystickwerte. Eine Kalibrierung, die mit der anderen Quelle gemacht wurde (`source` in `config/militarymod-controller.json`), passt nicht mehr: Der Assistent startet dann beim Öffnen der Übersicht von selbst.
- **Abschießen**: Alle Drohnen sind normale Ziele mit wenig Leben (Aufklärer 8, Kamikaze 4, Falke 6), Gewehre und Bordwaffen treffen sie. Flugabwehr (SAM-Stellung, Flugabwehr-Fahrzeug, Schiffs-SAM) nimmt sie ab 2 Blöcken über dem Boden aufs Korn, mit denselben Modi wie bei Flugzeugen: Im Standardmodus bleiben Drohnen des Besitzers, der Besatzung und des Teams verschont, „nur fliegende Monster“ ignoriert sie, „alles in der Luft“ schießt auch auf eigene. Raketenabwehr (Batterie, Fahrzeug, Schiff) fängt scharfe Kamikaze-Drohnen und Falken ab, die jemand steuert und die auf sie zufliegen (bis 110 Blöcke). Die Falke ist dafür sehr schnell und wendig: Abfangraketen und SAMs kommen oft zu spät. Eine abgeschossene Kamikaze-Drohne oder Falke explodiert dort, wo sie getroffen wird.

**Artillerie (Mörser und Haubitze)**
- Die Geschütze schießen auf das Ziel vom **Zielspeicher**, egal ob es Radar, Satellit, Spionageflugzeug, Drohne oder Laser markiert hat: Aufstellen (Item auf den Boden rechtsklicken), mit einem Zielspeicher im Inventar **rechtsklicken** (übernimmt das neue Ziel), mit Granaten **rechtsklicken** (lädt), mit **leerer Hand rechtsklicken** (Feuer!). Schleichen + leere Hand packt das Geschütz samt Granaten wieder ein, ein Eisenblock repariert es.
- Das Geschütz schwenkt erst auf das Ziel und schießt, sobald das Rohr sitzt und nachgeladen ist. Befehlsblöcke können es mit `/data merge entity @e[type=militarymod:mortar,limit=1] {Fire:1b}` feuern lassen.
- **Mörser**: leicht, 24 bis 170 Blöcke Reichweite, 6 Granaten, lädt in 3 Sekunden nach, Granaten fallen steil von oben. Nimmt **Mörsergranaten** (Sprengkraft etwa wie TNT) und **Mörser-Rauchgranaten** (breite Nebelwand, durch die Soldaten und Geschütztürme nicht sehen).
- **Haubitze**: schwer, 64 bis 420 Blöcke Reichweite, 4 Granaten, lädt in 7 Sekunden nach, verschießt die **105-mm-Granate** (große Explosion).
- Je weiter der Schuss, desto größer die Streuung. Die Flugzeit steigt mit der Entfernung (Mörser etwa 3 bis 6 Sekunden, Haubitze bis 10 Sekunden): Hör auf das Pfeifen. Ein Ziel weit weg von jedem Spieler wird trotzdem getroffen.
- Geschütze gehören dem Team dessen, der sie aufgestellt hat: Feindliche Soldaten greifen sie an, und nur das eigene Team darf sie bedienen. Geladene Granaten explodieren mit dem Geschütz.

## Rezepte der Großwaffen

Alle Rezepte des Mods schalten sich wie in Vanilla im Rezeptbuch der Werkbank frei, sobald du eine passende Zutat im Inventar hast: Mit Stahl siehst du Waffenlauf, Waffenmechanismus und Magazine, mit dem Waffenlauf die Waffen und den Kampfjet, und die Endgame-Rezepte tauchen erst auf, wenn du Netherstern, Netheritschrott, Enderauge oder Phantommembran hast. Alles auf einmal bekommst du mit `/recipe give @s *`. Die Freischaltungen liegen unter `data/militarymod/advancement/recipes` und werden mit `tools/gen_recipe_advancements.py` aus den Rezepten erzeugt.

- **Abfangrakete** (×4): Stahl, Elektronik, Schwarzpulver
- **Raketenabwehr-Batterie**: Stahl, Beobachter, Elektronik, Komparator, 3 Eisenblöcke
- **Raketen-LKW**: Stahl, Startrampe, Elektronik, Schmelzofen, 3 Eisenblöcke
- **Atomsprengkopf**: Netherstern, 2 Netheritbarren, 2 Eisenblöcke, 4 TNT
- **Interkontinentalrakete**: Atomsprengkopf, 2 ballistische Raketen, Elektronik, Stahl
- **ICBM-Startkomplex**: 5 Eisenblöcke, Elektronik, 2 Startrampen, Kommandozentrale
- **Raketensilo**: 4 Obsidian, Elektronik, 2 Startrampen, Kommandozentrale, Eisenblock
- **Spionagesatellit**: 2 Tageslichtsensoren, Fernrohr, 2 Elektronik, Enderauge, ballistische Rakete
- **Satelliten-Terminal**: 3 Glasscheiben, 2 Elektronik, Enderauge, 2 Stahl, Diamant
- **Kampfsatellit**: 2 Diamanten, Netheritbarren, 2 Elektronik, Spionagesatellit, Leuchtfeuer
- **Anti-Satelliten-Rakete**: Enderauge, 2 Elektronik, 3 Stahl, ballistische Rakete
- **Radarstation**: 4 Stahl, Blitzableiter, 2 Elektronik, Kompass, Eisenblock
- **Langstreckenradar**: 2 Radarstationen, 2 Elektronik, 2 Stahl, 3 Eisenblöcke
- **Geschützturm**: 4 Stahl, Waffenlauf, 2 Elektronik, Beobachter, Eisenblock
- **Kampfjet**: Elektronik, 2 Stahl, Eisenblock, 2 Schmelzöfen, Waffenlauf
- **Fliegerbombe** (×2): Stahl, 2 TNT
- **Dampfkatapult** (×4): 2 Stahl, Kolben, 3 Eisenbarren
- **Flugzeugträger**: 2 Stahl, Radarstation, 2 Dampfkatapulte, Eichenboot, 3 Eisenblöcke
- **Gunship**: 2 Stahl, Radarstation, 2 Kampfjets, Eisenblock, 2 Waffenläufe, Kommandozentrale
- **Kampfhubschrauber**: 2 Eisenblöcke, Stahl, 2 Elektronik, Hochofen, 2 Raketen, Waffenlauf
- **Flugabwehrrakete** (×2): 3 Stahl, Elektronik, 2 Schwarzpulver, TNT
- **SAM-Stellung**: 2 Stahl, Radarstation, 2 Elektronik, Kolben, 3 Eisenblöcke
- **Jagdbomber**: 3 Elektronik, Radarstation, 2 Stahl, Kampfjet
- **Team-Abzeichen**: Papier, Stahl, roter Farbstoff, blauer Farbstoff
- **Befehlstablet**: 4 Stahl, Elektronik, 2 Glasscheiben, Kompass, Diamant
- **Rekrut** (Schütze, MG-Schütze, Scharfschütze, Sanitäter): Papier, Brot, Eisenbarren, Stahl und je nach Rolle die passende Munition (5,56 mm, 9 mm, .50 BMG) sowie Fernrohr (Scharfschütze) oder goldener Apfel (Sanitäter)
- **Tretmine** (×2): 2 Eisenbarren, Steindruckplatte, 2 Stahl, TNT
- **Claymore-Mine**: 4 Eisenbarren, Stahl, 2 Schwarzpulver, TNT
- **C4-Ladung** (×2): 4 Stahl, 2 Schwarzpulver, 2 TNT, Elektronik
- **Funkzünder**: 4 Stahl, Elektronik, Redstone, Steinknopf
- **Zielspeicher**: 2 Stahl, Elektronik, 2 Papier, Redstone
- **Rauchgranate** (×2): 3 Stahl, Eisenbarren, 2 Holzkohle, Schwarzpulver
- **Raketenabwehr-Fahrzeug**: 2 Stahl, Raketenabwehr-Batterie, 2 Elektronik, Hochofen, 3 Eisenblöcke
- **Flugabwehr-Fahrzeug**: 2 Stahl, SAM-Stellung, 2 Elektronik, Hochofen, 3 Eisenblöcke
- **Selbstfahrhaubitze**: 2 Waffenläufe, Haubitze, 2 Elektronik, Hochofen, 3 Eisenblöcke
- **Truppentransporter**: 5 Stahl, Waffenlauf, 2 Eisenblöcke, Hochofen
- **Radar-/Kommandofahrzeug**: 2 Stahl, Radarstation, Kommandozentrale, Hochofen, Elektronik, 3 Eisenblöcke
- **Aufklärungs-Jeep**: Waffenlauf, Fernrohr, Elektronik, 2 Stahl, Schmelzofen, 2 Eisenbarren
- **Jagdpanzer**: 2 Stahl, Waffenlauf, 2 Elektronik, Hochofen, 3 Eisenblöcke
- **Panzerbrechende Granate** (×2): 2 Stahl, 2 Schwarzpulver, Kupferbarren
- **Schnellboot**: 5 Stahl, 2 Eisenbarren, Elektronik
- **Spionageflugzeug**: 4 Phantommembranen, Radarstation, 2 Elektronik, Kampfjet
- **Schwerer Bomber**: 5 Eisenblöcke, 2 Kampfjets, Glocke, Stahl
- **B-2 Spirit**: 4 schwarzer Beton, Elektronik, 2 Stahl, Schwerer Bomber, Spionageflugzeug
- **Gelenkte Atombombe**: Atomsprengkopf, Riesenbombe, 2 Elektronik, 3 Stahl
- **Transportflugzeug**: 4 Eisenblöcke, 3 Stahl, Kampfjet, Elektronik
- **Fallschirm-Rucksack**: 3 weiße Wolle, 3 Faden, Leder
- **A-10 Warthog**: 2 Eisenblöcke, 3 Stahl, 2 Waffenläufe, Kampfjet, Elektronik
- **F-22 Raptor**: 2 schwarzer Beton, Radarstation, 2 Stahl, Kampfjet, 3 Elektronik
- **AIM-120** (×2): 3 Stahl, 3 Elektronik, TNT
- **AIM-9** (×2): 3 Stahl, Elektronik, TNT, 2 Schwarzpulver
- **Riesenbombe**: 4 Stahl, Eisenblock, 3 TNT, Netherit-Splitter
- **Brandbombe** (×2): 4 Stahl, Lohenpulver, 3 Feuerkugeln, TNT
- **Bunkerbrecher**: 4 Stahl, Diamant, TNT, 2 Eisenblöcke, Schwarzpulver
- **Aufklärungsdrohne**: 2 Eisenbarren, Elektronik, 2 Stahl, Fernrohr, Redstone-Block
- **Kamikaze-Drohne**: Aufklärungsdrohne, TNT
- **Falken-Drohne**: 4 Stahl, 2 Elektronik, 2 Raketen, Kamikaze-Drohne
- **Zerstörer**: 2 Stahl, 105-mm-Granate, 2 Elektronik, Eichenboot, 3 Eisenblöcke
- **Raketenkreuzer**: 2 Radarstationen, Marschflugkörper, 2 Stahl, Zerstörer, 3 Eisenblöcke
- **Raketen-U-Boot**: 2 Stahl, ballistische Rakete, 2 Elektronik, Zerstörer, 3 Eisenblöcke
- **U-Jagd-Boot**: 2 Stahl, Elektronik, 2 Torpedos, Schnellboot, 3 Eisenblöcke
- **Torpedo** (×2): 4 Stahl, Elektronik, TNT, Eisenbarren
- **Seemine** (×2): 2 Stahl, 2 TNT, 2 Eisenbarren, Steindruckplatte
- **Fahrender Flugzeugträger**: 2 Elektronik, Kampfjet, Flugzeugträger (Bauwerk), 5 Eisenblöcke
- **Mörser**: Waffenlauf, Waffenmechanismus, 5 Stahl
- **Haubitze**: 3 Stahl, 2 Waffenläufe, Waffenmechanismus, 2 Eisenblöcke, Elektronik
- **Mörsergranate** (×3): Stahl, 2 Schwarzpulver, TNT, Kupferbarren
- **Mörser-Rauchgranate**: Mörsergranate, Rauchgranate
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

### Automatischer Build auf GitHub

Bei jedem Push, jedem Pull Request und nach jedem Merge baut GitHub Actions die Mod automatisch
(Workflow `.github/workflows/build.yml`, Java 25). So findest du die fertige `.jar`:

1. Auf GitHub den Reiter **Actions** öffnen und den gewünschten Lauf anklicken (grüner Haken = Build hat geklappt).
2. Ganz unten im Abschnitt **Artifacts** auf `militarymod-<Commit>` klicken. Das ist ein ZIP, in dem die `.jar` steckt.

Die Artifacts bleiben 30 Tage lang erhalten. Einen Build kannst du auch von Hand starten: **Actions → Build → Run workflow**.

### Releases mit der fertigen Mod

Damit die `.jar` dauerhaft herunterladbar bleibt, legt der Workflow automatisch ein **Release** an
(auf GitHub rechts auf der Startseite des Repos unter **Releases**, direkt als `.jar`, kein ZIP):

- **Nach jedem Merge auf `main`** entsteht ein Vorab-Release (*Pre-release*) namens `Build <Nummer>` mit der Jar
  `militarymod-<Version>-build<Nummer>.jar`. Die Nummer zählt die Commits auf `main` und wird mit jedem Merge größer.
- **Für eine richtige Version** reicht ein Tag, der mit `v` anfängt:

  ```bash
  git tag v1.0.1
  git push origin v1.0.1
  ```

  Dann wird die Mod mit genau dieser Version gebaut (`militarymod-1.0.1.jar`, Version `1.0.1`) und als normales Release
  `Militarymod 1.0.1` veröffentlicht. Das ist auch das Release, das GitHub als **Latest** anzeigt.
  Du kannst das Release auch selbst auf GitHub anlegen (**Releases → Draft a new release**, Tag `v1.0.1`),
  die Jar wird dann automatisch angehängt.

Die Texturen und JSON-Ressourcen werden mit Skripten erzeugt:

```bash
python3 tools/gen_textures.py
python3 tools/gen_resources.py
```

Die Soundeffekte (Drohnen, Triebwerke, Booster, Funk-Warntöne) sind selbst synthetisiert, nichts ist aufgenommen oder
fremd lizenziert. Sie entstehen mit `python3 tools/gen_sounds.py` (braucht numpy und ffmpeg mit libvorbis) und
stehen unter derselben MIT-Lizenz wie die Mod; Details in [docs/SOUNDS.md](docs/SOUNDS.md).

## Lizenz

MIT, siehe [LICENSE](LICENSE).
