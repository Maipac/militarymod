"""Resources of the convoy vehicles (mobile missile defence, mobile air defence, mobile artillery, troop carrier,
radar / command vehicle, reconnaissance jeep), pulled in by gen_resources.py. Textures: gen_vehicles.py."""

ITEMS = ['missile_defense_vehicle', 'anti_air_vehicle', 'self_propelled_howitzer', 'troop_carrier', 'command_vehicle', 'recon_jeep']

NAMES = {
    'missile_defense_vehicle': ('Mobile Missile Defense', 'Mobile Raketenabwehr'),
    'anti_air_vehicle': ('Mobile Anti-Air Vehicle', 'Mobile Flugabwehr'),
    'self_propelled_howitzer': ('Self-Propelled Howitzer', 'Panzerhaubitze (mobile Artillerie)'),
    'troop_carrier': ('Armoured Troop Carrier', 'Truppentransporter'),
    'command_vehicle': ('Radar & Command Vehicle', 'Radar- und Kommandofahrzeug'),
    'recon_jeep': ('Reconnaissance Jeep', 'Aufklärungs-Jeep'),
}

EXTRA = {
    # --- entity names
    'entity.militarymod.missile_defense_vehicle': ('Mobile Missile Defense', 'Mobile Raketenabwehr'),
    'entity.militarymod.anti_air_vehicle': ('Mobile Anti-Air Vehicle', 'Mobile Flugabwehr'),
    'entity.militarymod.self_propelled_howitzer': ('Self-Propelled Howitzer', 'Panzerhaubitze'),
    'entity.militarymod.troop_carrier': ('Troop Carrier', 'Truppentransporter'),
    'entity.militarymod.command_vehicle': ('Radar & Command Vehicle', 'Radar- und Kommandofahrzeug'),
    'entity.militarymod.recon_jeep': ('Reconnaissance Jeep', 'Aufklärungs-Jeep'),
    # --- item tooltips (two lines per vehicle, one shared line)
    'tooltip.militarymod.convoy.missile_defense.1': ('Right-click on the ground to set up · right-click to board · load interceptors by right-clicking with them',
        'Rechtsklick auf den Boden: aufstellen · Rechtsklick: einsteigen · Abfangraketen per Rechtsklick laden'),
    'tooltip.militarymod.convoy.missile_defense.2': ('Shoots down incoming missiles that would hit within 64 blocks, and rockets and shells that come down on the truck – even while driving (12 interceptors)',
        'Schießt anfliegende Raketen ab, die im Umkreis von 64 Blöcken einschlagen würden, und Raketen und Granaten auf den LKW – auch während der Fahrt (12 Abfangraketen)'),
    'tooltip.militarymod.convoy.anti_air.1': ('Right-click on the ground to set up · right-click to board · load SAM missiles by right-clicking with them',
        'Rechtsklick auf den Boden: aufstellen · Rechtsklick: einsteigen · Flugabwehrraketen per Rechtsklick laden'),
    'tooltip.militarymod.convoy.anti_air.2': ('Same targeting rules and modes as the SAM site (X changes the mode) · 8 SAM missiles, range 124 blocks · fires on the move',
        'Dieselben Zielregeln und Modi wie die SAM-Stellung (X schaltet um) · 8 Flugabwehrraketen, Reichweite 124 Blöcke · feuert während der Fahrt'),
    'tooltip.militarymod.convoy.howitzer.1': ('Right-click on the ground to set up · right-click to board · load 105 mm shells by right-clicking with them',
        'Rechtsklick auf den Boden: aufstellen · Rechtsklick: einsteigen · 105-mm-Granaten per Rechtsklick laden'),
    'tooltip.militarymod.convoy.howitzer.2': ('Mark a target with the designator, then left-click in the driver\'s seat · fires from 48 to 380 blocks, only while standing still',
        'Ziel mit dem Zielmarkierer setzen, dann als Fahrer Linksklick · schießt auf 48 bis 380 Blöcke, nur im Stand'),
    'tooltip.militarymod.convoy.troop_carrier.1': ('Right-click on the ground to set up · right-click to board (5 seats)',
        'Rechtsklick auf den Boden: aufstellen · Rechtsklick: einsteigen (5 Plätze)'),
    'tooltip.militarymod.convoy.troop_carrier.2': ('Second seat works the roof machine gun (left-click, 5.56 mm rounds) · everybody inside is patched up while it stands',
        'Der zweite Platz bedient das MG auf dem Dach (Linksklick, 5,56-mm-Patronen) · alle an Bord werden im Stand geheilt'),
    'tooltip.militarymod.convoy.command_vehicle.1': ('Right-click on the ground to set up · right-click to board (2 seats)',
        'Rechtsklick auf den Boden: aufstellen · Rechtsklick: einsteigen (2 Plätze)'),
    'tooltip.militarymod.convoy.command_vehicle.2': ('Stand still and the radar mast goes up: right-click opens the radar screen (192 blocks), missile alarm for the crew',
        'Im Stand fährt der Radarmast aus: Rechtsklick öffnet den Radarschirm (192 Blöcke), Raketenalarm für die Besatzung'),
    'tooltip.militarymod.convoy.recon_jeep.1': ('Right-click on the ground to set up · right-click to board (2 seats) · fast and lightly armoured',
        'Rechtsklick auf den Boden: aufstellen · Rechtsklick: einsteigen (2 Plätze) · schnell, aber leicht gepanzert'),
    'tooltip.militarymod.convoy.recon_jeep.2': ('Driver: right-click marks a target on your target designator (creatures light up) · second seat: machine gun',
        'Fahrer: Rechtsklick markiert ein Ziel auf deinem Zielmarkierer (Lebewesen leuchten auf) · zweiter Platz: MG'),
    'tooltip.militarymod.convoy.common': ('Iron block: repair · sneak + empty hand: pack up · only you and your team can use it',
        'Eisenblock: reparieren · Schleichen + leere Hand: einpacken · nur du und dein Team dürft sie nutzen'),
    # --- messages
    'message.militarymod.convoy_not_yours': ('This vehicle belongs to another team', 'Dieses Fahrzeug gehört einem anderen Team'),
    'message.militarymod.convoy_full': ('All seats are taken', 'Alle Plätze sind belegt'),
    'message.militarymod.convoy_boarded': ('%s: you are the %s', '%s: du bist %s'),
    'message.militarymod.convoy_occupied': ('Somebody is still inside', 'Es sitzt noch jemand drin'),
    'message.militarymod.convoy_ammo': ('%s: %s/%s loaded', '%s: %s/%s geladen'),
    'message.militarymod.convoy_ammo_full': ('%s is fully loaded', '%s ist voll geladen'),
    'message.militarymod.convoy_aa_mode': ('Air defence (SAM): %s', 'Luftabwehr (SAM): %s'),
    'message.militarymod.convoy_stop_to_fire': ('%s: stop first, it only fires while standing still', '%s: erst anhalten, sie feuert nur im Stand'),
    'message.militarymod.convoy_no_designator': ('You carry no target designator', 'Du hast keinen Zielmarkierer dabei'),
    'message.militarymod.convoy_mast_down': ('The radar mast is still folded: stand still for a moment', 'Der Radarmast ist noch eingeklappt: kurz stehen bleiben'),
    'message.militarymod.convoy_seat.missile_defense.0': ('driver', 'Fahrer'),
    'message.militarymod.convoy_seat.anti_air.0': ('driver', 'Fahrer'),
    'message.militarymod.convoy_seat.howitzer.0': ('driver and gunner', 'Fahrer und Richtschütze'),
    'message.militarymod.convoy_seat.troop_carrier.0': ('driver', 'Fahrer'),
    'message.militarymod.convoy_seat.troop_carrier.1': ('machine gunner', 'MG-Schütze'),
    'message.militarymod.convoy_seat.troop_carrier.2': ('passenger', 'Mitfahrer'),
    'message.militarymod.convoy_seat.troop_carrier.3': ('passenger', 'Mitfahrer'),
    'message.militarymod.convoy_seat.troop_carrier.4': ('passenger', 'Mitfahrer'),
    'message.militarymod.convoy_seat.command_vehicle.0': ('driver', 'Fahrer'),
    'message.militarymod.convoy_seat.command_vehicle.1': ('radar operator', 'Funker'),
    'message.militarymod.convoy_seat.recon_jeep.0': ('driver (rangefinder)', 'Fahrer (Entfernungsmesser)'),
    'message.militarymod.convoy_seat.recon_jeep.1': ('machine gunner', 'MG-Schütze'),
    # --- HUD status line
    'hud.militarymod.convoy.missile_defense': ('Missile defence · Interceptors %s/%s · Hull %s/%s', 'Raketenabwehr · Abfangraketen %s/%s · Panzerung %s/%s'),
    'hud.militarymod.convoy.anti_air': ('Air defence: %s · SAM %s/%s · Hull %s/%s', 'Luftabwehr: %s · SAM %s/%s · Panzerung %s/%s'),
    'hud.militarymod.convoy.howitzer': ('Howitzer · Shells %s/%s · Target %s · %s · Hull %s/%s', 'Haubitze · Granaten %s/%s · Ziel %s · %s · Panzerung %s/%s'),
    'hud.militarymod.convoy.howitzer_ready': ('ready', 'bereit'),
    'hud.militarymod.convoy.howitzer_reload': ('reloading %s s', 'lädt nach %s s'),
    'hud.militarymod.convoy.troop_carrier': ('Troop carrier · Seats %s/%s · Hull %s/%s', 'Truppentransporter · Plätze %s/%s · Panzerung %s/%s'),
    'hud.militarymod.convoy.command_vehicle': ('Radar vehicle · %s · Hull %s/%s', 'Radarfahrzeug · %s · Panzerung %s/%s'),
    'hud.militarymod.convoy.command_up': ('mast up, radar on', 'Mast oben, Radar an'),
    'hud.militarymod.convoy.command_raising': ('mast rising %s%%', 'Mast fährt aus %s%%'),
    'hud.militarymod.convoy.command_down': ('mast stowed (stand still to raise it)', 'Mast eingeklappt (zum Ausfahren anhalten)'),
    'hud.militarymod.convoy.recon_jeep': ('Reconnaissance jeep · Hull %s/%s', 'Aufklärungs-Jeep · Panzerung %s/%s'),
    # --- HUD controls (%s = key of the air-defence mode)
    'hud.militarymod.convoy.keys.missile_defense.driver': ('W/S drive · A/D steer · interceptors fire by themselves · sneak: leave', 'W/S fahren · A/D lenken · Abfangraketen feuern von allein · Schleichen: raus'),
    'hud.militarymod.convoy.keys.anti_air.driver': ('W/S drive · A/D steer · %s air-defence mode · fires by itself · sneak: leave', 'W/S fahren · A/D lenken · %s Luftabwehr-Modus · feuert von allein · Schleichen: raus'),
    'hud.militarymod.convoy.keys.howitzer.driver': ('W/S drive · A/D steer · left-click: fire at the designator\'s target (stand still) · sneak: leave', 'W/S fahren · A/D lenken · Linksklick: Feuer auf das Ziel des Zielmarkierers (im Stand) · Schleichen: raus'),
    'hud.militarymod.convoy.keys.troop_carrier.driver': ('W/S drive · A/D steer · everyone inside heals while it stands · sneak: leave', 'W/S fahren · A/D lenken · alle an Bord heilen im Stand · Schleichen: raus'),
    'hud.militarymod.convoy.keys.troop_carrier.gunner': ('Left-click (hold): roof machine gun, 5.56 mm rounds · sneak: leave', 'Linksklick (halten): MG auf dem Dach, 5,56-mm-Patronen · Schleichen: raus'),
    'hud.militarymod.convoy.keys.troop_carrier.crew': ('Passenger seat · heals while the carrier stands · sneak: leave', 'Mitfahrer-Platz · heilt, solange der Transporter steht · Schleichen: raus'),
    'hud.militarymod.convoy.keys.command_vehicle.driver': ('W/S drive · A/D steer · right-click: radar screen (stand still) · sneak: leave', 'W/S fahren · A/D lenken · Rechtsklick: Radarschirm (im Stand) · Schleichen: raus'),
    'hud.militarymod.convoy.keys.command_vehicle.crew': ('Right-click: radar screen (mast must be up) · sneak: leave', 'Rechtsklick: Radarschirm (Mast muss oben sein) · Schleichen: raus'),
    'hud.militarymod.convoy.keys.recon_jeep.driver': ('W/S drive · A/D steer · right-click: mark target on your designator · sneak: leave', 'W/S fahren · A/D lenken · Rechtsklick: Ziel auf deinem Zielmarkierer setzen · Schleichen: raus'),
    'hud.militarymod.convoy.keys.recon_jeep.gunner': ('Left-click (hold): machine gun, 5.56 mm rounds · sneak: leave', 'Linksklick (halten): MG, 5,56-mm-Patronen · Schleichen: raus'),
}


def recipes(shaped, shapeless):
    S, E, I, F = 'steel_ingot', 'electronics', 'minecraft:iron_block', 'minecraft:blast_furnace'
    shaped('missile_defense_vehicle', ['SDS', 'EFE', 'III'], {'S': S, 'D': 'air_defense', 'E': E, 'F': F, 'I': I})
    shaped('anti_air_vehicle', ['SAS', 'EFE', 'III'], {'S': S, 'A': 'sam_site', 'E': E, 'F': F, 'I': I})
    shaped('self_propelled_howitzer', ['BHB', 'EFE', 'III'], {'B': 'gun_barrel', 'H': 'howitzer', 'E': E, 'F': F, 'I': I})
    shaped('troop_carrier', ['SBS', 'IFI', 'SSS'], {'S': S, 'B': 'gun_barrel', 'I': I, 'F': F})
    shaped('command_vehicle', ['SRS', 'CFE', 'III'], {'S': S, 'R': 'radar_station', 'C': 'command_center', 'F': F, 'E': E, 'I': I})
    shaped('recon_jeep', ['BGE', 'SFS', 'I I'], {'B': 'gun_barrel', 'G': 'minecraft:spyglass', 'E': E, 'S': S, 'F': 'minecraft:furnace', 'I': 'minecraft:iron_ingot'})
