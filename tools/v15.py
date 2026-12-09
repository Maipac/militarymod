"""Resources of v1.5 (teams, soldiers, mines, spy plane, bomber, drones, ...), pulled in by gen_resources.py.

ITEMS   plain items that get a flat item model (texture textures/item/<name>.png)
NAMES   item names:   key -> (en, de)         (written as item.militarymod.<key>)
EXTRA   other lang keys: full key -> (en, de)
blocks(write, el, NS)      block models, blockstates, item models, loot tables
recipes(shaped, shapeless) crafting recipes
"""

ITEMS = ['team_badge', 'command_tablet', 'soldier_rifleman', 'soldier_gunner', 'soldier_sniper', 'soldier_medic', 'spy_plane', 'heavy_bomber', 'giant_bomb', 'incendiary_bomb', 'bunker_buster']

NAMES = {
    'team_badge': ('Team Badge', 'Team-Abzeichen'),
    'command_tablet': ('Command Tablet', 'Befehlstablet'),
    'soldier_rifleman': ('Recruit: Rifleman', 'Rekrut: Schütze'),
    'soldier_gunner': ('Recruit: Machine Gunner', 'Rekrut: MG-Schütze'),
    'soldier_sniper': ('Recruit: Sniper', 'Rekrut: Scharfschütze'),
    'soldier_medic': ('Recruit: Medic', 'Rekrut: Sanitäter'),
    'spy_plane': ('Spy Plane', 'Spionageflugzeug'),
    'heavy_bomber': ('Heavy Bomber', 'Schwerer Bomber'),
    'giant_bomb': ('Giant Bomb', 'Riesenbombe'),
    'incendiary_bomb': ('Incendiary Bomb', 'Brandbombe'),
    'bunker_buster': ('Bunker Buster', 'Bunkerbrecher'),
}

EXTRA = {
    # --- teams
    'team.militarymod.red': ('Red', 'Rot'),
    'team.militarymod.blue': ('Blue', 'Blau'),
    'team.militarymod.green': ('Green', 'Grün'),
    'team.militarymod.yellow': ('Yellow', 'Gelb'),
    'message.militarymod.team_joined': ('You fight for team %s', 'Du kämpfst für Team %s'),
    'message.militarymod.team_none': ('You are in no team', 'Du bist in keinem Team'),
    'message.militarymod.team_current': ('Your team: %s', 'Dein Team: %s'),
    'tooltip.militarymod.team_badge1': ('Right-click: switch team (red, blue, green, yellow, none)', 'Rechtsklick: Team wechseln (Rot, Blau, Grün, Gelb, keins)'),
    'tooltip.militarymod.team_badge2': ('Same colour is friend, everything else is foe. Also: /arsenal team <colour>', 'Gleiche Farbe ist Freund, alles andere Feind. Auch: /arsenal team <Farbe>'),
    # --- soldiers
    'entity.militarymod.soldier': ('Soldier', 'Soldat'),
    'entity.militarymod.soldier.rifleman': ('Rifleman', 'Schütze'),
    'entity.militarymod.soldier.gunner': ('Machine Gunner', 'MG-Schütze'),
    'entity.militarymod.soldier.sniper': ('Sniper', 'Scharfschütze'),
    'entity.militarymod.soldier.medic': ('Medic', 'Sanitäter'),
    'order.militarymod.idle': ('holding position', 'hält Position'),
    'order.militarymod.follow': ('following', 'folgt'),
    'order.militarymod.patrol': ('patrolling', 'patrouilliert'),
    'order.militarymod.guard': ('guarding', 'bewacht'),
    'order.militarymod.assault': ('assaulting', 'stürmt'),
    'order.militarymod.tablet.follow': ('Follow me', 'Folgen'),
    'order.militarymod.tablet.patrol': ('Patrol', 'Patrouille'),
    'order.militarymod.tablet.guard': ('Guard position', 'Position bewachen'),
    'order.militarymod.tablet.assault': ('Assault', 'Stürmen'),
    'order.militarymod.tablet.hold': ('Hold position', 'Position halten'),
    'message.militarymod.soldier_status': ('%s %s: %s · %s/%s HP', '%s %s: %s · %s/%s LP'),
    'message.militarymod.soldier_not_yours': ('This soldier does not follow you', 'Dieser Soldat gehorcht dir nicht'),
    'tooltip.militarymod.soldier.rifleman': ('Assault rifle: three-round bursts up to 40 blocks', 'Sturmgewehr: Feuerstöße mit 3 Schuss bis 40 Blöcke'),
    'tooltip.militarymod.soldier.gunner': ('Submachine gun: long bursts, suppresses up to 32 blocks', 'Maschinenpistole: lange Feuerstöße bis 32 Blöcke'),
    'tooltip.militarymod.soldier.sniper': ('Sniper rifle: one heavy, precise shot up to 72 blocks', 'Scharfschützengewehr: ein schwerer, genauer Schuss bis 72 Blöcke'),
    'tooltip.militarymod.soldier.medic': ('Pistol, but heals wounded team mates and players of the team', 'Pistole, heilt aber verletzte Kameraden und Spieler des Teams'),
    'tooltip.militarymod.soldier_hint1': ('Right-click on the ground: soldier of your team (follows you)', 'Rechtsklick auf Boden: Soldat deines Teams (folgt dir)'),
    'tooltip.militarymod.soldier_hint2': ('Empty hand: status · sneak + empty hand: dismiss', 'Leere Hand: Status · Schleichen + leere Hand: entlassen'),
    # --- command tablet
    'message.militarymod.tablet_mode': ('Order: %s', 'Auftrag: %s'),
    'message.militarymod.tablet_nobody': ('No soldiers of yours within 48 blocks', 'Keine eigenen Soldaten im Umkreis von 48 Blöcken'),
    'message.militarymod.tablet_nothing': ('Nothing under the crosshair', 'Nichts im Fadenkreuz'),
    'message.militarymod.tablet_ordered': ('%s soldiers: %s', '%s Soldaten: %s'),
    'message.militarymod.tablet_ordered_at': ('%s soldiers: %s at %s %s %s', '%s Soldaten: %s bei %s %s %s'),
    'message.militarymod.tablet_waypoint': ('Waypoint %s/%s set · %s soldiers on patrol', 'Wegpunkt %s/%s gesetzt · %s Soldaten patrouillieren'),
    'message.militarymod.tablet_route_full': ('Route is full (%s points). Sneak + right-click switches the order and clears it.', 'Route ist voll (%s Punkte). Schleichen + Rechtsklick wechselt den Auftrag und löscht sie.'),
    'message.militarymod.tablet_route_cleared': ('Patrol route cleared', 'Patrouillenroute gelöscht'),
    'tooltip.militarymod.tablet.mode': ('Order: %s', 'Auftrag: %s'),
    'tooltip.militarymod.tablet.route': ('Route: %s / %s waypoints', 'Route: %s / %s Wegpunkte'),
    'tooltip.militarymod.tablet.hint1': ('Sneak + right-click: change the order (follow, patrol, guard, assault, hold)', 'Schleichen + Rechtsklick: Auftrag wechseln (Folgen, Patrouille, Bewachen, Stürmen, Halten)'),
    'tooltip.militarymod.tablet.hint2': ('Right-click: block under the crosshair is the waypoint / post / objective (up to 128 blocks)', 'Rechtsklick: Block im Fadenkreuz ist Wegpunkt / Posten / Ziel (bis 128 Blöcke)'),
    'tooltip.militarymod.tablet.hint3': ('Assault: aim at a creature to go after it, or at the sky to use the target designator', 'Stürmen: Lebewesen anvisieren, um es anzugreifen, oder in den Himmel zielen für den Zielmarkierer'),
    # --- landmine
    'block.militarymod.landmine': ('Landmine', 'Tretmine'),
    'message.militarymod.mine_defused': ('Mine defused', 'Mine entschärft'),
    'message.militarymod.mine_boom': ('You triggered the enemy mine!', 'Du hast die feindliche Mine ausgelöst!'),
    'tooltip.militarymod.landmine1': ('Goes off under people and ground vehicles', 'Geht unter Menschen und Bodenfahrzeugen los'),
    'tooltip.militarymod.landmine2': ('Carries your team colour: your team walks over it safely', 'Trägt deine Teamfarbe: dein Team läuft gefahrlos darüber'),
    'tooltip.militarymod.landmine3': ('Sneak + empty hand defuses (foes may set it off)', 'Schleichen + leere Hand entschärft (Feinde können sie auslösen)'),

    # --- spy plane
    'entity.militarymod.spy_plane': ('Spy Plane', 'Spionageflugzeug'),
    'message.militarymod.spy_unarmed': ('The spy plane carries no weapons', 'Das Spionageflugzeug trägt keine Waffen'),
    'message.militarymod.spy_no_designator': ('No target designator in your inventory', 'Kein Zielmarkierer im Inventar'),
    'message.militarymod.spy_designated': ('Target transferred to the designator: X %s Y %s Z %s · %s m away', 'Ziel auf den Zielmarkierer übertragen: X %s Y %s Z %s · %s m entfernt'),
    'hud.militarymod.spy': ('%s km/h · Y %s · Thrust %s%% · Hull %s/%s', '%s km/h · Y %s · Schub %s%% · Rumpf %s/%s'),
    'hud.militarymod.spy.no_target': ('No target – middle-click to mark, or mark on the radar', 'Kein Ziel – Mittelklick markiert, oder auf dem Radar markieren'),
    'hud.militarymod.spy.keys': ('Right-click: copy mark to designator · middle click mark · %s radar map', 'Rechtsklick: Markierung auf Zielmarkierer übertragen · Mittelklick markieren · %s Radarkarte'),
    'screen.militarymod.spy_radar': ('Reconnaissance radar', 'Aufklärungsradar'),
    'screen.militarymod.spy_radar.title': ('RECON RADAR · %s blocks', 'AUFKLÄRUNGSRADAR · %s Blöcke'),
    'screen.militarymod.spy_radar.designate': ('Copy to target designator', 'Auf Zielmarkierer übertragen'),
    'screen.militarymod.spy_radar.marks': ('Marks (selected ▶)', 'Markierungen (gewählt ▶)'),
    'screen.militarymod.spy_radar.designator': ('Designator: X %s Z %s', 'Zielmarkierer: X %s Z %s'),
    'screen.militarymod.spy_radar.designator_empty': ('Designator: no target yet', 'Zielmarkierer: noch kein Ziel'),
    'screen.militarymod.spy_radar.no_designator': ('No target designator in the inventory!', 'Kein Zielmarkierer im Inventar!'),
    'screen.militarymod.spy_radar.hint': ('Left-click a contact, a site or the ground to mark it, click a mark to select it · the button copies the selected mark onto your target designator · right-click removes a mark · grid 128 blocks', 'Linksklick auf Kontakt, Stellung oder Boden markiert, Klick auf eine Markierung wählt sie · der Knopf überträgt die gewählte Markierung auf deinen Zielmarkierer · Rechtsklick entfernt eine Markierung · Raster 128 Blöcke'),
    'tooltip.militarymod.spy_plane_hint1': ('Right-click on ground (or a carrier deck) to place · right-click to board', 'Rechtsklick auf Boden (oder Trägerdeck): abstellen · Rechtsklick: einsteigen'),
    'tooltip.militarymod.spy_plane_hint2': ('Unarmed high-altitude glider: slow to turn, quiet, no contrails', 'Unbewaffneter Höhenaufklärer: träge in den Kurven, leise, keine Kondensstreifen'),
    'tooltip.militarymod.spy_plane_hint3': ('Small radar signature: SAM sites and radars only see it from a quarter of their range and need much longer to lock on', 'Kleine Radarsignatur: SAM-Stellungen und Radare sehen es nur aus einem Viertel ihrer Reichweite und brauchen viel länger zum Aufschalten'),
    'tooltip.militarymod.spy_plane_hint4': ('Own radar reaches 448 blocks down to the ground; right-click copies the marked target onto a target designator in your inventory', 'Eigenes Radar reicht 448 Blöcke bis zum Boden; Rechtsklick überträgt das markierte Ziel auf einen Zielmarkierer im Inventar'),
    'tooltip.militarymod.spy_plane_hint5': ('Middle click marks under the crosshair · V radar map · iron block repairs · sneak + empty hand packs up', 'Mittelklick markiert im Fadenkreuz · V Radarkarte · Eisenblock repariert · Schleichen + leere Hand: einpacken'),

    # --- heavy bomber and its bombs
    'entity.militarymod.heavy_bomber': ('Heavy Bomber', 'Schwerer Bomber'),
    'entity.militarymod.giant_bomb': ('Giant Bomb', 'Riesenbombe'),
    'entity.militarymod.incendiary_bomb': ('Incendiary Bomb', 'Brandbombe'),
    'entity.militarymod.bunker_buster': ('Bunker Buster', 'Bunkerbrecher'),
    'message.militarymod.bomber_only_bombs': ('The bomber only carries heavy bombs: giant bombs, incendiary bombs, bunker busters', 'Der Bomber trägt nur schwere Bomben: Riesenbomben, Brandbomben, Bunkerbrecher'),
    'message.militarymod.bomber_stores': ('Bomb bay: giant %s · incendiary %s · bunker buster %s  (%s / %s)', 'Bombenschacht: Riesen %s · Brand %s · Bunkerbrecher %s  (%s / %s)'),
    'message.militarymod.bomber_selected': ('Selected: %s', 'Gewählt: %s'),
    'message.militarymod.bomber_switched': ('Used up – switched to %s', 'Aufgebraucht – weiter mit %s'),
    'message.militarymod.bomber_empty': ('Bomb bay empty – land and load bombs (right-click with bombs)', 'Bombenschacht leer – landen und Bomben laden (Rechtsklick mit Bomben)'),
    'message.militarymod.bomber_away': ('%s away · %s bombs left', '%s ab · noch %s Bomben'),
    'hud.militarymod.bomber': ('%s km/h · Y %s · Thrust %s%% · Hull %s/%s', '%s km/h · Y %s · Schub %s%% · Rumpf %s/%s'),
    'hud.militarymod.bomber.keys': ('Left-click (hold): carpet · right-click: single bomb · %s switch bomb · %s flares', 'Linksklick (halten): Bombenteppich · Rechtsklick: einzelne Bombe · %s Bombenart wechseln · %s Täuschkörper'),
    'tooltip.militarymod.heavy_bomber_hint1': ('Right-click on ground (or a carrier deck) to place · right-click to board', 'Rechtsklick auf Boden (oder Trägerdeck): abstellen · Rechtsklick: einsteigen'),
    'tooltip.militarymod.heavy_bomber_hint2': ('Huge, slow and tough, no guns: its only job is dropping heavy bombs precisely', 'Riesig, langsam und zäh, ohne Bordwaffen: seine einzige Aufgabe ist der präzise Abwurf schwerer Bomben'),
    'tooltip.militarymod.heavy_bomber_hint3': ('Bomb bay holds 24 bombs of three kinds · load by right-clicking with bombs', 'Bombenschacht fasst 24 Bomben in drei Arten · Laden: mit Bomben rechtsklicken'),
    'tooltip.militarymod.heavy_bomber_hint4': ('Left-click (hold) drops a carpet, right-click a single bomb, V switches the kind · the bomb sight marks the impact point', 'Linksklick (halten) wirft einen Teppich, Rechtsklick eine einzelne Bombe, V wechselt die Art · das Bombenzielgerät zeigt den Aufschlagpunkt'),
    'tooltip.militarymod.heavy_bomber_hint5': ('Bombs aboard explode with the aircraft · iron block repairs · sneak + empty hand packs up', 'Bomben an Bord explodieren mit dem Flugzeug · Eisenblock repariert · Schleichen + leere Hand: einpacken'),
    'tooltip.militarymod.giant_bomb1': ('Dropped by the heavy bomber: one enormous explosion, a crater 20 blocks across', 'Vom schweren Bomber abgeworfen: eine gewaltige Explosion, Krater von 20 Blöcken'),
    'tooltip.militarymod.incendiary_bomb1': ('Dropped by the heavy bomber: sets the ground and everything on it ablaze in a 10 block radius', 'Vom schweren Bomber abgeworfen: setzt Boden und alles darauf im Umkreis von 10 Blöcken in Brand'),
    'tooltip.militarymod.bunker_buster1': ('Dropped by the heavy bomber: digs through up to 16 blocks of rock and goes off deep underground', 'Vom schweren Bomber abgeworfen: gräbt sich durch bis zu 16 Blöcke Gestein und detoniert tief unter der Erde'),
}

def blocks(write, el, NS):
    # --- landmine: flat plate with a pressure pad, one model per team colour
    for mark in ('none', 'red', 'blue', 'green', 'yellow'):
        write(f'assets/{NS}/models/block/landmine_{mark}.json', {"parent": "minecraft:block/block", "textures": {
            "particle": f"{NS}:block/landmine_side", "side": f"{NS}:block/landmine_side", "top": f"{NS}:block/landmine_top_{mark}"},
            "elements": [
                el([2, 0, 2], [14, 1.5, 14], {'n': '#side', 's': '#side', 'e': '#side', 'w': '#side', 'u': '#top', 'd': '#side'}),
                el([6, 1.5, 6], [10, 2.5, 10], {'n': '#side', 's': '#side', 'e': '#side', 'w': '#side', 'u': '#top', 'd': '#side'}),
            ]})
    write(f'assets/{NS}/blockstates/landmine.json', {"variants": {
        f"team={mark}": {"model": f"{NS}:block/landmine_{mark}"} for mark in ('none', 'red', 'blue', 'green', 'yellow')}})
    write(f'assets/{NS}/items/landmine.json', {"model": {"type": "minecraft:model", "model": f"{NS}:block/landmine_none"}})
    write(f'data/{NS}/loot_table/blocks/landmine.json', {"type": "minecraft:block", "random_sequence": f"{NS}:blocks/landmine", "pools": [{
        "rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": f"{NS}:landmine"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def recipes(shaped, shapeless):
    S, E = 'steel_ingot', 'electronics'
    shapeless('team_badge', ['minecraft:paper', S, 'minecraft:red_dye', 'minecraft:blue_dye'], 1)
    shaped('command_tablet', ['SES', 'GCG', 'SDS'], {'S': S, 'E': E, 'G': 'minecraft:glass_pane', 'C': 'minecraft:compass', 'D': 'minecraft:diamond'})
    # recruits: one ration, one piece of equipment and the enlistment paper
    shaped('soldier_rifleman', ['PB ', 'ISR'], {'P': 'minecraft:paper', 'B': 'minecraft:bread', 'I': 'minecraft:iron_ingot', 'S': S, 'R': 'bullet_556'}, 1)
    shaped('soldier_gunner', ['PB ', 'ISR', ' S '], {'P': 'minecraft:paper', 'B': 'minecraft:bread', 'I': 'minecraft:iron_ingot', 'S': S, 'R': 'bullet_9mm'}, 1)
    shaped('soldier_sniper', ['PB ', 'ISR', ' G '], {'P': 'minecraft:paper', 'B': 'minecraft:bread', 'I': 'minecraft:iron_ingot', 'S': S, 'R': 'bullet_50bmg', 'G': 'minecraft:spyglass'}, 1)
    shaped('soldier_medic', ['PB ', 'ISR', ' G '], {'P': 'minecraft:paper', 'B': 'minecraft:bread', 'I': 'minecraft:iron_ingot', 'S': S, 'R': 'bullet_9mm', 'G': 'minecraft:golden_apple'}, 1)
    shaped('landmine', ['IPI', 'STS'], {'I': 'minecraft:iron_ingot', 'P': 'minecraft:stone_pressure_plate', 'S': S, 'T': 'minecraft:tnt'}, 2)
    shaped('spy_plane', ['MRM', 'EJE', 'M M'], {'M': 'minecraft:phantom_membrane', 'R': 'radar_station', 'E': E, 'J': 'fighter_jet'})
    shaped('heavy_bomber', ['III', 'JBJ', 'ISI'], {'I': 'minecraft:iron_block', 'J': 'fighter_jet', 'B': 'minecraft:bell', 'S': S})
    shaped('giant_bomb', ['SIS', 'TNT', 'STS'], {'S': S, 'I': 'minecraft:iron_block', 'T': 'minecraft:tnt', 'N': 'minecraft:netherite_scrap'}, 1)
    shaped('incendiary_bomb', ['SBS', 'FTF', 'SFS'], {'S': S, 'B': 'minecraft:blaze_powder', 'F': 'minecraft:fire_charge', 'T': 'minecraft:tnt'}, 2)
    shaped('bunker_buster', ['SDS', 'STS', 'IGI'], {'S': S, 'D': 'minecraft:diamond', 'T': 'minecraft:tnt', 'I': 'minecraft:iron_block', 'G': 'minecraft:gunpowder'}, 1)
