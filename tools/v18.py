"""Resources of the attack helicopter (vertical take-off, chin gun, rockets, guided missiles, two seats),
pulled in by gen_resources.py. Textures: gen_helicopter.py."""

ITEMS = ['attack_helicopter']

NAMES = {
    'attack_helicopter': ('Attack Helicopter', 'Kampfhubschrauber'),
}

EXTRA = {
    # --- entity name and seats
    'entity.militarymod.attack_helicopter': ('Attack Helicopter', 'Kampfhubschrauber'),
    'helicopter.militarymod.seat.0': ('pilot', 'Pilot'),
    'helicopter.militarymod.seat.1': ('gunner', 'Bordschütze'),
    # --- carrier hangar (aircraft kind 3)
    'hud.militarymod.ship.aircraft.3': ('Attack helicopter', 'Kampfhubschrauber'),
    # --- item tooltips
    'tooltip.militarymod.attack_helicopter_hint1': ('Right-click on flat ground to place · right-click to board (2 seats: pilot and gunner)',
        'Rechtsklick auf ebenen Boden: abstellen · Rechtsklick: einsteigen (2 Plätze: Pilot und Bordschütze)'),
    'tooltip.militarymod.attack_helicopter_hint2': ('Pilot: mouse = heading · W/S/A/D fly · jump climbs · sprint descends · lifts off at full rotor speed',
        'Pilot: Maus = Kurs · W/S/A/D fliegen · Springen steigt · Sprinten sinkt · hebt bei voller Rotordrehzahl ab'),
    'tooltip.militarymod.attack_helicopter_hint3': ('Left-click: .50 BMG chin gun · right-click: rockets or guided missile · V switches · B flares',
        'Linksklick: .50-BMG-Bordkanone · Rechtsklick: Raketen oder Lenkrakete · V wechselt · B Täuschkörper'),
    'tooltip.militarymod.attack_helicopter_hint4': ('G changes seat · the gunner gets a zoomed sensor view (mouse wheel) · empty pilot seat = hover mode',
        'G wechselt den Platz · der Bordschütze hat eine Zoom-Sicht (Mausrad) · leerer Pilotensitz = Schwebemodus'),
    'tooltip.militarymod.attack_helicopter_hint5': ('Load: rockets, guided missiles, .50 BMG · iron block repairs · sneak + empty hand packs up · lands on the carrier',
        'Laden: Raketen, Lenkraketen, .50 BMG · Eisenblock repariert · Schleichen + leere Hand: einpacken · landet auf dem Träger'),
    # --- messages
    'message.militarymod.heli_no_seat': ('The other seat is taken', 'Der andere Platz ist besetzt'),
    'message.militarymod.heli_seat': ('You are the %s', 'Du bist %s'),
    'message.militarymod.heli_hover_took_over': ('Nobody is flying: the helicopter holds its position – sit down in the pilot seat (G) to fly again',
        'Niemand fliegt: der Hubschrauber hält seine Position – mit G wieder auf den Pilotensitz wechseln'),
    'message.militarymod.heli_stores': ('Rockets %s/%s · Guided missiles %s/%s', 'Raketen %s/%s · Lenkraketen %s/%s'),
    'message.militarymod.heli_too_damaged': ('Helicopter too damaged to pack up – repair it with iron blocks',
        'Hubschrauber zu beschädigt zum Einpacken – mit Eisenblöcken reparieren'),
    'message.militarymod.heli_weapon.0': ('Rocket pods', 'Raketenbehälter'),
    'message.militarymod.heli_weapon.1': ('Guided missiles', 'Lenkraketen'),
    'message.militarymod.heli_empty.0': ('Rocket pods are empty', 'Raketenbehälter leer'),
    'message.militarymod.heli_empty.1': ('No guided missiles left', 'Keine Lenkraketen mehr'),
    'message.militarymod.heli_missile_locked': ('Guided missile away: %s locked · %s left', 'Lenkrakete gestartet: %s erfasst · noch %s'),
    'message.militarymod.heli_missile_unguided': ('Guided missile away: no lock, flies straight · %s left', 'Lenkrakete gestartet: kein Ziel erfasst, fliegt geradeaus · noch %s'),
    # --- HUD
    'hud.militarymod.heli.crew': ('crew %s/%s', 'Besatzung %s/%s'),
    'hud.militarymod.heli.flight': ('Speed %s km/h · Altitude %s · Rotor %s%%', 'Tempo %s km/h · Höhe %s · Rotor %s%%'),
    'hud.militarymod.heli.hull': ('Hull %s/%s', 'Panzerung %s/%s'),
    'hud.militarymod.heli.gun': ('Chin gun (.50 BMG): %s rounds', 'Bordkanone (.50 BMG): %s Schuss'),
    'hud.militarymod.heli.rockets': ('%sRocket pods %s/%s', '%sRaketenbehälter %s/%s'),
    'hud.militarymod.heli.missiles': ('%sGuided missiles %s/%s', '%sLenkraketen %s/%s'),
    'hud.militarymod.heli.range': ('Range %s m', 'Entfernung %s m'),
    'hud.militarymod.heli.keys_pilot': ('Mouse: heading · W/S/A/D fly · %s climb · %s descend · %s weapon · %s seat · %s flares · sneak: leave',
        'Maus: Kurs · W/S/A/D fliegen · %s steigen · %s sinken · %s Waffe · %s Platz · %s Täuschkörper · Schleichen: raus'),
    'hud.militarymod.heli.keys_gunner': ('Left-click: cannon · right-click: rockets / missile · %s weapon · %s seat · %s flares · mouse wheel: zoom',
        'Linksklick: Kanone · Rechtsklick: Raketen / Lenkrakete · %s Waffe · %s Platz · %s Täuschkörper · Mausrad: Zoom'),
    'hud.militarymod.heli.spooling': ('Rotor spooling up …', 'Rotor läuft hoch …'),
}


def recipes(shaped, shapeless):
    S, E, I, F, B = 'steel_ingot', 'electronics', 'minecraft:iron_block', 'minecraft:blast_furnace', 'gun_barrel'
    shaped('attack_helicopter', ['ISI', 'EFE', 'RBR'], {'I': I, 'S': S, 'E': E, 'F': F, 'R': 'rocket', 'B': B})
