# Soundeffekte

Alle Sounds der Mod unter `src/main/resources/assets/militarymod/sounds/` sind selbst erzeugt. Es gibt keine
Aufnahmen, keine Samples und keine fremden Dateien, also auch keine fremden Lizenzen: die Klänge werden in
`tools/gen_sounds.py` aus Sinus-Teiltönen, gefiltertem Rauschen und Impulsfolgen berechnet (numpy) und mit ffmpeg
(libvorbis) zu Mono-OGG kodiert. Lizenz: MIT wie der Rest der Mod.

`python3 tools/gen_sounds.py` erzeugt alle Dateien und `sounds.json` neu; mit Namen als Argument nur einzelne
Sounds, mit `--spectrograms ORDNER` zusätzlich ein Spektrogramm-Bild je Sound zur Kontrolle.

## Schleifen (Motoren, Tonhöhe nach Tempo)

Jede Schleife ist 2 Sekunden lang (der Hubschrauber 1,5) und lässt sich ohne Knacken wiederholen: jeder Ton hat
eine ganze Zahl von Schwingungen in der Schleife, das Rauschen wird zirkulär gefiltert. Die Mod ändert Tonhöhe
(0,5 bis 2,0) und Lautstärke jeden Tick mit dem Tempo des Fahrzeugs.

| Sound | Klang | Gespielt von |
| --- | --- | --- |
| `drone_recon_loop` | Quadcopter: vier leicht verstimmte Motoren (Schwebung), Luft, dünnes Fiepen | Aufklärungsdrohne |
| `drone_kamikaze_loop` | Zweitakt-Mopedmotor: unregelmäßige Zündimpulse durch Auspuff-Resonanzen, Propeller | Kamikaze-Drohne |
| `drone_falcon_loop` | kleines Strahltriebwerk: Verdichterpfeifen mit Seitenbändern, raues Brennkammerrauschen | Falke |
| `drone_wind_loop` | Fahrtwind an der Kamera | Pilot des Falken |
| `jet_engine_loop` | großes Turbofan: Rauschen, tiefes Grollen, Pfeifen | Jäger, Spionageflugzeug |
| `helicopter_rotor_loop` | Rotorblatt-Schläge, zehn pro Sekunde, Turbine, Heckrotor | Kampfhubschrauber |
| `gunship_engine_loop` | vier schwere Turboprops, die gegeneinander wandern | Gunship |

## Einzelsounds

`drone_spin_up` (Motoren starten), `drone_engine_start` (Reißleine, Husten, Motor springt an), `drone_spin_down`
(Drohne einpacken), `falcon_booster` (Raketenbooster beim Start vom LKW), `drone_hit` (Treffer, Metall),
`drone_crash` (Absturz), `drone_target_mark` (Ziel markiert), `drone_warhead_armed` (Sprengkopf scharf),
`drone_link_up` / `drone_link_weak` / `drone_link_lost` / `drone_battery_low` (Funk-Warntöne im Ohr des Piloten).

Wie weit ein Sound zu hören ist, steht pro Sound in `sounds.json` (`attenuation_distance`, erzeugt aus der Tabelle
`META` in `tools/gen_sounds.py`); Untertitel stehen in den Sprachdateien unter `subtitles.militarymod.*`.
