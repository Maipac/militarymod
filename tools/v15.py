"""Resources of v1.5 (teams, soldiers, mines, spy plane, bomber, drones, ...), pulled in by gen_resources.py.

ITEMS   plain items that get a flat item model (texture textures/item/<name>.png)
NAMES   item names:   key -> (en, de)         (written as item.militarymod.<key>)
EXTRA   other lang keys: full key -> (en, de)
blocks(write, el, NS)      block models, blockstates, item models, loot tables
recipes(shaped, shapeless) crafting recipes
"""

ITEMS = ['team_badge', 'command_tablet', 'soldier_rifleman', 'soldier_gunner', 'soldier_sniper', 'soldier_medic', 'spy_plane', 'heavy_bomber', 'giant_bomb', 'incendiary_bomb', 'bunker_buster',
         'recon_drone', 'kamikaze_drone', 'smoke_grenade', 'detonator', 'mortar', 'howitzer', 'mortar_shell', 'smoke_mortar_shell']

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
    'recon_drone': ('Reconnaissance Drone', 'Aufklärungsdrohne'),
    'kamikaze_drone': ('Kamikaze Drone', 'Kamikaze-Drohne'),
    'smoke_grenade': ('Smoke Grenade', 'Rauchgranate'),
    'detonator': ('Radio Detonator', 'Funkzünder'),
    'mortar': ('Mortar', 'Mörser'),
    'howitzer': ('Howitzer', 'Haubitze'),
    'mortar_shell': ('Mortar Shell', 'Mörsergranate'),
    'smoke_mortar_shell': ('Smoke Mortar Shell', 'Mörser-Rauchgranate'),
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
    'tooltip.militarymod.team_badge1': ('Right-click: switch team (red, blue, green, yellow, none) · on a soldier: puts it into your team', 'Rechtsklick: Team wechseln (Rot, Blau, Grün, Gelb, keins) · auf einen Soldaten: er wechselt in dein Team'),
    'message.militarymod.badge_no_team': ('You are in no team yet: right-click the air with the badge first', 'Du bist noch in keinem Team: erst mit dem Abzeichen in die Luft rechtsklicken'),
    'message.militarymod.soldier_team_set': ('The soldier now fights for team %s', 'Der Soldat kämpft jetzt für Team %s'),
    'message.militarymod.soldier_team_same': ('The soldier is already in team %s', 'Der Soldat ist schon in Team %s'),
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
    'hud.militarymod.bomber.cam_chase': ('%s: bomb-sight camera · mouse wheel: camera distance (%s m)', '%s: Bombenvisier-Kamera · Mausrad: Kameraabstand (%s m)'),
    'hud.militarymod.bomber.cam_sight': ('Bomb-sight camera · %s: back to chase view · mouse wheel: height (%s m)', 'Bombenvisier-Kamera · %s: zurück zur Verfolgerkamera · Mausrad: Höhe (%s m)'),
    'tooltip.militarymod.heavy_bomber_hint1': ('Right-click on ground (or a carrier deck) to place · right-click to board', 'Rechtsklick auf Boden (oder Trägerdeck): abstellen · Rechtsklick: einsteigen'),
    'tooltip.militarymod.heavy_bomber_hint2': ('Huge, slow and tough, no guns: its only job is dropping heavy bombs precisely', 'Riesig, langsam und zäh, ohne Bordwaffen: seine einzige Aufgabe ist der präzise Abwurf schwerer Bomben'),
    'tooltip.militarymod.heavy_bomber_hint3': ('Bomb bay holds 24 bombs of three kinds · load by right-clicking with bombs', 'Bombenschacht fasst 24 Bomben in drei Arten · Laden: mit Bomben rechtsklicken'),
    'tooltip.militarymod.heavy_bomber_hint4': ('Left-click (hold) drops a carpet, right-click a single bomb, V switches the kind · the bomb sight marks the impact point · Z: bomb-sight camera, mouse wheel: camera distance', 'Linksklick (halten) wirft einen Teppich, Rechtsklick eine einzelne Bombe, V wechselt die Art · das Bombenzielgerät zeigt den Aufschlagpunkt · Z: Bombenvisier-Kamera, Mausrad: Kameraabstand'),
    'tooltip.militarymod.heavy_bomber_hint5': ('Bombs aboard explode with the aircraft · iron block repairs · sneak + empty hand packs up', 'Bomben an Bord explodieren mit dem Flugzeug · Eisenblock repariert · Schleichen + leere Hand: einpacken'),
    'tooltip.militarymod.giant_bomb1': ('Dropped by the heavy bomber: one enormous explosion, a crater 20 blocks across', 'Vom schweren Bomber abgeworfen: eine gewaltige Explosion, Krater von 20 Blöcken'),
    'tooltip.militarymod.incendiary_bomb1': ('Dropped by the heavy bomber: sets the ground and everything on it ablaze in a 10 block radius', 'Vom schweren Bomber abgeworfen: setzt Boden und alles darauf im Umkreis von 10 Blöcken in Brand'),
    # --- claymore, C4, radio detonator, smoke grenade
    'block.militarymod.claymore': ('Claymore Mine', 'Claymore-Mine'),
    'block.militarymod.c4': ('C4 Charge', 'C4-Ladung'),
    'entity.militarymod.smoke_grenade': ('Smoke Grenade', 'Rauchgranate'),
    'tooltip.militarymod.claymore1': ('Directional mine: sprays shrapnel in a 38 degree cone up to 10 blocks', 'Richtmine: streut Splitter in einem 38-Grad-Kegel bis 10 Blöcke weit'),
    'tooltip.militarymod.claymore2': ('Fires by itself when a foe walks in front of it, or by radio detonator', 'Zündet von selbst, wenn ein Feind davor läuft, oder per Funkzünder'),
    'tooltip.militarymod.claymore3': ('Faces away from you when placed · carries your team colour · sneak + empty hand defuses', 'Zeigt beim Platzieren von dir weg · trägt deine Teamfarbe · Schleichen + leere Hand entschärft'),
    'tooltip.militarymod.c41': ('Powerful explosive charge: set off only by radio detonator', 'Kräftige Sprengladung: wird nur per Funkzünder gezündet'),
    'tooltip.militarymod.c42': ('A radio detonator must be in your inventory when you place it', 'Beim Platzieren muss ein Funkzünder im Inventar sein'),
    'tooltip.militarymod.c43': ('Sneak + empty hand picks it up again · it sets off other charges in a chain', 'Schleichen + leere Hand hebt sie wieder auf · sie zündet andere Ladungen in einer Kette'),
    'tooltip.militarymod.detonator.linked': ('Linked charges: %s / %s', 'Verbundene Ladungen: %s / %s'),
    'tooltip.militarymod.detonator1': ('Right-click: sets off every linked C4 charge and claymore within 256 blocks', 'Rechtsklick: zündet alle verbundenen C4-Ladungen und Claymores im Umkreis von 256 Blöcken'),
    'tooltip.militarymod.detonator2': ('Charges placed while it is in your inventory are linked automatically · sneak + right-click forgets all', 'Ladungen, die du mit ihm im Inventar platzierst, werden automatisch verbunden · Schleichen + Rechtsklick vergisst alle'),
    'tooltip.militarymod.smoke_grenade1': ('Thrown like a hand grenade: after 1.5 seconds it makes a thick cloud of smoke for 30 seconds', 'Wird wie eine Handgranate geworfen: nach 1,5 Sekunden entsteht für 30 Sekunden eine dichte Rauchwolke'),
    'tooltip.militarymod.smoke_grenade2': ('Soldiers and sentry turrets cannot see through the smoke, so they do not shoot into it', 'Soldaten und Selbstschussanlagen sehen nicht durch den Rauch und schießen deshalb nicht hinein'),
    'message.militarymod.c4_needs_detonator': ('You need a radio detonator in your inventory to place C4', 'Zum Platzieren von C4 brauchst du einen Funkzünder im Inventar'),
    'message.militarymod.charge_linked': ('Charge linked to your radio detonator', 'Ladung mit deinem Funkzünder verbunden'),
    'message.militarymod.c4_removed': ('C4 charge picked up', 'C4-Ladung aufgenommen'),
    'message.militarymod.detonator_cleared': ('Detonator forgot all charges', 'Funkzünder hat alle Ladungen vergessen'),
    'message.militarymod.detonator_none': ('No charges linked – place C4 or a claymore with the detonator in your inventory', 'Keine Ladungen verbunden – platziere C4 oder eine Claymore mit dem Funkzünder im Inventar'),
    'message.militarymod.detonator_fired': ('BOOM! %s charges detonated (%s still linked)', 'BUMM! %s Ladungen gezündet (%s noch verbunden)'),
    'message.militarymod.detonator_out_of_range': ('Out of radio range – no charge reached (%s linked)', 'Außer Funkreichweite – keine Ladung erreicht (%s verbunden)'),

    # --- drones
    'entity.militarymod.recon_drone': ('Reconnaissance Drone', 'Aufklärungsdrohne'),
    'entity.militarymod.kamikaze_drone': ('Kamikaze Drone', 'Kamikaze-Drohne'),
    'message.militarymod.drone_empty': ('The battery is empty', 'Der Akku ist leer'),
    'message.militarymod.drone_ground': ('ground', 'Boden'),
    'message.militarymod.drone_marked': ('Marked: %s at X %s Y %s Z %s (%s m) – copied to your target designator', 'Markiert: %s bei X %s Y %s Z %s (%s m) – auf deinen Zielmarkierer übertragen'),
    'message.militarymod.drone_marked_free': ('Marked: %s at X %s Y %s Z %s (%s m) – no target designator in your inventory', 'Markiert: %s bei X %s Y %s Z %s (%s m) – kein Zielmarkierer im Inventar'),
    'message.militarymod.drone_no_target': ('Nothing in the crosshair', 'Nichts im Fadenkreuz'),
    'message.militarymod.drone_not_yours': ('This drone belongs to someone else', 'Diese Drohne gehört jemand anderem'),
    'message.militarymod.drone_released': ('Link released – the drone hovers in place (right-click it to take over again)', 'Verbindung getrennt – die Drohne schwebt auf der Stelle (Rechtsklick: wieder übernehmen)'),
    'message.militarymod.drone_signal_lost': ('Signal lost!', 'Signal verloren!'),
    'message.militarymod.drone_signal_weak': ('Signal getting weak – fly back', 'Signal wird schwach – flieg zurück'),
    'hud.militarymod.drone.battery': ('Battery %s%%', 'Akku %s%%'),
    'hud.militarymod.drone.signal': ('Signal %s%%', 'Signal %s%%'),
    'hud.militarymod.drone.flight': ('Y %s · %s km/h · %s m from you', 'Y %s · %s km/h · %s m von dir'),
    'hud.militarymod.drone.range': ('%s m', '%s m'),
    'hud.militarymod.drone.warhead': ('WARHEAD ARMED', 'SPRENGKOPF SCHARF'),
    'hud.militarymod.drone.keys_fly': ('WASD fly · Space / Shift up / down · Sprint boost', 'WASD fliegen · Leertaste / Shift hoch / runter · Sprint Turbo'),
    'hud.militarymod.drone.keys_recon': ('Left-click: mark target · %s: back to your body', 'Linksklick: Ziel markieren · %s: zurück in deinen Körper'),
    'hud.militarymod.drone.keys_kamikaze': ('You fly where you look · Left-click: detonate · %s: back to your body', 'Du fliegst, wohin du schaust · Linksklick: zünden · %s: zurück in deinen Körper'),
    'tooltip.militarymod.recon_drone1': ('Right-click: launch and look through its camera (5 minutes of battery, 300 blocks of range)', 'Rechtsklick: starten und durch die Kamera schauen (5 Minuten Akku, 300 Blöcke Reichweite)'),
    'tooltip.militarymod.recon_drone2': ('Left-click marks what the camera sees: it glows for everyone and goes onto a target designator in your inventory', 'Linksklick markiert, was die Kamera sieht: es leuchtet für alle und geht auf einen Zielmarkierer im Inventar'),
    'tooltip.militarymod.kamikaze_drone1': ('Right-click: launch and look through its camera (100 seconds of battery, 220 blocks of range)', 'Rechtsklick: starten und durch die Kamera schauen (100 Sekunden Akku, 220 Blöcke Reichweite)'),
    'tooltip.militarymod.kamikaze_drone2': ('Fast, with a warhead: goes off on impact, on left-click or when the battery runs out. It does not tell friend from foe!', 'Schnell, mit Sprengkopf: explodiert beim Aufprall, per Linksklick oder wenn der Akku leer ist. Sie unterscheidet nicht zwischen Freund und Feind!'),
    'tooltip.militarymod.drone_hint': ('Your body stands defenceless meanwhile – if it takes damage, the link breaks · right-click the drone to take over again, sneak + right-click packs it up', 'Dein Körper steht währenddessen schutzlos da – nimmt er Schaden, bricht die Verbindung ab · Rechtsklick auf die Drohne: wieder übernehmen, Schleichen + Rechtsklick: einpacken'),

    'tooltip.militarymod.bunker_buster1': ('Dropped by the heavy bomber: digs through up to 16 blocks of rock and goes off deep underground', 'Vom schweren Bomber abgeworfen: gräbt sich durch bis zu 16 Blöcke Gestein und detoniert tief unter der Erde'),
    # --- artillery: mortar and howitzer
    'entity.militarymod.mortar': ('Mortar', 'Mörser'),
    'entity.militarymod.howitzer': ('Howitzer', 'Haubitze'),
    'entity.militarymod.mortar_shell': ('Mortar Shell', 'Mörsergranate'),
    'entity.militarymod.smoke_mortar_shell': ('Smoke Mortar Shell', 'Mörser-Rauchgranate'),
    'message.militarymod.artillery_not_yours': ('This gun belongs to another team', 'Dieses Geschütz gehört einem anderen Team'),
    'message.militarymod.artillery_designator_empty': ('Your target designator has no target yet – mark one first', 'Dein Zielmarkierer hat noch kein Ziel – markiere erst eins'),
    'message.militarymod.artillery_too_close': ('Target too close: %s m (minimum %s m)', 'Ziel zu nah: %s m (mindestens %s m)'),
    'message.militarymod.artillery_too_far': ('Target out of range: %s m (maximum %s m)', 'Ziel außer Reichweite: %s m (höchstens %s m)'),
    'message.militarymod.artillery_target_set': ('%s aimed at X %s Y %s Z %s – %s m, flight time about %s s', '%s auf X %s Y %s Z %s ausgerichtet – %s m, Flugzeit etwa %s s'),
    'message.militarymod.artillery_wrong_shell': ('%s cannot fire %s', '%s kann %s nicht verschießen'),
    'message.militarymod.artillery_full': ('%s is fully loaded', '%s ist voll geladen'),
    'message.militarymod.artillery_too_damaged': ('Too badly damaged to be packed up – repair it with an iron block first', 'Zu stark beschädigt zum Einpacken – erst mit einem Eisenblock reparieren'),
    'message.militarymod.artillery_no_target': ('%s has no target – right-click it with a marked target designator', '%s hat kein Ziel – mit einem markierten Zielmarkierer rechtsklicken'),
    'message.militarymod.artillery_no_target_short': ('none', 'keins'),
    'message.militarymod.artillery_empty': ('%s is empty – load shells first', '%s ist leer – erst Granaten laden'),
    'message.militarymod.artillery_laying': ('%s is laying on the target…', '%s richtet sich auf das Ziel aus…'),
    'message.militarymod.artillery_fired': ('%s: Fire! %s shells left', '%s: Feuer! Noch %s Granaten'),
    'message.militarymod.artillery_ready': ('ready', 'bereit'),
    'message.militarymod.artillery_reloading': ('reloading %s s', 'lädt nach %s s'),
    'message.militarymod.artillery_status': ('%s: %s/%s shells · target %s · %s', '%s: %s/%s Granaten · Ziel %s · %s'),
    'tooltip.militarymod.mortar1': ('Light mortar: shoots %s to %s blocks, lobs shells high over walls and hills', 'Leichter Mörser: schießt %s bis %s Blöcke weit und wirft Granaten hoch über Mauern und Hügel'),
    'tooltip.militarymod.mortar2': ('Holds %s shells, reloads in 3 seconds · takes high explosive and smoke shells', 'Fasst %s Granaten, lädt in 3 Sekunden nach · nimmt Spreng- und Rauchgranaten'),
    'tooltip.militarymod.howitzer1': ('Heavy howitzer: shoots %s to %s blocks, a big explosion for every shell', 'Schwere Haubitze: schießt %s bis %s Blöcke weit, jede Granate bringt eine große Explosion'),
    'tooltip.militarymod.howitzer2': ('Holds %s shells, reloads in 7 seconds · fires 105 mm howitzer shells', 'Fasst %s Granaten, lädt in 7 Sekunden nach · verschießt 105-mm-Granaten'),
    'tooltip.militarymod.artillery_hint': ('Right-click with a marked target designator: set the target (from satellite, spy plane or drone) · right-click with shells: load · empty hand: fire · sneak + empty hand: pack up', 'Rechtsklick mit markiertem Zielmarkierer: Ziel setzen (von Satellit, Spionageflugzeug oder Drohne) · Rechtsklick mit Granaten: laden · leere Hand: feuern · Schleichen + leere Hand: einpacken'),
    'tooltip.militarymod.mortar_shell1': ('For the mortar: high explosive. The longer the shot, the wider it scatters', 'Für den Mörser: Sprenggranate. Je weiter der Schuss, desto größer die Streuung'),
    'tooltip.militarymod.smoke_mortar_shell1': ('For the mortar: lays a wide smoke screen where it lands. Soldiers and sentry turrets cannot see through it', 'Für den Mörser: legt eine breite Nebelwand, wo sie landet. Soldaten und Selbstschussanlagen sehen nicht hindurch'),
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

    # --- claymore (one model per team colour, rotated by facing) and C4
    marks = ('none', 'red', 'blue', 'green', 'yellow')
    for mark in marks:
        write(f'assets/{NS}/models/block/claymore_{mark}.json', {"parent": "minecraft:block/block", "textures": {
            "particle": f"{NS}:block/claymore_side", "side": f"{NS}:block/claymore_side", "front": f"{NS}:block/claymore_front_{mark}"},
            "elements": [
                # curved front plate facing north, casing behind it, two folding legs
                el([3, 2, 6.5], [13, 6, 7.5], {'n': '#front', 's': '#side', 'e': '#side', 'w': '#side', 'u': '#side', 'd': '#side'}),
                el([4, 2, 7.5], [12, 5.5, 9.5], {'n': '#side', 's': '#side', 'e': '#side', 'w': '#side', 'u': '#side', 'd': '#side'}),
                el([4, 0, 7.5], [5, 2, 8.5], {'n': '#side', 's': '#side', 'e': '#side', 'w': '#side', 'u': '#side', 'd': '#side'}),
                el([11, 0, 7.5], [12, 2, 8.5], {'n': '#side', 's': '#side', 'e': '#side', 'w': '#side', 'u': '#side', 'd': '#side'}),
            ]})
        write(f'assets/{NS}/models/block/c4_{mark}.json', {"parent": "minecraft:block/block", "textures": {
            "particle": f"{NS}:block/c4_side", "side": f"{NS}:block/c4_side", "top": f"{NS}:block/c4_top_{mark}"},
            "elements": [
                el([3, 0, 4], [13, 3, 12], {'n': '#side', 's': '#side', 'e': '#side', 'w': '#side', 'u': '#top', 'd': '#side'}),
                el([10.5, 3, 5], [11.5, 5.5, 6], {'n': '#side', 's': '#side', 'e': '#side', 'w': '#side', 'u': '#side', 'd': '#side'}),
            ]})
    rot = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    write(f'assets/{NS}/blockstates/claymore.json', {"variants": {
        f"facing={f},team={mark}": {"model": f"{NS}:block/claymore_{mark}", "y": y} for f, y in rot.items() for mark in marks}})
    write(f'assets/{NS}/blockstates/c4.json', {"variants": {f"team={mark}": {"model": f"{NS}:block/c4_{mark}"} for mark in marks}})
    for name in ('claymore', 'c4'):
        write(f'assets/{NS}/items/{name}.json', {"model": {"type": "minecraft:model", "model": f"{NS}:block/{name}_none"}})
        write(f'data/{NS}/loot_table/blocks/{name}.json', {"type": "minecraft:block", "random_sequence": f"{NS}:blocks/{name}", "pools": [{
            "rolls": 1, "bonus_rolls": 0, "entries": [{"type": "minecraft:item", "name": f"{NS}:{name}"}],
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

    shaped('smoke_grenade', ['SIS', 'CGC', ' S '], {'S': S, 'I': 'minecraft:iron_ingot', 'C': 'minecraft:charcoal', 'G': 'minecraft:gunpowder'}, 2)
    shaped('detonator', ['SES', 'SRS', ' B '], {'S': S, 'E': E, 'R': 'minecraft:redstone', 'B': 'minecraft:stone_button'})
    shaped('claymore', ['ISI', 'GTG', 'I I'], {'I': 'minecraft:iron_ingot', 'S': S, 'G': 'minecraft:gunpowder', 'T': 'minecraft:tnt'}, 1)
    shaped('c4', ['SGS', 'TET', 'SGS'], {'S': S, 'G': 'minecraft:gunpowder', 'T': 'minecraft:tnt', 'E': E}, 2)
    shaped('recon_drone', ['IEI', 'SGS', ' R '], {'I': 'minecraft:iron_ingot', 'E': E, 'S': S, 'G': 'minecraft:spyglass', 'R': 'minecraft:redstone_block'})
    shapeless('kamikaze_drone', ['recon_drone', 'minecraft:tnt'], 1)
    # artillery
    shaped('mortar', [' B ', 'SMS', 'SSS'], {'B': 'gun_barrel', 'M': 'gun_mechanism', 'S': S})
    shaped('howitzer', ['SBB', 'SMS', 'IEI'], {'S': S, 'B': 'gun_barrel', 'M': 'gun_mechanism', 'I': 'minecraft:iron_block', 'E': E})
    shaped('mortar_shell', [' S ', 'GTG', ' C '], {'S': S, 'G': 'minecraft:gunpowder', 'T': 'minecraft:tnt', 'C': 'minecraft:copper_ingot'}, 3)
    shapeless('smoke_mortar_shell', ['mortar_shell', 'smoke_grenade'], 1)
