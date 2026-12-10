"""Resources of the falcon loitering drone (fixed-wing, fired from the missile truck), pulled in by gen_resources.py.
Textures: gen_falcon.py."""

ITEMS = ['falcon_drone']

NAMES = {
    'falcon_drone': ('Falcon Loitering Drone', 'Falken-Drohne'),
}

EXTRA = {
    'entity.militarymod.falcon_drone': ('Falcon Loitering Drone', 'Falken-Drohne'),
    # --- item tooltips (the last line is shown dimmer)
    'tooltip.militarymod.falcon_drone1': ('Loitering drone for the mobile missile launcher: right-click the truck with it to load a rail (2 rails, mixed with missiles)',
        'Kampfdrohne für den Raketen-LKW: mit der Drohne den LKW rechtsklicken, um eine Schiene zu laden (2 Schienen, auch gemischt mit Raketen)'),
    'tooltip.militarymod.falcon_drone2': ('As the driver, right-click while the truck stands still: the rail swings up, a booster fires the falcon off and you fly it yourself',
        'Als Fahrer im Stand rechtsklicken: die Schiene schwenkt hoch, ein Booster schießt die Falke ab und du steuerst sie selbst'),
    'tooltip.militarymod.falcon_drone3': ('Very fast (200 to 275 km/h) but it only turns so sharply: mouse steers, W boosts, S brakes, left-click detonates · 45 s of fuel, up to 150 blocks of range',
        'Sehr schnell (200 bis 275 km/h), aber Kurven nur begrenzt eng: Maus lenkt, W Turbo, S bremst, Linksklick zündet · 45 s Treibstoff, bis zu 150 Blöcke Reichweite'),
    'tooltip.militarymod.falcon_drone4': ('Goes off on impact (power 5), friend and foe alike · R: back to your body, the falcon circles · right-click it: take over again',
        'Explodiert beim Aufprall (Stärke 5), Freund wie Feind · R: zurück in den Körper, die Falke kreist · Rechtsklick darauf: wieder übernehmen'),
    'tooltip.militarymod.truck_hint4': ('Falcon drone: right-click the truck with it to load · as driver, right-click launches it (standing still)',
        'Falken-Drohne: zum Laden den LKW damit rechtsklicken · als Fahrer startet Rechtsklick sie (im Stand)'),
    # --- missile truck
    'hud.militarymod.truck': ('Rail: %s | %s · Left-click: fire control · Right-click: launch falcon · Hull %s/%s',
        'Schiene: %s | %s · Linksklick: Feuerleitstand · Rechtsklick: Falke starten · Panzerung %s/%s'),
    'hud.militarymod.slot.falcon': ('Falcon', 'Falke'),
    'message.militarymod.falcon_loaded': ('Falcon drone loaded · as the driver, right-click launches it', 'Falken-Drohne geladen · als Fahrer startet Rechtsklick sie'),
    'message.militarymod.falcon_none': ('No falcon drone on the rails', 'Keine Falken-Drohne auf den Schienen'),
    # --- flying it
    'message.militarymod.drone_released_falcon': ('Link released – the falcon circles (right-click it to take over again)',
        'Verbindung getrennt – die Falke kreist (Rechtsklick: wieder übernehmen)'),
    'hud.militarymod.drone.fuel': ('Fuel %s%%', 'Treibstoff %s%%'),
    'hud.militarymod.drone.keys_fly_falcon': ('Mouse: steer · W boost · S brake', 'Maus: lenken · W Turbo · S bremsen'),
    'hud.militarymod.drone.keys_falcon': ('Left-click: detonate · %s: back to your body (the falcon circles)', 'Linksklick: zünden · %s: zurück in deinen Körper (die Falke kreist)'),
}


def recipes(shaped, shapeless):
    S, E = 'steel_ingot', 'electronics'
    shaped('falcon_drone', ['SES', 'RKR', 'SES'], {'S': S, 'E': E, 'R': 'rocket', 'K': 'kamikaze_drone'})
