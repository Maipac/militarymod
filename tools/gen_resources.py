#!/usr/bin/env python3
"""Generates item models, lang files, recipes and data files for Military Arsenal."""
import json, os

BASE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources')
NS = 'militarymod'

def write(rel, obj):
    p = os.path.join(BASE, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', encoding='utf-8') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write('\n')

GUNS = ['pistol', 'smg', 'assault_rifle', 'shotgun', 'sniper_rifle', 'rocket_launcher', 'guided_missile_launcher']
OTHER = ['steel_ingot', 'gun_barrel', 'gun_mechanism', 'electronics', 'bullet_9mm', 'bullet_556', 'bullet_50bmg',
         'shotgun_shell', 'rocket', 'guided_missile', 'artillery_rocket', 'tank_shell', 'grenade', 'pistol_magazine',
         'smg_magazine', 'rifle_magazine', 'sniper_magazine', 'artillery_radio', 'tank',
         'cruise_missile', 'ballistic_missile', 'target_designator',
         'interceptor', 'missile_truck', 'nuclear_warhead', 'icbm',
         'spy_satellite', 'fighter_jet', 'aircraft_bomb', 'aircraft_carrier',
         'gunship', 'bofors_shell', 'howitzer_shell', 'sam_missile', 'strike_jet']

import v15  # teams, soldiers, mines, spy plane, bomber, drones
import v16  # warships
import v17  # convoy vehicles
import v18  # attack helicopter
import v19  # falcon loitering drone
import v20  # USB radio control (texts only)
import v21  # subtitles of the sound effects (texts only)
OTHER += v15.ITEMS + v16.ITEMS + v17.ITEMS + v18.ITEMS + v19.ITEMS + v20.ITEMS + v21.ITEMS

# --- models
write(f'assets/{NS}/models/item/gun.json', {
    "parent": "minecraft:item/generated",
    "display": {
        "thirdperson_righthand": {"rotation": [0, 90, 90], "translation": [0, 3, 1], "scale": [0.9, 0.9, 0.9]},
        "thirdperson_lefthand": {"rotation": [0, -90, -90], "translation": [0, 3, 1], "scale": [0.9, 0.9, 0.9]},
        "firstperson_righthand": {"rotation": [0, 100, 0], "translation": [0, 3, -1], "scale": [0.6, 0.6, 0.6]},
        "firstperson_lefthand": {"rotation": [0, -100, 0], "translation": [0, 3, -1], "scale": [0.6, 0.6, 0.6]}
    }
})
for n in GUNS + OTHER:
    parent = f'{NS}:item/gun' if n in GUNS else 'minecraft:item/generated'
    write(f'assets/{NS}/models/item/{n}.json', {"parent": parent, "textures": {"layer0": f"{NS}:item/{n}"}})
    write(f'assets/{NS}/items/{n}.json', {"model": {"type": "minecraft:model", "model": f"{NS}:item/{n}"}})

# --- lang
names = {
    'steel_ingot': ('Steel Ingot', 'Stahlbarren'),
    'gun_barrel': ('Gun Barrel', 'Waffenlauf'),
    'gun_mechanism': ('Firing Mechanism', 'Abzugsmechanik'),
    'electronics': ('Military Electronics', 'Militärelektronik'),
    'bullet_9mm': ('9mm Round', '9-mm-Patrone'),
    'bullet_556': ('5.56mm Round', '5,56-mm-Patrone'),
    'bullet_50bmg': ('.50 BMG Round', '.50-BMG-Patrone'),
    'shotgun_shell': ('12 Gauge Shell', 'Schrotpatrone (Kal. 12)'),
    'rocket': ('Rocket (RPG)', 'Rakete (Panzerfaust)'),
    'guided_missile': ('Guided Missile', 'Lenkflugkörper'),
    'artillery_rocket': ('Artillery Rocket', 'Artillerierakete'),
    'tank_shell': ('Tank Shell (120mm)', 'Panzergranate (120 mm)'),
    'grenade': ('Hand Grenade', 'Handgranate'),
    'pistol_magazine': ('Pistol Magazine', 'Pistolenmagazin'),
    'smg_magazine': ('SMG Magazine', 'MP-Magazin'),
    'rifle_magazine': ('Rifle Magazine (STANAG)', 'Gewehrmagazin (STANAG)'),
    'sniper_magazine': ('Sniper Magazine', 'Scharfschützenmagazin'),
    'pistol': ('Pistol', 'Pistole'),
    'smg': ('Submachine Gun', 'Maschinenpistole'),
    'assault_rifle': ('Assault Rifle', 'Sturmgewehr'),
    'shotgun': ('Combat Shotgun', 'Schrotflinte'),
    'sniper_rifle': ('Sniper Rifle (.50)', 'Scharfschützengewehr (.50)'),
    'rocket_launcher': ('Rocket Launcher', 'Raketenwerfer'),
    'guided_missile_launcher': ('Guided Missile Launcher', 'Lenkwaffensystem'),
    'artillery_radio': ('Artillery Field Radio', 'Artillerie-Funkgerät'),
    'tank': ('Main Battle Tank', 'Kampfpanzer'),
    'cruise_missile': ('Cruise Missile', 'Marschflugkörper'),
    'ballistic_missile': ('Ballistic Missile', 'Ballistische Rakete'),
    'target_designator': ('Laser Target Designator', 'Laser-Zielmarkierer'),
    'interceptor': ('Interceptor Missile', 'Abfangrakete'),
    'missile_truck': ('Mobile Missile Launcher', 'Raketen-LKW (mobiler Werfer)'),
    'nuclear_warhead': ('Nuclear Warhead', 'Atomsprengkopf'),
    'icbm': ('ICBM (Nuclear)', 'Interkontinentalrakete (nuklear)'),
    'spy_satellite': ('Spy Satellite (rocket)', 'Spionagesatellit (Trägerrakete)'),
    'fighter_jet': ('Fighter Jet', 'Kampfjet'),
    'aircraft_bomb': ('Aircraft Bomb', 'Fliegerbombe'),
    'aircraft_carrier': ('Aircraft Carrier', 'Flugzeugträger'),
    'gunship': ('Gunship', 'Gunship'),
    'bofors_shell': ('40 mm Shell', '40-mm-Granate'),
    'howitzer_shell': ('105 mm Shell', '105-mm-Granate'),
    'sam_missile': ('SAM Missile', 'Flugabwehrrakete'),
    'strike_jet': ('Strike Fighter', 'Jagdbomber'),
}
extra = {
    'itemGroup.militarymod.arsenal': ('Military Arsenal', 'Militär-Arsenal'),
    'block.militarymod.air_defense': ('Missile Defense Battery', 'Raketenabwehr-Batterie'),
    'block.militarymod.icbm_complex': ('ICBM Launch Complex', 'ICBM-Startkomplex'),
    'block.militarymod.launch_frame': ('Launch Tower Frame', 'Startturm-Gerüst'),
    'entity.militarymod.interceptor': ('Interceptor Missile', 'Abfangrakete'),
    'entity.militarymod.missile_truck': ('Mobile Missile Launcher', 'Raketen-LKW'),
    'tooltip.militarymod.missile.nuclear': ('Warhead: NUCLEAR – crater, fire storm, fallout', 'Sprengkopf: NUKLEAR – Krater, Feuersturm, Fallout'),
    'tooltip.militarymod.missile.icbm_hint': ('Only fits the ICBM launch complex', 'Passt nur auf den ICBM-Startkomplex'),
    'tooltip.militarymod.truck_hint1': ('Right-click on ground to deploy · right-click to board · missile on truck: load (2 slots)', 'Rechtsklick auf Boden: aufstellen · Rechtsklick: einsteigen · Rakete auf LKW: laden (2 Plätze)'),
    'tooltip.militarymod.truck_hint2': ('W/S drive · A/D steer · Left-click: fire control (stand still to launch)', 'W/S fahren · A/D lenken · Linksklick: Feuerleitstand (zum Starten anhalten)'),
    'tooltip.militarymod.truck_hint3': ('Iron block: repair · Sneak + empty hand: pack up', 'Eisenblock: reparieren · Schleichen + leere Hand: einpacken'),
    'hud.militarymod.truck': ('Rail: %s | %s · Left-click: fire control · Hull %s/%s', 'Schiene: %s | %s · Linksklick: Feuerleitstand · Panzerung %s/%s'),
    'hud.militarymod.slot.none': ('empty', 'leer'),
    'hud.militarymod.slot.cruise': ('Cruise', 'Marschflugkörper'),
    'hud.militarymod.slot.ballistic': ('Ballistic', 'Ballistisch'),
    'hud.militarymod.slot.icbm': ('ICBM', 'ICBM'),
    'message.militarymod.needs_icbm_complex': ('The ICBM only fits the ICBM launch complex', 'Die ICBM passt nur auf den ICBM-Startkomplex'),
    'message.militarymod.air_defense_status': ('Interceptors: %s / %s · protects %s blocks around', 'Abfangraketen: %s / %s · schützt %s Blöcke im Umkreis'),
    'message.militarymod.complex_no_space': ('Needs a free, level %1$s x %1$s area with %2$s blocks of height', 'Braucht eine freie, ebene Fläche von %1$s x %1$s und %2$s Blöcke Höhe'),
    'message.militarymod.icbm_countdown': ('☢ ICBM LAUNCH IN %s ☢', '☢ ICBM-START IN %s ☢'),
    'message.militarymod.icbm_launched': ('☢ Countdown running: %s ICBM on X %s Z %s – impact in about %ss', '☢ Countdown läuft: %s ICBM auf X %s Z %s – Einschlag in ca. %ss'),
    'message.militarymod.nuclear_alarm': ('☢ NUCLEAR MISSILE INBOUND – RUN! ☢', '☢ ATOMRAKETE IM ANFLUG – LAUF! ☢'),
    'message.militarymod.truck_busy': ('Launch rail is busy', 'Startschiene ist gerade in Betrieb'),
    'message.militarymod.truck_full': ('Both rails are loaded', 'Beide Plätze sind schon beladen'),
    'message.militarymod.truck_moving': ('Stop the truck before launching', 'Zum Starten muss der LKW stehen'),
    'screen.militarymod.console.icbm': ('☢ LAUNCH ICBM', '☢ ICBM STARTEN'),
    'screen.militarymod.console.icbm_confirm': ('CONFIRM: LAUNCH NUCLEAR MISSILE?', 'BESTÄTIGEN: ATOMRAKETE STARTEN?'),
    'screen.militarymod.console.icbm_title': ('ICBM LAUNCH CONTROL', 'ICBM-STARTKONTROLLE'),
    'screen.militarymod.console.truck_title': ('MOBILE LAUNCHER – FIRE CONTROL', 'RAKETEN-LKW – FEUERLEITSTAND'),
    'screen.militarymod.console.complex': ('ICBM launch complex · countdown 10 s', 'ICBM-Startkomplex · Countdown 10 s'),
    'screen.militarymod.console.truck': ('Launch rail with 2 slots · truck must stand still', 'Startschiene mit 2 Plätzen · LKW muss stehen'),
    'screen.militarymod.console.loaded_icbm': ('Ready: %s cruise · %s ballistic · %s ICBM', 'Einsatzbereit: %s Marschflugkörper · %s ballistisch · %s ICBM'),
    'block.militarymod.launch_pad': ('Missile Launch Pad', 'Raketen-Startrampe'),
    'block.militarymod.command_center': ('Missile Command Center', 'Raketen-Kommandozentrale'),
    'entity.militarymod.long_range_missile': ('Long-Range Missile', 'Langstreckenrakete'),
    'tooltip.militarymod.missile.range': ('Range: %s – %s blocks', 'Reichweite: %s – %s Blöcke'),
    'tooltip.militarymod.missile.warhead': ('Warhead strength: %s', 'Sprengkopf-Stärke: %s'),
    'tooltip.militarymod.missile.speed': ('Speed: %s blocks/s', 'Geschwindigkeit: %s Blöcke/s'),
    'tooltip.militarymod.missile.hint': ('Place on a launch pad, fire from a command center', 'Auf eine Startrampe setzen, von einer Kommandozentrale abfeuern'),
    'tooltip.militarymod.designator.target': ('Target: %s %s %s', 'Ziel: %s %s %s'),
    'tooltip.militarymod.designator.none': ('No target marked', 'Kein Ziel markiert'),
    'tooltip.militarymod.designator.hint': ('Hold right-click to aim, release to mark · Use on a command center', 'Rechtsklick halten zum Zielen, loslassen zum Markieren · Auf Kommandozentrale anwenden'),
    'message.militarymod.target_marked': ('Target marked: %s %s %s (%s blocks)', 'Ziel markiert: %s %s %s (%s Blöcke)'),
    'message.militarymod.target_transferred': ('Target transferred: X %s Z %s', 'Ziel übernommen: X %s Z %s'),
    'message.militarymod.target_saved': ('Target saved: X %s Z %s', 'Ziel gespeichert: X %s Z %s'),
    'message.militarymod.missiles_launched': ('%s missile(s) launched at X %s Z %s – impact in about %ss', '%s Rakete(n) gestartet auf X %s Z %s – Einschlag in ca. %ss'),
    'message.militarymod.out_of_range': ('Target out of range of the loaded missiles (%s blocks)', 'Ziel außerhalb der Reichweite der geladenen Raketen (%s Blöcke)'),
    'message.militarymod.no_missiles': ('No loaded launch pad in range', 'Keine geladene Startrampe in Reichweite'),
    'message.militarymod.air_raid': ('⚠ INCOMING MISSILE – TAKE COVER! ⚠', '⚠ RAKETENALARM – SOFORT IN DECKUNG! ⚠'),
    'screen.militarymod.console': ('MISSILE COMMAND', 'RAKETEN-KOMMANDOZENTRALE'),
    'screen.militarymod.console.position': ('Console: %s %s %s', 'Konsole: %s %s %s'),
    'screen.militarymod.console.pads': ('Launch pads within %2$s blocks: %1$s', 'Startrampen im Umkreis von %2$s Blöcken: %1$s'),
    'screen.militarymod.console.loaded': ('Ready: %s cruise · %s ballistic', 'Einsatzbereit: %s Marschflugkörper · %s ballistisch'),
    'screen.militarymod.console.target': ('Target coordinates', 'Zielkoordinaten'),
    'screen.militarymod.console.distance': ('Distance: %s blocks · flight time approx. %ss', 'Entfernung: %s Blöcke · Flugzeit ca. %ss'),
    'screen.militarymod.console.out_of_range': ('Distance: %s blocks – OUT OF RANGE', 'Entfernung: %s Blöcke – AUSSER REICHWEITE'),
    'screen.militarymod.console.invalid': ('Enter whole numbers for X and Z', 'Ganze Zahlen für X und Z eingeben'),
    'screen.militarymod.console.hint': ('Tip: use a target designator on the console', 'Tipp: Zielmarkierer auf die Konsole anwenden'),
    'screen.militarymod.console.save': ('Save target', 'Ziel speichern'),
    'screen.militarymod.console.fire_one': ('Launch one', 'Eine Rakete starten'),
    'screen.militarymod.console.salvo': ('SALVO (all)', 'SALVE (alle)'),
    'entity.militarymod.tank': ('Main Battle Tank', 'Kampfpanzer'),
    'entity.militarymod.rocket': ('Rocket', 'Rakete'),
    'entity.militarymod.guided_missile': ('Guided Missile', 'Lenkflugkörper'),
    'entity.militarymod.artillery_rocket': ('Artillery Rocket', 'Artillerierakete'),
    'entity.militarymod.tank_shell': ('Tank Shell', 'Panzergranate'),
    'entity.militarymod.grenade': ('Hand Grenade', 'Handgranate'),
    'key.category.militarymod.keys': ('Military Arsenal', 'Militär-Arsenal'),
    'hud.militarymod.tank': ('Cannon [Left-click] · Shells: %s · Hull %s/%s · Reload %ss', 'Kanone [Linksklick] · Granaten: %s · Panzerung %s/%s · Nachladen %ss'),
    'hud.militarymod.magazines': ('Magazines: %s', 'Magazine: %s'),
    'hud.militarymod.reserve': ('Reserve: %s', 'Reserve: %s'),
    'hud.militarymod.loaded': ('LOADED', 'GELADEN'),
    'hud.militarymod.unloaded': ('EMPTY – right-click / R to load', 'LEER – Rechtsklick / R zum Laden'),
    'hud.militarymod.magazine': ('Magazine %s / %s', 'Magazin %s / %s'),
    'key.militarymod.reload': ('Reload', 'Nachladen'),
    'death.attack.militarymod.bullet': ('%1$s was shot by %2$s', '%1$s wurde von %2$s erschossen'),
    'death.attack.militarymod.bullet.item': ('%1$s was shot by %2$s using %3$s', '%1$s wurde von %2$s mit %3$s erschossen'),
    'message.militarymod.empty': ('Empty! Press [R] to reload', 'Leer! [R] zum Nachladen'),
    'message.militarymod.no_magazine': ('No loaded %s in inventory', 'Kein gefülltes %s im Inventar'),
    'message.militarymod.no_ammo': ('No %s left', 'Keine %s mehr'),
    'message.militarymod.magazine': ('Magazine: %s / %s', 'Magazin: %s / %s'),
    'message.militarymod.loaded': ('Loaded', 'Geladen'),
    'message.militarymod.searching': ('Searching target...', 'Suche Ziel...'),
    'message.militarymod.locking': ('Locking %s ... %s%%', 'Erfasse %s ... %s%%'),
    'message.militarymod.locked': ('TARGET LOCKED: %s – release to fire', 'ZIEL ERFASST: %s – loslassen zum Feuern'),
    'message.militarymod.no_target': ('No target in range', 'Kein Ziel in Reichweite'),
    'message.militarymod.strike_confirmed': ('Fire mission confirmed: %s rockets on %s %s %s – impact in %ss!', 'Feuerauftrag bestätigt: %s Raketen auf %s %s %s – Einschlag in %ss!'),
    'message.militarymod.tank_fired': ('Shot! Shells left: %s', 'Schuss! Verbleibende Granaten: %s'),
    'message.militarymod.tank_too_damaged': ('Tank too damaged to pack up – repair it with iron blocks', 'Panzer zu beschädigt zum Einpacken – mit Eisenblöcken reparieren'),
    'message.militarymod.no_space': ('Not enough space here', 'Hier ist nicht genug Platz'),
    'tooltip.militarymod.ammo': ('Ammo: %s / %s', 'Munition: %s / %s'),
    'tooltip.militarymod.damage': ('Damage: %s', 'Schaden: %s'),
    'tooltip.militarymod.rate': ('Fire rate: %s/s (%s)', 'Feuerrate: %s/s (%s)'),
    'tooltip.militarymod.auto': ('full auto', 'Dauerfeuer'),
    'tooltip.militarymod.semi': ('semi auto', 'Einzelfeuer'),
    'tooltip.militarymod.range': ('Effective range: %s blocks', 'Effektive Reichweite: %s Blöcke'),
    'tooltip.militarymod.uses': ('Uses: %s', 'Benötigt: %s'),
    'tooltip.militarymod.reload_hint': ('Right-click: fire · R: reload · Sneak: aim', 'Rechtsklick: Feuern · R: Nachladen · Schleichen: Zielen'),
    'tooltip.militarymod.fill_hint': ('Right-click or R: fill with rounds from inventory', 'Rechtsklick oder R: mit Patronen aus dem Inventar füllen'),
    'tooltip.militarymod.loaded': ('Loaded', 'Geladen'),
    'tooltip.militarymod.unloaded': ('Not loaded', 'Nicht geladen'),
    'tooltip.militarymod.launcher_hint': ('Right-click: fire / load · Sneak: steadier aim', 'Rechtsklick: Feuern / Laden · Schleichen: ruhiger zielen'),
    'tooltip.militarymod.guided_hint': ('Hold right-click on a target to lock, release to fire', 'Rechtsklick auf Ziel halten zum Erfassen, loslassen zum Feuern'),
    'tooltip.militarymod.radio_hint': ('Right-click a location: call in a %s-rocket salvo', 'Rechtsklick auf Ort: Raketensalve (%s Raketen) anfordern'),
    'tooltip.militarymod.tank_hint1': ('Right-click on ground to deploy, right-click to board', 'Rechtsklick auf Boden: aufstellen, Rechtsklick: einsteigen'),
    'tooltip.militarymod.tank_hint2': ('W/S drive · A/D steer · Mouse aims turret · Left-click fires', 'W/S fahren · A/D lenken · Maus richtet Turm · Linksklick feuert'),
    'tooltip.militarymod.tank_hint3': ('Iron block: repair · Sneak + empty hand: pack up', 'Eisenblock: reparieren · Schleichen + leere Hand: einpacken'),
    # ---- v1.2
    'block.militarymod.missile_silo': ('Underground Missile Silo', 'Unterirdisches Raketensilo'),
    'block.militarymod.silo_part': ('Silo Structure', 'Silo-Bauteil'),
    'block.militarymod.sentry_turret': ('Sentry Turret', 'Automatischer Geschützturm'),
    'block.militarymod.radar_station': ('Radar Station', 'Radarstation'),
    'block.militarymod.satellite_terminal': ('Satellite Terminal', 'Satelliten-Terminal'),
    'block.militarymod.catapult': ('Steam Catapult', 'Dampfkatapult'),
    'entity.militarymod.fighter_jet': ('Fighter Jet', 'Kampfjet'),
    'entity.militarymod.aircraft_bomb': ('Aircraft Bomb', 'Fliegerbombe'),
    'entity.militarymod.gunship': ('Gunship', 'Gunship'),
    'entity.militarymod.bofors_shell': ('40 mm Shell', '40-mm-Granate'),
    'entity.militarymod.howitzer_shell': ('105 mm Shell', '105-mm-Granate'),
    'key.militarymod.gunship_seat': ('Gunship / destroyer: change seat', 'Gunship / Zerstörer: Platz wechseln'),
    'key.militarymod.ship_air_defense': ('Warship / anti-air vehicle: air-defence mode', 'Kriegsschiff / Flugabwehr-Fahrzeug: Luftabwehr-Modus'),
    'key.militarymod.gunship_autopilot': ('Gunship: autopilot', 'Gunship: Autopilot'),
    'gunship.militarymod.seat.0': ('Pilot', 'Pilot'),
    'gunship.militarymod.seat.1': ('25 mm Gatling', '25-mm-Gatling'),
    'gunship.militarymod.seat.2': ('40 mm Bofors', '40-mm-Bofors'),
    'gunship.militarymod.seat.3': ('105 mm howitzer', '105-mm-Haubitze'),
    'gunship.militarymod.seat.4': ('Fire control', 'Feuerleitstand'),
    'message.militarymod.gunship_seat': ('Station: %s', 'Platz: %s'),
    'message.militarymod.gunship_no_seat': ('All other stations are taken', 'Alle anderen Plätze sind besetzt'),
    'message.militarymod.gunship_autopilot_took_over': ('Autopilot took over – circling to the left', 'Autopilot übernimmt – fliegt eine Linkskurve um das Ziel'),
    'message.militarymod.gunship_autopilot_on': ('Autopilot on – orbiting to the left', 'Autopilot an – Linkskurve um das Ziel'),
    'message.militarymod.gunship_autopilot_off': ('Autopilot off', 'Autopilot aus'),
    'message.militarymod.gunship_autopilot_low': ('Autopilot needs at least %s blocks of altitude', 'Autopilot braucht mindestens %s Blöcke Höhe'),
    'message.militarymod.gunship_need_pilot': ('Nobody in the cockpit – the autopilot stays on', 'Niemand im Cockpit – der Autopilot bleibt an'),
    'message.militarymod.gunship_orbit_set': ('New orbit: X %s Z %s', 'Neuer Orbit: X %s Z %s'),
    'message.militarymod.gunship_out_of_arc': ('Out of the field of fire – the guns only cover the left side', 'Außerhalb des Schussfelds – die Geschütze decken nur die linke Seite ab'),
    'message.militarymod.gunship_stores': ('Gatling %s · Bofors %s · 105 mm %s · Rockets %s', 'Gatling %s · Bofors %s · 105 mm %s · Raketen %s'),
    'message.militarymod.gunship_empty.1': ('Gatling empty – right-click the gunship with .50 BMG rounds', 'Gatling leer – Gunship mit .50-BMG-Patronen rechtsklicken'),
    'message.militarymod.gunship_empty.2': ('Bofors empty – right-click the gunship with 40 mm shells', 'Bofors leer – Gunship mit 40-mm-Granaten rechtsklicken'),
    'message.militarymod.gunship_empty.3': ('Howitzer empty – right-click the gunship with 105 mm shells', 'Haubitze leer – Gunship mit 105-mm-Granaten rechtsklicken'),
    'message.militarymod.gunship_empty.4': ('No rockets – right-click the gunship with rockets', 'Keine Raketen – Gunship mit Raketen rechtsklicken'),
    'hud.militarymod.gunship.crew': ('crew %s/%s', 'Besatzung %s/%s'),
    'hud.militarymod.gunship.autopilot_on': ('AUTOPILOT · orbit X %s Z %s · altitude %s', 'AUTOPILOT · Orbit X %s Z %s · Höhe %s'),
    'hud.militarymod.gunship.autopilot_off': ('Autopilot off', 'Autopilot aus'),
    'hud.militarymod.gunship.ammo': ('Ammunition %s/%s', 'Munition %s/%s'),
    'hud.militarymod.gunship.range': ('Range %s m', 'Entfernung %s m'),
    'hud.militarymod.gunship.zoom': ('TV ×%s [mouse wheel]', 'TV ×%s [Mausrad]'),
    'hud.militarymod.gunship.reload': ('RELOADING', 'LÄDT'),
    'hud.militarymod.gunship.stabilized': ('ground-stabilised', 'bodenstabilisiert'),
    'hud.militarymod.gunship.orbit_marker': ('Orbit centre %s m', 'Orbit-Mitte %s m'),
    'hud.militarymod.gunship.out_of_arc': ('OUT OF FIELD OF FIRE – LOOK LEFT', 'AUSSERHALB SCHUSSFELD – NACH LINKS SCHAUEN'),
    'hud.militarymod.gunship.out_of_arc_rockets': ('ROCKETS CANNOT FIRE BACKWARDS', 'RAKETEN KÖNNEN NICHT NACH HINTEN'),
    'hud.militarymod.gunship.pilot': ('%s km/h · Y %s · Thrust %s%% · Hull %s/%s', '%s km/h · Y %s · Schub %s%% · Rumpf %s/%s'),
    'hud.militarymod.gunship.keys_pilot': ('W/S thrust · mouse steers · %2$s autopilot · %1$s change seat · right-click radar', 'W/S Schub · Maus lenkt · %2$s Autopilot · %1$s Platz wechseln · Rechtsklick Radar'),
    'hud.militarymod.gunship.keys_gunner': ('Left-click fire · mouse wheel zoom · %1$s change seat', 'Linksklick Feuer · Mausrad Zoom · %1$s Platz wechseln'),
    'hud.militarymod.gunship.keys_command': ('Left-click rocket · right-click radar · %2$s autopilot · %1$s change seat', 'Linksklick Rakete · Rechtsklick Radar · %2$s Autopilot · %1$s Platz wechseln'),
    'screen.militarymod.radar.gunship_title': ('GUNSHIP FIRE CONTROL %s %s %s', 'GUNSHIP-FEUERLEITUNG %s %s %s'),
    'screen.militarymod.radar.orbit_hint': ('Click on the scope: new orbit centre for the autopilot', 'Klick ins Radar: neues Orbit-Zentrum für den Autopiloten'),
    'hud.militarymod.slot.satellite': ('Satellite', 'Satellit'),
    'key.militarymod.jet_weapon': ('Jet: switch weapon', 'Jet: Waffe wechseln'),
    'hud.militarymod.jet': ('%s km/h · Y %s · Thrust %s%% · %s · Cannon %s · Hull %s/%s', '%s km/h · Y %s · Schub %s%% · %s · MG %s · Rumpf %s/%s'),
    'hud.militarymod.jet_weapon.0': ('Rockets %s [right-click]', 'Raketen %s [Rechtsklick]'),
    'hud.militarymod.jet_weapon.1': ('Bombs %s [right-click]', 'Bomben %s [Rechtsklick]'),
    'hud.militarymod.jet_stall': ('⚠ STALL – PUSH THE NOSE DOWN / MORE THRUST ⚠', '⚠ STRÖMUNGSABRISS – NASE RUNTER / MEHR SCHUB ⚠'),
    'hud.militarymod.scope_range': ('Range: %s m', 'Entfernung: %s m'),
    'hud.militarymod.scope_range_none': ('Range: ---', 'Entfernung: ---'),
    'hud.militarymod.scope_hint': ('Mouse wheel: zoom', 'Mausrad: Zoom'),
    'message.militarymod.jet_weapon.0': ('Weapon: rockets', 'Waffe: Raketen'),
    'message.militarymod.jet_weapon.1': ('Weapon: bombs', 'Waffe: Bomben'),
    'message.militarymod.jet_empty.0': ('No rockets loaded – right-click the jet with rockets', 'Keine Raketen geladen – Jet mit Raketen rechtsklicken'),
    'message.militarymod.jet_empty.1': ('No bombs loaded – right-click the jet with aircraft bombs', 'Keine Bomben geladen – Jet mit Fliegerbomben rechtsklicken'),
    'message.militarymod.jet_bomb_away': ('Bomb away – %s/%s left', 'Bombe ausgeklinkt – noch %s/%s'),
    'message.militarymod.jet_bomb_ground': ('Bombs can only be dropped in flight', 'Bomben nur im Flug abwerfen'),
    'hud.militarymod.bomb_sight': ('Impact %s m', 'Einschlag %s m'),
    'message.militarymod.satellite_busy': ('A scan is already running', 'Es läuft schon ein Scan'),
    'screen.militarymod.satellite.selected_fields': ('Target: X %s Z %s (coordinates)', 'Ziel: X %s Z %s (Koordinaten)'),
    'message.militarymod.jet_stores': ('Rockets %s/%s · Bombs %s/%s', 'Raketen %s/%s · Bomben %s/%s'),
    'message.militarymod.carrier_needs_water': ('Aim at open water – the carrier needs about 100 x 20 blocks of water at least 4 deep', 'Auf offenes Wasser zielen – der Träger braucht ca. 100 x 20 Blöcke Wasser, mindestens 4 tief'),
    'message.militarymod.carrier_launched': ('Aircraft carrier launched!', 'Flugzeugträger vom Stapel gelaufen!'),
    'message.militarymod.needs_launch_pad': ('Tactical missiles go on a launch pad', 'Taktische Raketen gehören auf eine Startrampe'),
    'message.militarymod.no_satellite': ('No satellite in orbit – launch a spy satellite from a silo or the ICBM complex first', 'Kein Satellit im Orbit – erst einen Spionagesatelliten aus Silo oder ICBM-Komplex starten'),
    'message.militarymod.radar_alert': ('⚠ RADAR: MISSILE DETECTED ⚠', '⚠ RADAR: RAKETE ERFASST ⚠'),
    'message.militarymod.satellite_countdown': ('🛰 Satellite launch in %s', '🛰 Satellitenstart in %s'),
    'message.militarymod.satellite_launched': ('🛰 Countdown running: spy satellite is going into orbit', '🛰 Countdown läuft: Spionagesatellit geht in den Orbit'),
    'message.militarymod.satellite_orbit': ('🛰 Satellite reached orbit! Satellites in orbit: %s – use a satellite terminal', '🛰 Satellit im Orbit! Satelliten im Orbit: %s – Satelliten-Terminal benutzen'),
    'message.militarymod.satellite_designated': ('Target X %s Z %s copied onto your target designator', 'Ziel X %s Z %s auf deinen Zielmarkierer übertragen'),
    'message.militarymod.satellite_no_designator': ('You need a target designator in your inventory', 'Du brauchst einen Zielmarkierer im Inventar'),
    'message.militarymod.satellite_too_far': ('Too far – the satellites cover %s blocks around the terminal', 'Zu weit – die Satelliten decken %s Blöcke um das Terminal ab'),
    'message.militarymod.silo_no_space': ('Needs solid ground: a 5 x 5 shaft %s blocks deep next to the silo (not through bedrock or other machines)', 'Braucht festen Boden: ein 5 x 5 Schacht, %s Blöcke tief, neben dem Silo (nicht durch Grundgestein oder andere Anlagen)'),
    'message.militarymod.turret_not_owner': ('This turret belongs to someone else', 'Dieser Geschützturm gehört jemand anderem'),
    'message.militarymod.turret_status': ('Turret: %s / %s rounds · Mode: %s', 'Geschützturm: %s / %s Schuss · Modus: %s'),
    'message.militarymod.turret_mode.0': ('monsters', 'Monster'),
    'message.militarymod.turret_mode.1': ('monsters + foreign players', 'Monster + fremde Spieler'),
    'message.militarymod.turret_mode.2': ('off', 'aus'),
    'screen.militarymod.console.silo_title': ('SILO LAUNCH CONTROL', 'SILO-STARTKONTROLLE'),
    'screen.militarymod.console.silo': ('Underground silo · countdown 10 s · hatch opens on launch', 'Unterirdisches Silo · Countdown 10 s · Luke öffnet beim Start'),
    'screen.militarymod.console.satellite': ('🛰 LAUNCH SATELLITE INTO ORBIT', '🛰 SATELLIT IN DEN ORBIT SCHIESSEN'),
    'screen.militarymod.console.loaded_satellite': ('Loaded: spy satellite', 'Geladen: Spionagesatellit'),
    'screen.militarymod.console.satellite_info': ('The satellite needs no target – it goes straight up', 'Der Satellit braucht kein Ziel – er fliegt senkrecht nach oben'),
    'screen.militarymod.radar': ('Radar', 'Radar'),
    'screen.militarymod.radar.title': ('RADAR STATION %s %s %s', 'RADARSTATION %s %s %s'),
    'screen.militarymod.radar.alarm': ('⚠ MISSILE ALARM', '⚠ RAKETENALARM'),
    'screen.militarymod.radar.clear': ('Airspace clear', 'Luftraum frei'),
    'screen.militarymod.radar.range': ('Range %s · %s contacts', 'Reichweite %s · %s Kontakte'),
    'screen.militarymod.radar.tooltip': ('%s · %s m %s · Y %s · %s km/h', '%s · %s m %s · Y %s · %s km/h'),
    'screen.militarymod.radar.type.0': ('Missile', 'Rakete'),
    'screen.militarymod.radar.type.1': ('Rocket / interceptor', 'Rakete / Abfangrakete'),
    'screen.militarymod.radar.type.2': ('Aircraft', 'Flugzeug'),
    'screen.militarymod.radar.type.3': ('Vehicle', 'Fahrzeug'),
    'screen.militarymod.radar.type.4': ('Player', 'Spieler'),
    'screen.militarymod.radar.type.5': ('Hostile', 'Feindlich'),
    'screen.militarymod.satellite': ('Satellite', 'Satellit'),
    'screen.militarymod.satellite.title': ('SATELLITE RECONNAISSANCE · %s in orbit', 'SATELLITENAUFKLÄRUNG · %s im Orbit'),
    'screen.militarymod.satellite.target_area': ('Area centre', 'Mittelpunkt des Gebiets'),
    'screen.militarymod.satellite.scale': ('Area: %s x %1$s blocks', 'Gebiet: %s x %1$s Blöcke'),
    'screen.militarymod.satellite.scan': ('Take image', 'Aufnahme machen'),
    'screen.militarymod.satellite.designate': ('Target → designator', 'Ziel → Zielmarkierer'),
    'screen.militarymod.satellite.no_image': ('No image yet – enter coordinates and take an image', 'Noch kein Bild – Koordinaten eingeben und Aufnahme machen'),
    'screen.militarymod.satellite.scanning': ('Satellite passing over... %s%%', 'Satellit überfliegt das Gebiet... %s%%'),
    'screen.militarymod.satellite.center': ('Centre X %s Z %s · %s blocks', 'Mitte X %s Z %s · %s Blöcke'),
    'screen.militarymod.satellite.selected': ('Target: X %s Z %s', 'Ziel: X %s Z %s'),
    'screen.militarymod.satellite.click_hint': ('Click the image to pick a target', 'Ins Bild klicken, um ein Ziel zu wählen'),
    'screen.militarymod.satellite.designate_hint': ('Then use the designator on a console', 'Dann Zielmarkierer auf eine Konsole anwenden'),
    'tooltip.militarymod.satellite_hint1': ('Launch from a missile silo or the ICBM launch complex', 'Aus einem Raketensilo oder dem ICBM-Startkomplex starten'),
    'tooltip.militarymod.satellite_hint2': ('In orbit it powers satellite terminals (reconnaissance images)', 'Im Orbit versorgt er Satelliten-Terminals (Aufklärungsbilder)'),
    'tooltip.militarymod.jet_hint1': ('Right-click on ground (or a carrier deck) to place · right-click to board', 'Rechtsklick auf Boden (oder Trägerdeck): abstellen · Rechtsklick: einsteigen'),
    'tooltip.militarymod.jet_hint2': ('W/S thrust · mouse steers · take off at about 65 km/h, pull the nose up', 'W/S Schub · Maus lenkt · ab ca. 65 km/h die Nase hochziehen und abheben'),
    'tooltip.militarymod.jet_hint3': ('Left-click cannon (.50 BMG) · right-click rocket/bomb · V switches', 'Linksklick MG (.50 BMG) · Rechtsklick Rakete/Bombe · V wechselt'),
    'tooltip.militarymod.gunship_hint1': ('Right-click on a runway to place · right-click to board (5 stations)', 'Rechtsklick auf eine Startbahn: abstellen · Rechtsklick: einsteigen (5 Plätze)'),
    'tooltip.militarymod.gunship_hint2': ('Pilot: W/S thrust, mouse steers, take off at about 35 km/h · H autopilot', 'Pilot: W/S Schub, Maus lenkt, Abheben ab ca. 35 km/h · H Autopilot'),
    'tooltip.militarymod.gunship_hint3': ('Autopilot circles a point to the left – G moves you to the guns', 'Autopilot kreist links um einen Punkt – mit G zu den Geschützen wechseln'),
    'tooltip.militarymod.gunship_hint4': ('25 mm Gatling · 40 mm Bofors · 105 mm howitzer · fire control with radar and rockets', '25-mm-Gatling · 40-mm-Bofors · 105-mm-Haubitze · Feuerleitstand mit Radar und Raketen'),
    'tooltip.militarymod.gunship_hint5': ('Load: .50 BMG, 40 mm / 105 mm shells, rockets · iron block repairs · sneak + empty hand packs up', 'Laden: .50 BMG, 40-/105-mm-Granaten, Raketen · Eisenblock repariert · Schleichen + leere Hand: einpacken'),
    'tooltip.militarymod.jet_hint4': ('Load: right-click with rockets / bombs · iron block repairs · sneak + empty hand packs up', 'Laden: mit Raketen/Bomben rechtsklicken · Eisenblock repariert · Schleichen + leere Hand: einpacken'),
    'tooltip.militarymod.carrier_hint1': ('Right-click on open sea: the carrier is launched in front of you', 'Rechtsklick auf offenes Meer: der Träger läuft vor dir vom Stapel'),
    'tooltip.militarymod.carrier_hint2': ('Flight deck with catapults, hangar, bridge and radar', 'Flugdeck mit Katapulten, Hangar, Brücke und Radar'),
    # --- v1.4: SAM site, flares, strike fighter
    'block.militarymod.sam_site': ('SAM Site', 'SAM-Stellung'),
    'entity.militarymod.sam_missile': ('SAM Missile', 'Flugabwehrrakete'),
    'entity.militarymod.strike_jet': ('Strike Fighter', 'Jagdbomber'),
    'key.militarymod.flares': ('Release flares', 'Täuschkörper ausstoßen'),
    'key.militarymod.bomb_sight': ('Bomb-sight camera (heavy bomber)', 'Bombenvisier-Kamera (schwerer Bomber)'),
    'message.militarymod.sam_status': ('SAM site: %s / %s missiles · %s · engages up to %s blocks', 'SAM-Stellung: %s / %s Raketen · %s · bekämpft bis %s Blöcke'),
    'message.militarymod.sam_mode.0': ('foreign aircraft + flying monsters', 'fremde Flugzeuge + fliegende Monster'),
    'message.militarymod.sam_mode.1': ('flying monsters only', 'nur fliegende Monster'),
    'message.militarymod.sam_mode.2': ('everything in the air (own aircraft too!)', 'alles in der Luft (auch eigene Flugzeuge!)'),
    'message.militarymod.sam_mode.3': ('off', 'aus'),
    'message.militarymod.strike_only_missiles': ('The strike fighter only carries cruise missiles', 'Der Jagdbomber trägt nur Marschflugkörper'),
    'message.militarymod.strike_stores': ('Cruise missiles: %s / %s', 'Marschflugkörper: %s / %s'),
    'message.militarymod.strike_empty': ('No cruise missiles left – land and right-click the jet with cruise missiles', 'Keine Marschflugkörper mehr – landen und den Jet mit Marschflugkörpern rechtsklicken'),
    'message.militarymod.strike_airborne': ('Cruise missiles can only be launched in the air', 'Marschflugkörper nur in der Luft abfeuern'),
    'message.militarymod.strike_too_close': ('Target too close – at least %1$s blocks', 'Ziel zu nah – mindestens %1$s Blöcke'),
    'message.militarymod.strike_too_far': ('Target out of reach – at most %2$s blocks', 'Ziel außer Reichweite – höchstens %2$s Blöcke'),
    'message.militarymod.strike_away': ('Missile away · %s m · impact in about %s s · %s / %s left', 'Marschflugkörper ab · %s m · Einschlag in ca. %s s · noch %s / %s'),
    'hud.militarymod.strike': ('%s km/h · Y %s · Thrust %s%% · Cruise missiles %s/%s · .50 BMG %s · Hull %s/%s', '%s km/h · Y %s · Schub %s%% · Marschflugkörper %s/%s · .50 BMG %s · Rumpf %s/%s'),
    'hud.militarymod.strike.no_target': ('No target – middle-click to mark, or mark on the radar', 'Kein Ziel – Mittelklick markiert, oder auf dem Radar markieren'),
    'hud.militarymod.strike.next': ('Target %s/%s: %s · %s m', 'Ziel %s/%s: %s · %s m'),
    'hud.militarymod.strike.keys': ('Right-click fire · middle click mark · %s radar · %s flares · left-click cannon', 'Rechtsklick Feuer · Mittelklick markieren · %s Radar · %s Täuschkörper · Linksklick MG'),
    'hud.militarymod.strike.ground': ('ground point', 'Bodenziel'),
    'hud.militarymod.strike.nothing': ('Nothing under the crosshair (up to %s blocks)', 'Nichts im Fadenkreuz (bis %s Blöcke)'),
    'hud.militarymod.strike.lost': ('Target %s lost: %s', 'Ziel %s verloren: %s'),
    'hud.militarymod.strike.selected': ('Target %s selected: %s', 'Ziel %s ausgewählt: %s'),
    'hud.militarymod.strike.marked': ('Target %s marked: %s', 'Ziel %s markiert: %s'),
    'hud.militarymod.strike.emitter.0': ('SAM site', 'SAM-Stellung'),
    'hud.militarymod.strike.emitter.1': ('Missile defense', 'Raketenabwehr'),
    'hud.militarymod.strike.emitter.2': ('Radar station', 'Radarstation'),
    'hud.militarymod.threat.missile': ('MISSILE  %s m', 'RAKETE  %s m'),
    'hud.militarymod.threat.flares_hint': ('%s: release flares!', '%s: Täuschkörper ausstoßen!'),
    'hud.militarymod.threat.lock': ('SAM LOCK · %s m %s', 'SAM-ERFASSUNG · %s m %s'),
    'hud.militarymod.threat.flares_reloading': ('Flares %s s', 'Täuschkörper %s s'),
    'hud.militarymod.threat.flares_ready': ('Flares ready [%s]', 'Täuschkörper bereit [%s]'),
    'screen.militarymod.strike_radar': ('Strike radar', 'Zielradar'),
    'screen.militarymod.strike_radar.title': ('STRIKE RADAR · %s blocks', 'ZIELRADAR · %s Blöcke'),
    'screen.militarymod.strike_radar.fire': ('Fire at next mark', 'Auf nächstes Ziel feuern'),
    'screen.militarymod.strike_radar.salvo': ('Salvo (one per mark)', 'Salve (eine pro Ziel)'),
    'screen.militarymod.strike_radar.clear': ('Clear marks', 'Markierungen löschen'),
    'screen.militarymod.strike_radar.mapping': ('Mapping terrain…', 'Gelände wird kartiert…'),
    'screen.militarymod.strike_radar.missiles': ('Cruise missiles: %s / %s', 'Marschflugkörper: %s / %s'),
    'screen.militarymod.strike_radar.marks': ('Marks', 'Markierungen'),
    'screen.militarymod.strike_radar.no_marks': ('none', 'keine'),
    'screen.militarymod.strike_radar.hint': ('Left-click a contact, a site or the ground to mark it (up to 4) · right-click removes a mark · grid 64 blocks', 'Linksklick auf Kontakt, Stellung oder Boden markiert (bis 4) · Rechtsklick entfernt eine Markierung · Raster 64 Blöcke'),
    'screen.militarymod.strike_radar.emitter_tooltip': ('%s · X %s Y %s Z %s · radius %s · %s', '%s · X %s Y %s Z %s · Radius %s · %s'),
    'screen.militarymod.strike_radar.active': ('active', 'aktiv'),
    'screen.militarymod.strike_radar.inactive': ('inactive', 'inaktiv'),
    'tooltip.militarymod.strike_jet_hint1': ('Right-click on ground (or a carrier deck) to place · right-click to board', 'Rechtsklick auf Boden (oder Trägerdeck): abstellen · Rechtsklick: einsteigen'),
    'tooltip.militarymod.strike_jet_hint2': ('Carries 4 cruise missiles · radar sees aircraft, vehicles and SAM sites up to 256 blocks', 'Trägt 4 Marschflugkörper · Radar sieht Flugzeuge, Fahrzeuge und SAM-Stellungen bis 256 Blöcke'),
    'tooltip.militarymod.strike_jet_hint3': ('Middle click marks under the crosshair · V opens the radar map · right-click fires', 'Mittelklick markiert im Fadenkreuz · V öffnet die Radarkarte · Rechtsklick feuert'),
    'tooltip.militarymod.strike_jet_hint4': ('Missiles fly low, follow moving targets and strike from 24 to 640 blocks · B flares', 'Flugkörper fliegen tief, folgen beweglichen Zielen, Reichweite 24–640 Blöcke · B Täuschkörper'),
    'tooltip.militarymod.strike_jet_hint5': ('Load: right-click with cruise missiles · iron block repairs · sneak + empty hand packs up', 'Laden: mit Marschflugkörpern rechtsklicken · Eisenblock repariert · Schleichen + leere Hand: einpacken'),
}
names.update(v15.NAMES)
extra.update(v15.EXTRA)
names.update(v16.NAMES)
extra.update(v16.EXTRA)
names.update(v17.NAMES)
names.update(v18.NAMES)
names.update(v19.NAMES)
names.update(v20.NAMES)
names.update(v21.NAMES)
extra.update(v17.EXTRA)
extra.update(v18.EXTRA)
extra.update(v19.EXTRA)
extra.update(v20.EXTRA)
extra.update(v21.EXTRA)
en, de = {}, {}
for k, (e, d) in names.items():
    en[f'item.{NS}.{k}'] = e
    de[f'item.{NS}.{k}'] = d
for k, (e, d) in extra.items():
    en[k] = e
    de[k] = d
write(f'assets/{NS}/lang/en_us.json', en)
write(f'assets/{NS}/lang/de_de.json', de)

# --- blocks: launch pad + command center
def el(fr, to, tex, faces='nsewud'):
    names = {'n': 'north', 's': 'south', 'e': 'east', 'w': 'west', 'u': 'up', 'd': 'down'}
    t = tex if isinstance(tex, dict) else {k: tex for k in faces}
    return {"from": fr, "to": to, "faces": {names[k]: {"texture": t[k]} for k in faces}}

pad_base = [
    el([0, 0, 0], [16, 4, 16], {'n': '#side', 's': '#side', 'e': '#side', 'w': '#side', 'u': '#top', 'd': '#side'}),
    el([4, 4, 4], [12, 6, 12], '#nose_dark'),
]
def pad_model(name, missile):
    elements = list(pad_base)
    tex = {"particle": f"{NS}:block/launch_pad_side", "top": f"{NS}:block/launch_pad_top", "side": f"{NS}:block/launch_pad_side",
           "nose_dark": f"{NS}:block/missile_nose_black"}
    if missile == 'cruise':
        tex.update({"body": f"{NS}:block/missile_cruise", "nose": f"{NS}:block/missile_nose_red"})
        elements += [el([6, 6, 6], [10, 26, 10], '#body'), el([6.5, 26, 6.5], [9.5, 29, 9.5], '#nose'), el([7.25, 29, 7.25], [8.75, 31, 8.75], '#nose'),
                     el([3, 6, 7.5], [13, 11, 8.5], '#nose_dark'), el([7.5, 6, 3], [8.5, 11, 13], '#nose_dark')]
    elif missile == 'ballistic':
        tex.update({"body": f"{NS}:block/missile_ballistic", "nose": f"{NS}:block/missile_nose_black"})
        elements += [el([5, 6, 5], [11, 27, 11], '#body'), el([5.75, 27, 5.75], [10.25, 30, 10.25], '#nose'), el([6.75, 30, 6.75], [9.25, 32, 9.25], '#nose'),
                     el([2, 6, 7.5], [14, 12, 8.5], '#nose_dark'), el([7.5, 6, 2], [8.5, 12, 14], '#nose_dark')]
    write(f'assets/{NS}/models/block/{name}.json', {"parent": "minecraft:block/block", "textures": tex, "elements": elements})

pad_model('launch_pad', None)
pad_model('launch_pad_cruise', 'cruise')
pad_model('launch_pad_ballistic', 'ballistic')
write(f'assets/{NS}/blockstates/launch_pad.json', {"variants": {
    "missile=none": {"model": f"{NS}:block/launch_pad"},
    "missile=cruise": {"model": f"{NS}:block/launch_pad_cruise"},
    "missile=ballistic": {"model": f"{NS}:block/launch_pad_ballistic"}}})
write(f'assets/{NS}/items/launch_pad.json', {"model": {"type": "minecraft:model", "model": f"{NS}:block/launch_pad_cruise"}})

write(f'assets/{NS}/models/block/command_center.json', {"parent": "minecraft:block/orientable", "textures": {
    "top": f"{NS}:block/command_center_top", "front": f"{NS}:block/command_center_front", "side": f"{NS}:block/command_center_side"}})
write(f'assets/{NS}/blockstates/command_center.json', {"variants": {
    f"facing={f}": ({"model": f"{NS}:block/command_center", "y": r} if r else {"model": f"{NS}:block/command_center"})
    for f, r in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}})
write(f'assets/{NS}/items/command_center.json', {"model": {"type": "minecraft:model", "model": f"{NS}:block/command_center"}})

# --- air defense battery
write(f'assets/{NS}/models/block/air_defense.json', {"parent": "minecraft:block/block", "textures": {
    "particle": f"{NS}:block/launch_pad_side", "base_top": f"{NS}:block/launch_pad_top", "base_side": f"{NS}:block/launch_pad_side",
    "tubes": f"{NS}:block/air_defense_tubes", "box": f"{NS}:block/air_defense_side", "radar": f"{NS}:block/air_defense_radar",
    "mast": f"{NS}:block/missile_nose_black"},
    "elements": [
        el([0, 0, 0], [16, 6, 16], {'n': '#base_side', 's': '#base_side', 'e': '#base_side', 'w': '#base_side', 'u': '#base_top', 'd': '#base_side'}),
        el([1, 6, 1], [15, 14, 10], {'n': '#box', 's': '#box', 'e': '#box', 'w': '#box', 'u': '#tubes', 'd': '#box'}),
        el([7, 6, 11.5], [9, 18, 13.5], '#mast'),
        el([3, 16, 12], [13, 23, 13], {'n': '#radar', 's': '#radar', 'e': '#mast', 'w': '#mast', 'u': '#mast', 'd': '#mast'}),
    ]})
write(f'assets/{NS}/blockstates/air_defense.json', {"variants": {"": {"model": f"{NS}:block/air_defense"}}})
write(f'assets/{NS}/items/air_defense.json', {"model": {"type": "minecraft:model", "model": f"{NS}:block/air_defense"}})

# --- ICBM launch complex + its frame
write(f'assets/{NS}/models/block/icbm_complex.json', {"parent": "minecraft:block/cube_bottom_top", "textures": {
    "top": f"{NS}:block/icbm_complex_top", "side": f"{NS}:block/icbm_complex_side", "bottom": f"{NS}:block/missile_nose_black"}})
write(f'assets/{NS}/blockstates/icbm_complex.json', {"variants": {"": {"model": f"{NS}:block/icbm_complex"}}})
write(f'assets/{NS}/items/icbm_complex.json', {"model": {"type": "minecraft:model", "model": f"{NS}:block/icbm_complex"}})
write(f'assets/{NS}/models/block/launch_frame_deck.json', {"parent": "minecraft:block/cube_bottom_top", "textures": {
    "top": f"{NS}:block/launch_frame_deck", "side": f"{NS}:block/launch_pad_side", "bottom": f"{NS}:block/missile_nose_black"}})
write(f'assets/{NS}/models/block/launch_frame_tower.json', {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/launch_frame_tower"}})
write(f'assets/{NS}/models/block/launch_frame_arm.json', {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/launch_frame_arm"}})
write(f'assets/{NS}/blockstates/launch_frame.json', {"variants": {
    f"part={p}": {"model": f"{NS}:block/launch_frame_{p}"} for p in ('deck', 'tower', 'arm')}})


# --- v1.2 blocks
write(f'assets/{NS}/models/block/missile_silo.json', {"parent": "minecraft:block/cube_bottom_top", "textures": {
    "top": f"{NS}:block/missile_silo_top", "side": f"{NS}:block/missile_silo_side", "bottom": f"{NS}:block/silo_floor"}})
write(f'assets/{NS}/blockstates/missile_silo.json', {"variants": {"": {"model": f"{NS}:block/missile_silo"}}})
write(f'assets/{NS}/items/missile_silo.json', {"model": {"type": "minecraft:model", "model": f"{NS}:block/missile_silo"}})
write(f'assets/{NS}/models/block/silo_wall.json', {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/silo_wall"}})
write(f'assets/{NS}/models/block/silo_lamp.json', {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/silo_lamp"}})
write(f'assets/{NS}/models/block/silo_floor.json', {"parent": "minecraft:block/cube_all", "textures": {"all": f"{NS}:block/silo_floor"}})
write(f'assets/{NS}/models/block/silo_hatch.json', {"parent": "minecraft:block/cube_bottom_top", "textures": {
    "top": f"{NS}:block/silo_hatch", "side": f"{NS}:block/launch_pad_side", "bottom": f"{NS}:block/silo_floor"}})
write(f'assets/{NS}/blockstates/silo_part.json', {"variants": {
    f"part={p}": {"model": f"{NS}:block/silo_{p}"} for p in ('wall', 'lamp', 'hatch', 'floor')}})

write(f'assets/{NS}/models/block/sentry_turret.json', {"parent": "minecraft:block/block", "textures": {
    "particle": f"{NS}:block/sentry_turret_side", "side": f"{NS}:block/sentry_turret_side", "top": f"{NS}:block/sentry_turret_top",
    "dark": f"{NS}:block/missile_nose_black"},
    "elements": [
        el([1, 0, 1], [15, 4, 15], {'n': '#side', 's': '#side', 'e': '#side', 'w': '#side', 'u': '#top', 'd': '#side'}),
        el([3, 4, 3], [13, 6, 13], '#dark'),
        el([6, 6, 6], [10, 10, 10], '#dark'),
    ]})
write(f'assets/{NS}/blockstates/sentry_turret.json', {"variants": {"": {"model": f"{NS}:block/sentry_turret"}}})
write(f'assets/{NS}/items/sentry_turret.json', {"model": {"type": "minecraft:model", "model": f"{NS}:block/sentry_turret"}})

write(f'assets/{NS}/models/block/radar_station.json', {"parent": "minecraft:block/block", "textures": {
    "particle": f"{NS}:block/radar_station_side", "side": f"{NS}:block/radar_station_side", "top": f"{NS}:block/radar_station_top",
    "mast": f"{NS}:block/missile_nose_black"},
    "elements": [
        el([1, 0, 1], [15, 8, 15], {'n': '#side', 's': '#side', 'e': '#side', 'w': '#side', 'u': '#top', 'd': '#side'}),
        el([6.5, 8, 6.5], [9.5, 16, 9.5], '#mast'),
    ]})
write(f'assets/{NS}/blockstates/radar_station.json', {"variants": {"": {"model": f"{NS}:block/radar_station"}}})
write(f'assets/{NS}/items/radar_station.json', {"model": {"type": "minecraft:model", "model": f"{NS}:block/radar_station"}})

write(f'assets/{NS}/models/block/satellite_terminal.json', {"parent": "minecraft:block/cube_bottom_top", "textures": {
    "top": f"{NS}:block/satellite_terminal_top", "side": f"{NS}:block/satellite_terminal_side", "bottom": f"{NS}:block/missile_nose_black"}})
write(f'assets/{NS}/blockstates/satellite_terminal.json', {"variants": {"": {"model": f"{NS}:block/satellite_terminal"}}})
write(f'assets/{NS}/items/satellite_terminal.json', {"model": {"type": "minecraft:model", "model": f"{NS}:block/satellite_terminal"}})

write(f'assets/{NS}/models/block/catapult.json', {"parent": "minecraft:block/cube_bottom_top", "textures": {
    "top": f"{NS}:block/catapult_top", "side": f"{NS}:block/launch_pad_side", "bottom": f"{NS}:block/missile_nose_black"}})
write(f'assets/{NS}/blockstates/catapult.json', {"variants": {"": {"model": f"{NS}:block/catapult"}}})
write(f'assets/{NS}/items/catapult.json', {"model": {"type": "minecraft:model", "model": f"{NS}:block/catapult"}})

# --- v1.4: SAM site (the launcher on top is drawn by the block entity renderer)
SAM_TEX = {"particle": f"{NS}:block/sam_site_side", "side": f"{NS}:block/sam_site_side", "top": f"{NS}:block/sam_site_top",
           "tubes": f"{NS}:block/sam_site_tubes", "dark": f"{NS}:block/missile_nose_black"}
sam_base = [
    el([0, 0, 0], [16, 5, 16], {'n': '#side', 's': '#side', 'e': '#side', 'w': '#side', 'u': '#top', 'd': '#side'}),
    el([4, 5, 4], [12, 6, 12], '#dark'),
]
write(f'assets/{NS}/models/block/sam_site.json', {"parent": "minecraft:block/block", "textures": SAM_TEX, "elements": sam_base})
launcher = el([3.5, 8, 1], [12.5, 15, 15], {'n': '#tubes', 's': '#tubes', 'e': '#side', 'w': '#side', 'u': '#side', 'd': '#dark'})
launcher["rotation"] = {"angle": 22.5, "axis": "x", "origin": [8, 9, 8]}
write(f'assets/{NS}/models/block/sam_site_item.json', {"parent": "minecraft:block/block", "textures": SAM_TEX, "elements": sam_base + [
    el([2, 6, 2], [14, 8, 14], {'n': '#side', 's': '#side', 'e': '#side', 'w': '#side', 'u': '#top', 'd': '#dark'}),
    el([2, 8, 6], [3.5, 12, 10], '#dark'), el([12.5, 8, 6], [14, 12, 10], '#dark'),
    launcher,
    el([7.25, 8, 14], [8.75, 17, 15.5], '#dark'),
    el([4, 14, 14.5], [12, 19, 15.25], '#dark'),
]})
write(f'assets/{NS}/blockstates/sam_site.json', {"variants": {"": {"model": f"{NS}:block/sam_site"}}})
write(f'assets/{NS}/items/sam_site.json', {"model": {"type": "minecraft:model", "model": f"{NS}:block/sam_site_item"}})

for b in ('missile_silo', 'sentry_turret', 'radar_station', 'satellite_terminal', 'catapult', 'sam_site'):
    write(f'data/{NS}/loot_table/blocks/{b}.json', {"type": "minecraft:block", "random_sequence": f"{NS}:blocks/{b}", "pools": [{
        "rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": f"{NS}:{b}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})

v15.blocks(write, el, NS)

# --- aircraft carrier world generation
write(f'data/{NS}/worldgen/structure/aircraft_carrier.json', {
    "type": f"{NS}:aircraft_carrier",
    "biomes": f"#{NS}:has_structure/aircraft_carrier",
    "step": "surface_structures",
    "terrain_adaptation": "none",
    "spawn_overrides": {}})
write(f'data/{NS}/worldgen/structure_set/aircraft_carrier.json', {
    "structures": [{"structure": f"{NS}:aircraft_carrier", "weight": 1}],
    "placement": {"type": "minecraft:random_spread", "spacing": 48, "separation": 24, "salt": 718281828}})
write(f'data/{NS}/tags/worldgen/biome/has_structure/aircraft_carrier.json', {"replace": False, "values": [
    "minecraft:deep_ocean", "minecraft:deep_cold_ocean", "minecraft:deep_lukewarm_ocean", "minecraft:ocean", "minecraft:warm_ocean",
    "minecraft:lukewarm_ocean", "minecraft:cold_ocean"]})
write(f'data/{NS}/loot_table/chests/aircraft_carrier.json', {"type": "minecraft:chest", "random_sequence": f"{NS}:chests/aircraft_carrier", "pools": [
    {"rolls": {"type": "minecraft:uniform", "min": 4, "max": 7}, "bonus_rolls": 0, "entries": [
        {"type": "minecraft:item", "name": f"{NS}:rocket", "weight": 10, "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 2, "max": 6}}]},
        {"type": "minecraft:item", "name": f"{NS}:aircraft_bomb", "weight": 8, "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 4}}]},
        {"type": "minecraft:item", "name": f"{NS}:bullet_50bmg", "weight": 12, "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 16, "max": 48}}]},
        {"type": "minecraft:item", "name": f"{NS}:bullet_556", "weight": 10, "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 24, "max": 64}}]},
        {"type": "minecraft:item", "name": f"{NS}:steel_ingot", "weight": 10, "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 3, "max": 10}}]},
        {"type": "minecraft:item", "name": f"{NS}:electronics", "weight": 8, "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 4}}]},
        {"type": "minecraft:item", "name": f"{NS}:target_designator", "weight": 3},
        {"type": "minecraft:item", "name": f"{NS}:catapult", "weight": 4, "functions": [{"function": "minecraft:set_count", "count": {"type": "minecraft:uniform", "min": 1, "max": 4}}]},
        {"type": "minecraft:item", "name": f"{NS}:assault_rifle", "weight": 3},
        {"type": "minecraft:item", "name": f"{NS}:fighter_jet", "weight": 1}]}]})

for b in ('launch_pad', 'command_center', 'air_defense', 'icbm_complex'):
    write(f'data/{NS}/loot_table/blocks/{b}.json', {"type": "minecraft:block", "random_sequence": f"{NS}:blocks/{b}", "pools": [{
        "rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": f"{NS}:{b}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
write('data/minecraft/tags/block/mineable/pickaxe.json', {"replace": False, "values": [f"{NS}:launch_pad", f"{NS}:command_center", f"{NS}:air_defense", f"{NS}:icbm_complex", f"{NS}:launch_frame",
    f"{NS}:missile_silo", f"{NS}:silo_part", f"{NS}:sentry_turret", f"{NS}:radar_station", f"{NS}:satellite_terminal", f"{NS}:catapult", f"{NS}:sam_site", f"{NS}:landmine"]})

# --- data
write(f'data/{NS}/damage_type/bullet.json', {"exhaustion": 0.1, "message_id": f"{NS}.bullet", "scaling": "when_caused_by_living_non_player"})
write('data/minecraft/tags/damage_type/is_projectile.json', {"replace": False, "values": [f"{NS}:bullet"]})
write('data/minecraft/tags/damage_type/no_knockback.json', {"replace": False, "values": [f"{NS}:bullet"]})

def m(i):
    return i if ':' in i else f'{NS}:{i}'

def shaped(name, pattern, key, count=1, cat='equipment'):
    write(f'data/{NS}/recipe/{name}.json', {"type": "minecraft:crafting_shaped", "category": cat,
        "key": {k: (v if isinstance(v, list) or v.startswith('#') else m(v)) for k, v in key.items()},
        "pattern": pattern, "result": {"id": m(name), "count": count}})

def shapeless(name, ings, count=1, cat='equipment'):
    write(f'data/{NS}/recipe/{name}.json', {"type": "minecraft:crafting_shapeless", "category": cat,
        "ingredients": [m(i) for i in ings], "result": {"id": m(name), "count": count}})

write(f'data/{NS}/recipe/steel_ingot.json', {"type": "minecraft:blasting", "category": "misc", "cookingtime": 200, "experience": 0.5,
    "ingredient": "minecraft:iron_ingot", "result": {"id": f"{NS}:steel_ingot"}})

S, B, M, E = 'steel_ingot', 'gun_barrel', 'gun_mechanism', 'electronics'
shaped('gun_barrel', ['SSS'], {'S': S}, 2, 'misc')
shaped('gun_mechanism', [' T ', 'SRS', ' I '], {'T': 'minecraft:tripwire_hook', 'S': S, 'R': 'minecraft:redstone', 'I': 'minecraft:iron_ingot'}, 1, 'misc')
shaped('electronics', ['GQG', 'RCR', 'GQG'], {'G': 'minecraft:gold_nugget', 'Q': 'minecraft:quartz', 'R': 'minecraft:redstone', 'C': 'minecraft:copper_ingot'}, 2, 'misc')

shapeless('bullet_9mm', ['minecraft:copper_ingot', 'minecraft:gunpowder', 'minecraft:iron_nugget'], 8)
shapeless('bullet_556', ['minecraft:copper_ingot', 'minecraft:gunpowder', 'minecraft:gunpowder', 'minecraft:iron_nugget'], 8)
shapeless('bullet_50bmg', [S, 'minecraft:copper_ingot', 'minecraft:gunpowder', 'minecraft:gunpowder'], 4)
shapeless('shotgun_shell', ['minecraft:paper', 'minecraft:gunpowder', 'minecraft:iron_nugget', 'minecraft:iron_nugget'], 4)
shaped('grenade', [' N ', 'ITI', ' I '], {'N': 'minecraft:iron_nugget', 'I': 'minecraft:iron_ingot', 'T': 'minecraft:tnt'}, 2)
shaped('rocket', ['T', 'S', 'G'], {'T': 'minecraft:tnt', 'S': S, 'G': 'minecraft:gunpowder'}, 1)
shapeless('guided_missile', ['rocket', E, S], 1)
shaped('artillery_rocket', [' T ', 'SFS', 'SGS'], {'T': 'minecraft:tnt', 'S': S, 'F': 'minecraft:fire_charge', 'G': 'minecraft:gunpowder'}, 2)
shaped('tank_shell', ['S', 'T', 'C'], {'S': S, 'T': 'minecraft:tnt', 'C': 'minecraft:copper_ingot'}, 2)

shaped('pistol_magazine', ['S', 'S'], {'S': S}, 1)
shaped('smg_magazine', ['S', 'S', 'S'], {'S': S}, 1)
shaped('rifle_magazine', ['SS', 'SS'], {'S': S}, 1)
shaped('sniper_magazine', ['S', 'N'], {'S': S, 'N': 'minecraft:iron_nugget'}, 1)

P = '#minecraft:planks'
shaped('pistol', ['SSB', ' M '], {'S': S, 'B': B, 'M': M})
shaped('smg', ['SSB', 'MS ', 'S  '], {'S': S, 'B': B, 'M': M})
shaped('assault_rifle', ['SSB', 'MSB', 'P  '], {'S': S, 'B': B, 'M': M, 'P': P})
shaped('shotgun', ['BB ', 'SMP', '  P'], {'S': S, 'B': B, 'M': M, 'P': P})
shaped('sniper_rifle', ['DG ', 'BBS', ' MP'], {'D': 'minecraft:diamond', 'G': 'minecraft:spyglass', 'S': S, 'B': B, 'M': M, 'P': P})
shaped('rocket_launcher', ['SSS', 'BM ', 'SSS'], {'S': S, 'B': B, 'M': M})
shapeless('guided_missile_launcher', ['rocket_launcher', E, E, 'minecraft:spyglass', 'minecraft:diamond'])
shaped('artillery_radio', ['  L', 'ECE', 'IDI'], {'L': 'minecraft:lightning_rod', 'E': E, 'C': 'minecraft:compass', 'I': 'minecraft:iron_ingot', 'D': 'minecraft:diamond'})
shaped('tank', ['IBB', 'EFI', 'III'], {'I': 'minecraft:iron_block', 'B': B, 'E': E, 'F': 'minecraft:blast_furnace'})
shaped('cruise_missile', ['SES', 'STS', 'SFS'], {'S': S, 'E': E, 'T': 'minecraft:tnt', 'F': 'minecraft:fire_charge'}, 1)
shaped('ballistic_missile', ['SES', 'TNT', 'SFS'], {'S': S, 'E': E, 'T': 'minecraft:tnt', 'N': 'minecraft:netherite_scrap', 'F': 'minecraft:fire_charge'}, 1)
shaped('target_designator', [' G ', 'SER', ' S '], {'G': 'minecraft:spyglass', 'S': S, 'E': E, 'R': 'minecraft:redstone'})
shaped('launch_pad', ['S S', 'SES', 'III'], {'S': S, 'E': E, 'I': 'minecraft:iron_block'})
shaped('command_center', ['GGG', 'ECE', 'SDS'], {'G': 'minecraft:glass_pane', 'E': E, 'C': 'minecraft:comparator', 'S': S, 'D': 'minecraft:diamond'})
shaped('interceptor', [' S ', 'SES', ' G '], {'S': S, 'E': E, 'G': 'minecraft:gunpowder'}, 4)
shaped('air_defense', ['SOS', 'ECE', 'III'], {'S': S, 'O': 'minecraft:observer', 'E': E, 'C': 'minecraft:comparator', 'I': 'minecraft:iron_block'})
shaped('missile_truck', ['SLS', 'EFE', 'III'], {'S': S, 'L': 'launch_pad', 'E': E, 'F': 'minecraft:blast_furnace', 'I': 'minecraft:iron_block'})
shaped('nuclear_warhead', ['TNT', 'ISI', 'TNT'], {'T': 'minecraft:tnt', 'N': 'minecraft:netherite_ingot', 'I': 'minecraft:iron_block', 'S': 'minecraft:nether_star'})
shaped('icbm', [' W ', 'EBE', 'SBS'], {'W': 'nuclear_warhead', 'E': E, 'B': 'ballistic_missile', 'S': S})
shaped('icbm_complex', ['IEI', 'LCL', 'III'], {'I': 'minecraft:iron_block', 'E': E, 'L': 'launch_pad', 'C': 'command_center'})

# --- v1.2 recipes
shaped('spy_satellite', ['DGD', 'EYE', ' B '], {'D': 'minecraft:daylight_detector', 'G': 'minecraft:spyglass', 'E': E, 'Y': 'minecraft:ender_eye', 'B': 'ballistic_missile'})
shaped('missile_silo', ['OEO', 'LCL', 'OIO'], {'O': 'minecraft:obsidian', 'E': E, 'L': 'launch_pad', 'C': 'command_center', 'I': 'minecraft:iron_block'})
shaped('sentry_turret', ['SBS', 'EOE', 'SIS'], {'S': S, 'B': B, 'E': E, 'O': 'minecraft:observer', 'I': 'minecraft:iron_block'})
shaped('radar_station', ['SRS', 'ECE', 'SIS'], {'S': S, 'R': 'minecraft:lightning_rod', 'E': E, 'C': 'minecraft:compass', 'I': 'minecraft:iron_block'})
shaped('satellite_terminal', ['GGG', 'EYE', 'SDS'], {'G': 'minecraft:glass_pane', 'E': E, 'Y': 'minecraft:ender_eye', 'S': S, 'D': 'minecraft:diamond'})
shaped('catapult', ['SPS', 'III'], {'S': S, 'P': 'minecraft:piston', 'I': 'minecraft:iron_ingot'}, 4)
shaped('fighter_jet', [' E ', 'SIS', 'FBF'], {'E': E, 'S': S, 'I': 'minecraft:iron_block', 'F': 'minecraft:blast_furnace', 'B': B})
shaped('aircraft_bomb', ['S', 'T', 'T'], {'S': S, 'T': 'minecraft:tnt'}, 2)
shaped('gunship', ['SRS', 'JIJ', 'BCB'], {'S': S, 'R': 'radar_station', 'J': 'fighter_jet', 'I': 'minecraft:iron_block', 'B': B, 'C': 'command_center'})
shaped('bofors_shell', [' S ', 'SGS', ' C '], {'S': S, 'G': 'minecraft:gunpowder', 'C': 'minecraft:copper_ingot'}, 4)
shaped('howitzer_shell', ['STS', 'SGS', 'SCS'], {'S': S, 'T': 'minecraft:tnt', 'G': 'minecraft:gunpowder', 'C': 'minecraft:copper_ingot'}, 2)
shaped('aircraft_carrier', ['SRS', 'CBC', 'III'], {'S': S, 'R': 'radar_station', 'C': 'catapult', 'B': 'minecraft:oak_boat', 'I': 'minecraft:iron_block'})

# --- v1.4 recipes
shaped('sam_missile', [' S ', 'SES', 'GTG'], {'S': S, 'E': E, 'G': 'minecraft:gunpowder', 'T': 'minecraft:tnt'}, 2)
shaped('sam_site', ['SRS', 'EPE', 'III'], {'S': S, 'R': 'radar_station', 'E': E, 'P': 'minecraft:piston', 'I': 'minecraft:iron_block'})
shaped('strike_jet', ['ERE', 'SJS', ' E '], {'E': E, 'R': 'radar_station', 'S': S, 'J': 'fighter_jet'})
# --- v1.5 recipes
v15.recipes(shaped, shapeless)
v16.recipes(shaped, shapeless)
v17.recipes(shaped, shapeless)
v18.recipes(shaped, shapeless)
v19.recipes(shaped, shapeless)
v20.recipes(shaped, shapeless)
print('ok')
