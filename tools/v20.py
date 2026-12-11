"""Texts of the USB radio control for the drones (calibration screen, HUD), pulled in by gen_resources.py."""

ITEMS = []

NAMES = {}

C = 'screen.militarymod.controller.'

EXTRA = {
    'key.militarymod.controller': ('Drone radio: calibration', 'Drohnen-Funke: Kalibrierung'),
    # --- HUD
    'hud.militarymod.drone.radio': ('USB radio active', 'USB-Funke aktiv'),
    'hud.militarymod.drone.radio_centered': ('USB radio active - middle of the sticks re-measured', 'USB-Funke aktiv - Mitte der Knüppel neu gemessen'),
    'hud.militarymod.drone.radio_gas_mid': ('USB radio: bring the throttle stick to the middle first', 'USB-Funke: Gas-Knüppel erst in die Mitte bringen'),
    'hud.militarymod.drone.radio_gas_low': ('USB radio: push the throttle stick all the way down first', 'USB-Funke: Gas-Knüppel erst ganz nach unten'),
    'hud.militarymod.drone.radio_calibrate': ('USB radio found - %s: calibrate', 'USB-Funke gefunden - %s: kalibrieren'),
    # --- screen: general
    C + 'title': ('USB radio (Modelcraft RC flight simulator) - calibration', 'USB-Funke (Modelcraft RC-Flugsimulator) - Kalibrierung'),
    C + 'device': ('Device: %s (%s axes)', 'Gerät: %s (%s Achsen)'),
    C + 'no_device': ('No radio found - plug in the USB cable (the screen waits)', 'Keine Funke gefunden - USB-Kabel anstecken (der Bildschirm wartet)'),
    C + 'unavailable': ('The radio cannot be read: %s', 'Die Funke lässt sich nicht lesen: %s'),
    C + 'other_device': ('Next device', 'Nächstes Gerät'),
    C + 'raw': ('Raw axes', 'Rohwerte der Achsen'),
    C + 'step': ('Step %s of %s', 'Schritt %s von %s'),
    C + 'next': ('Next', 'Weiter'),
    C + 'skip': ('Skip', 'Überspringen'),
    C + 'detected': ('Found: axis A%s (%s %% of the travel)', 'Erkannt: Achse A%s (%s %% des Wegs)'),
    C + 'more': ('Axis A%s moves (%s %%) - go all the way to both ends', 'Achse A%s bewegt sich (%s %%) - bis an beide Anschläge'),
    C + 'nothing': ('Nothing moves yet', 'Noch bewegt sich nichts'),
    # --- screen: wizard steps
    C + 'center.title': ('Middle position', 'Mittelstellung'),
    C + 'center': ('Let go of both sticks so that they spring to the middle, and leave the radio alone. Then press Next (or Enter).',
        'Lass beide Knüppel los, damit sie in die Mitte federn, und rühr die Funke nicht an. Dann Weiter drücken (oder Enter).'),
    C + 'step.throttle.title': ('Throttle (left stick)', 'Gas (linker Knüppel)'),
    C + 'step.throttle': ('Move the throttle stick all the way down, then all the way UP. Leave it at the top, then Next.',
        'Bewege den Gas-Knüppel einmal ganz nach unten und dann ganz nach OBEN. Lass ihn oben, dann Weiter.'),
    C + 'step.yaw.title': ('Rudder (left stick, sideways)', 'Seitenruder (linker Knüppel seitlich)'),
    C + 'step.yaw': ('Push the left stick all the way left, then all the way RIGHT, and let go. Then Next.',
        'Drücke den linken Knüppel ganz nach links und dann ganz nach RECHTS, dann loslassen. Dann Weiter.'),
    C + 'step.pitch.title': ('Elevator (right stick)', 'Höhenruder (rechter Knüppel)'),
    C + 'step.pitch': ('Pull the right stick all the way back (towards you), then push it all the way FORWARD (away from you), and let go. Then Next.',
        'Ziehe den rechten Knüppel ganz zu dir her und drücke ihn dann ganz nach VORN (von dir weg), dann loslassen. Dann Weiter.'),
    C + 'step.roll.title': ('Aileron (right stick, sideways)', 'Querruder (rechter Knüppel seitlich)'),
    C + 'step.roll': ('Push the right stick all the way left, then all the way RIGHT, and let go. Then Next.',
        'Drücke den rechten Knüppel ganz nach links und dann ganz nach RECHTS, dann loslassen. Dann Weiter.'),
    C + 'step.camera.title': ('Knob CH5 (optional)', 'Drehknopf CH5 (optional)'),
    C + 'step.camera': ('Turn the CH5 knob all the way counter-clockwise, then all the way CLOCKWISE (it tilts the camera of the reconnaissance drone). Or Skip.',
        'Drehe den CH5-Knopf ganz gegen den Uhrzeigersinn und dann ganz IM Uhrzeigersinn (er neigt die Kamera des Aufklärers). Oder Überspringen.'),
    C + 'step.trigger.title': ('Switch CH6 (optional)', 'Schalter CH6 (optional)'),
    C + 'step.trigger': ('Flip the CH6 switch into both positions. Every flip later marks a target (reconnaissance) or sets the warhead off. Or Skip.',
        'Lege den CH6-Schalter in beide Stellungen um. Jedes Umlegen markiert später ein Ziel (Aufklärer) oder zündet den Sprengkopf. Oder Überspringen.'),
    # --- screen: overview
    C + 'test_title': ('Channels (move the sticks to test)', 'Kanäle (zum Testen die Knüppel bewegen)'),
    C + 'channel.throttle': ('Throttle', 'Gas'),
    C + 'channel.yaw': ('Rudder', 'Seitenruder'),
    C + 'channel.pitch': ('Elevator', 'Höhenruder'),
    C + 'channel.roll': ('Aileron', 'Querruder'),
    C + 'channel.camera': ('CH5 knob', 'CH5 Drehknopf'),
    C + 'channel.trigger': ('CH6 switch', 'CH6 Schalter'),
    C + 'short.throttle': ('Throttle', 'Gas'),
    C + 'short.yaw': ('Rudder', 'Seite'),
    C + 'short.pitch': ('Elev.', 'Höhe'),
    C + 'short.roll': ('Ail.', 'Quer'),
    C + 'short.camera': ('CH5', 'CH5'),
    C + 'short.trigger': ('CH6', 'CH6'),
    C + 'axis': ('A%s', 'A%s'),
    C + 'unassigned': ('not assigned', 'nicht belegt'),
    C + 'normal': ('Normal', 'Normal'),
    C + 'inverted': ('Inverted', 'Invertiert'),
    C + 'redo': ('Redo', 'Neu'),
    C + 'dead': ('Dead zone: %s %%', 'Totzone: %s %%'),
    C + 'expo': ('Expo: %s %%', 'Expo: %s %%'),
    C + 'rate': ('Rate: %s %%', 'Tempo: %s %%'),
    C + 'set_center': ('Set middle', 'Mitte setzen'),
    C + 'center_set': ('Middle set!', 'Mitte gesetzt!'),
    C + 'recalibrate': ('Calibrate again', 'Neu kalibrieren'),
    C + 'test_hint': ('Test: throttle up, elevator forward, stick right = bar to the RIGHT. Wrong way? Press Normal to invert.',
        'Test: Gas hoch, Höhenruder vor, Knüppel rechts = Balken nach RECHTS. Falsch herum? Auf „Normal“ klicken.'),
}


def recipes(shaped, shapeless):
    pass
