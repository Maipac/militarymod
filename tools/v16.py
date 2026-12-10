"""Resources of the experimental warships (destroyer, missile cruiser, aircraft carrier), pulled in by gen_resources.py."""

ITEMS = ['destroyer', 'missile_cruiser', 'carrier_ship']

NAMES = {
    'destroyer': ('Destroyer', 'Zerstörer'),
    'missile_cruiser': ('Missile Cruiser', 'Raketenkreuzer'),
    'carrier_ship': ('Mobile Aircraft Carrier', 'Fahrender Flugzeugträger'),
}

EXTRA = {
    'entity.militarymod.destroyer': ('Destroyer', 'Zerstörer'),
    'entity.militarymod.missile_cruiser': ('Missile Cruiser', 'Raketenkreuzer'),
    'entity.militarymod.carrier_ship': ('Aircraft Carrier', 'Flugzeugträger'),
    # --- item tooltips
    'tooltip.militarymod.ship_destroyer_hint1': ('Right-click on open water to launch · right-click to board (4 seats)', 'Rechtsklick auf offenes Wasser: zu Wasser lassen · Rechtsklick: einsteigen (4 Plätze)'),
    'tooltip.militarymod.ship_destroyer_hint2': ('G changes station: bridge, main gun (left-click, howitzer shells), flak (hold left-click) · loads SAM missiles and interceptors', 'G wechselt den Platz: Brücke, Hauptgeschütz (Linksklick, Haubitzgranaten), Flak (Linksklick halten) · lädt SAM-Raketen und Abfangraketen'),
    'tooltip.militarymod.ship_cruiser_hint1': ('Right-click on open water to launch · right-click to board (4 seats)', 'Rechtsklick auf offenes Wasser: zu Wasser lassen · Rechtsklick: einsteigen (4 Plätze)'),
    'tooltip.militarymod.ship_cruiser_hint2': ('8 vertical launch cells: load cruise / ballistic missiles, mark a target with the designator', '8 Senkrechtstartzellen: Marsch-/ballistische Raketen laden, Ziel mit dem Zielmarkierer setzen'),
    'tooltip.militarymod.ship_carrier_hint1': ('Right-click on open water to launch · right-click to board (4 seats)', 'Rechtsklick auf offenes Wasser: zu Wasser lassen · Rechtsklick: einsteigen (4 Plätze)'),
    'tooltip.militarymod.ship_carrier_hint2': ('Hangar for 6 jets: launches them from the deck, catches them when they land', 'Hangar für 6 Jets: startet sie vom Deck und fängt sie bei der Landung wieder ein'),
    'tooltip.militarymod.ship_hint3': ('W/S speed · A/D rudder · left-click fires · V switches · X air-defence mode · iron block repairs · sneak + empty hand packs up', 'W/S Fahrt · A/D Ruder · Linksklick feuert · V wechselt · X Luftabwehr-Modus · Eisenblock repariert · Schleichen + leere Hand: einpacken'),
    # --- messages
    'message.militarymod.ship_needs_water': ('Aim at open water', 'Auf offenes Wasser zielen'),
    'message.militarymod.ship_no_room': ('Not enough open water here – the ship needs %s x %s blocks', 'Hier ist nicht genug offenes Wasser – das Schiff braucht %s x %s Blöcke'),
    'message.militarymod.ship_launched_ok': ('%s is afloat!', '%s ist vom Stapel gelaufen!'),
    'message.militarymod.ship_not_yours': ('This ship belongs to another team', 'Dieses Schiff gehört einem anderen Team'),
    'message.militarymod.ship_full': ('All slots are full', 'Alle Plätze sind belegt'),
    'message.militarymod.ship_full_crew': ('The crew is complete', 'Die Besatzung ist vollzählig'),
    'message.militarymod.ship_boarded': ('%s: you are %s', '%s: du bist %s'),
    'message.militarymod.ship_sam_loaded': ('SAM missiles: %s/%s', 'SAM-Raketen: %s/%s'),
    'message.militarymod.ship_cells': ('Launch cells: %s cruise, %s ballistic (of %s)', 'Startzellen: %s Marschflugkörper, %s ballistisch (von %s)'),
    'message.militarymod.ship_tactical_only': ('Only cruise and ballistic missiles fit the launch cells', 'In die Startzellen passen nur Marschflugkörper und ballistische Raketen'),
    'message.militarymod.ship_designator_empty': ('The target designator has no target yet', 'Der Zielmarkierer hat noch kein Ziel'),
    'message.militarymod.ship_target_set': ('Target set: %s / %s (%s blocks)', 'Ziel gesetzt: %s / %s (%s Blöcke)'),
    'message.militarymod.ship_no_target': ('No target: right-click the ship with a marked target designator', 'Kein Ziel: Rechtsklick auf das Schiff mit markiertem Zielmarkierer'),
    'message.militarymod.ship_no_missiles': ('The launch cells are empty', 'Die Startzellen sind leer'),
    'message.militarymod.ship_out_of_range': ('Target out of range of the missile (%s blocks)', 'Ziel außerhalb der Reichweite der Rakete (%s Blöcke)'),
    'message.militarymod.ship_missile_selected': ('Missile: %s', 'Rakete: %s'),
    'message.militarymod.ship_missile_away': ('%s away! %s left in the cells', '%s gestartet! %s noch in den Zellen'),
    'message.militarymod.ship_aa_mode': ('Air defence (SAM): %s', 'Luftabwehr (SAM): %s'),
    'message.militarymod.ship_station': ('Station: %s', 'Platz: %s'),
    'message.militarymod.ship_no_station': ('No free station', 'Kein freier Platz'),
    'message.militarymod.ship_interceptor_loaded': ('Interceptors: %s/%s', 'Abfangraketen: %s/%s'),
    'message.militarymod.ship_intercept': ('Incoming missile! Interceptors left: %s/%s', 'Anfliegende Rakete! Abfangraketen übrig: %s/%s'),
    'message.militarymod.ship_hangar_full': ('The hangar is full', 'Der Hangar ist voll'),
    'message.militarymod.ship_hangar_empty': ('The hangar is empty – right-click the carrier holding a jet', 'Der Hangar ist leer – Rechtsklick auf den Träger mit einem Jet in der Hand'),
    'message.militarymod.ship_hangar': ('Hangar: %s/%s aircraft', 'Hangar: %s/%s Flugzeuge'),
    'message.militarymod.ship_aircraft_selected': ('Next launch: %s (%s in the hangar)', 'Nächster Start: %s (%s im Hangar)'),
    'message.militarymod.ship_launched': ('%s launched · %s left in the hangar', '%s gestartet · %s noch im Hangar'),
    'message.militarymod.ship_recovered': ('Aircraft recovered · hangar %s/%s', 'Flugzeug geborgen · Hangar %s/%s'),
    'message.militarymod.ship_too_damaged': ('Too badly damaged to be packed up – repair it first', 'Zu stark beschädigt zum Einpacken – erst reparieren'),
    # --- seats
    'message.militarymod.ship_seat.destroyer.0': ('bridge (helm)', 'Brücke (Steuerstand)'),
    'message.militarymod.ship_seat.destroyer.1': ('main gun', 'Hauptgeschütz'),
    'message.militarymod.ship_seat.destroyer.2': ('flak', 'Flak'),
    'message.militarymod.ship_seat.destroyer.3': ('crew', 'Besatzung'),
    'message.militarymod.ship_seat.cruiser.0': ('captain (missiles)', 'Kapitän (Raketen)'),
    'message.militarymod.ship_seat.cruiser.1': ('weapons officer (missiles)', 'Waffenoffizier (Raketen)'),
    'message.militarymod.ship_seat.cruiser.2': ('crew', 'Besatzung'),
    'message.militarymod.ship_seat.cruiser.3': ('crew', 'Besatzung'),
    'message.militarymod.ship_seat.carrier.0': ('captain (launch)', 'Kapitän (Start)'),
    'message.militarymod.ship_seat.carrier.1': ('flight deck officer (launch)', 'Flugdeckoffizier (Start)'),
    'message.militarymod.ship_seat.carrier.2': ('crew', 'Besatzung'),
    'message.militarymod.ship_seat.carrier.3': ('crew', 'Besatzung'),
    # --- HUD
    'hud.militarymod.ship.aircraft.0': ('Fighter', 'Jäger'),
    'hud.militarymod.ship.aircraft.1': ('Strike jet', 'Angriffsjet'),
    'hud.militarymod.ship.aircraft.2': ('Spy plane', 'Spionageflugzeug'),
    'hud.militarymod.ship.status': ('%s · %s kn · throttle %s · hull %s/%s', '%s · %s kn · Fahrt %s · Rumpf %s/%s'),
    'hud.militarymod.ship.status_crew': ('%s · %s kn · hull %s/%s', '%s · %s kn · Rumpf %s/%s'),
    'hud.militarymod.ship.ready': ('ready', 'bereit'),
    'hud.militarymod.ship.reload': ('%s s', '%s s'),
    'hud.militarymod.ship.destroyer': ('Gun %s (%s shells) · Flak %s rounds', 'Geschütz %s (%s Granaten) · Flak %s Schuss'),
    'hud.militarymod.ship.cruiser': ('Cells: %s · %s · target %s', 'Zellen: %s · %s · Ziel %s'),
    'hud.militarymod.ship.carrier': ('Hangar %s/%s · next: %s (%s)', 'Hangar %s/%s · nächster Start: %s (%s)'),
    'hud.militarymod.ship.station': ('Station: %s', 'Platz: %s'),
    'hud.militarymod.ship.station_zoom': ('%s · zoom %sx (mouse wheel)', '%s · Zoom %sx (Mausrad)'),
    'hud.militarymod.ship.defense': ('Air defence: %s (SAM %s/%s) · Interceptors %s/%s', 'Luftabwehr: %s (SAM %s/%s) · Abfangraketen %s/%s'),
    'hud.militarymod.ship.aamode.0': ('hostile + monsters', 'Feinde + Monster'),
    'hud.militarymod.ship.aamode.1': ('monsters only', 'nur Monster'),
    'hud.militarymod.ship.aamode.2': ('all aircraft', 'alle Flugzeuge'),
    'hud.militarymod.ship.aamode.3': ('off', 'aus'),
    'hud.militarymod.ship.no_target': ('none', 'keins'),
    'hud.militarymod.ship.keys': ('W/S · A/D · click: fire/launch · %s switch · %s air defence · sneak: leave', 'W/S · A/D · Klick: Feuer/Start · %s wechseln · %s Luftabwehr · Schleichen: raus'),
    'hud.militarymod.ship.keys_destroyer': ('W/S throttle · A/D rudder · %3$s station · %2$s air defence · sneak: leave', 'W/S Fahrt · A/D Ruder · %3$s Platz · %2$s Luftabwehr · Schleichen: raus'),
    'hud.militarymod.land': ('Carrier %s m · height over deck %s m · %s km/h relative (max %s) · %s', 'Träger %s m · Höhe über Deck %s m · %s km/h relativ (max. %s) · %s'),
    'hud.militarymod.land.deck': ('Deck %s m', 'Deck %s m'),
    'hud.militarymod.land.state.0': ('approach', 'Anflug'),
    'hud.militarymod.land.state.1': ('CLEARED – arresting gear', 'FREI – Fangseil'),
    'hud.militarymod.land.state.2': ('TOO FAST', 'ZU SCHNELL'),
    'hud.militarymod.land.state.3': ('TOO HIGH', 'ZU HOCH'),
    'hud.militarymod.land.state.4': ('TOO LOW', 'ZU TIEF'),
    'hud.militarymod.land.state.5': ('HANGAR FULL', 'HANGAR VOLL'),
    'hud.militarymod.land.state.6': ('NOT YOUR CARRIER', 'NICHT DEIN TRÄGER'),
}


def recipes(shaped, shapeless):
    S, E, I = 'steel_ingot', 'electronics', 'minecraft:iron_block'
    shaped('destroyer', ['SHS', 'EBE', 'III'], {'S': S, 'H': 'howitzer_shell', 'E': E, 'B': 'minecraft:oak_boat', 'I': I})
    shaped('missile_cruiser', ['RMR', 'SDS', 'III'], {'R': 'radar_station', 'M': 'cruise_missile', 'S': S, 'D': 'destroyer', 'I': I})
    shaped('carrier_ship', ['EJE', 'IAI', 'III'], {'E': E, 'J': 'fighter_jet', 'A': 'aircraft_carrier', 'I': I})
