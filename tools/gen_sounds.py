#!/usr/bin/env python3
"""Synthesises the mod's sound effects (drones, aircraft engines, rocket booster) and encodes them as mono OGG.

Every sound is generated from scratch with numpy (sine partials, filtered noise, pulse trains): no samples, no
recordings, nothing to license. The output is released under the same terms as the mod itself (CC0 as far as the
sound design goes, see docs/SOUNDS.md). Needs numpy and ffmpeg (with libvorbis).

Loops are built so that they repeat without a click: every tone has a whole number of cycles in the loop, noise is
shaped with a circular FFT filter, pulses wrap around the end. The game changes their pitch with the speed.

Usage: python3 tools/gen_sounds.py [name ...]    (no names: everything)
       python3 tools/gen_sounds.py --spectrograms OUTDIR   (also renders a PNG per sound for a visual check)
"""
import os, subprocess, sys, tempfile, wave
import numpy as np

SR = 44100
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources', 'assets', 'militarymod', 'sounds')
TWO_PI = 2.0 * np.pi


# ------------------------------------------------------------------ building blocks

def rng_for(name):
    return np.random.default_rng(sum(ord(c) * (i + 1) for i, c in enumerate(name)))


def shape(x, gain):
    """Circular filter: multiplies the spectrum with gain(f). Keeps a periodic signal periodic."""
    spec = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1.0 / SR)
    return np.fft.irfft(spec * gain(f), len(x))


def band(lo, hi, order=2):
    """Smooth band-pass magnitude response between lo and hi (Hz); lo = 0 for a low-pass, hi = 0 for a high-pass."""
    def g(f):
        f = np.maximum(f, 1e-6)
        out = np.ones_like(f)
        if lo > 0:
            out = out / np.sqrt(1.0 + (lo / f) ** (2 * order))
        if hi > 0:
            out = out / np.sqrt(1.0 + (f / hi) ** (2 * order))
        return out
    return g


def colored(n, rng, lo, hi, order=2):
    x = shape(rng.standard_normal(n), band(lo, hi, order))
    return x / (np.std(x) + 1e-12)


def peak(x, db=-2.0):
    x = x - np.mean(x)
    return x / (np.max(np.abs(x)) + 1e-12) * (10.0 ** (db / 20.0))


def tone(freq, n, phase=0.0):
    return np.sin(TWO_PI * freq * np.arange(n) / SR + phase)


def harmonics(f0, n, count, rolloff, rng, tilt=None):
    """Sum of harmonic partials with random phases and amplitude 1/h^rolloff."""
    t = np.arange(n) / SR
    y = np.zeros(n)
    for h in range(1, count + 1):
        a = 1.0 / h ** rolloff
        if tilt is not None:
            a *= tilt(h * f0)
        y += a * np.sin(TWO_PI * h * f0 * t + rng.uniform(0, TWO_PI))
    return y


def sweep(f_start, f_end, n, curve=1.0):
    """Instantaneous frequency glides from f_start to f_end; returns the phase (radians)."""
    u = (np.arange(n) / max(n - 1, 1)) ** curve
    f = f_start + (f_end - f_start) * u
    return TWO_PI * np.cumsum(f) / SR


def decay(n, seconds, start=0.0):
    t = np.maximum(np.arange(n) / SR - start, 0.0)
    return np.exp(-t / seconds) * ((np.arange(n) / SR) >= start)


def ramp(n, a, b):
    return np.linspace(a, b, n)


def fade(x, fade_in=0.004, fade_out=0.02):
    x = x.copy()
    i = int(fade_in * SR)
    o = int(fade_out * SR)
    if i > 0:
        x[:i] *= np.linspace(0, 1, i)
    if o > 0:
        x[-o:] *= np.linspace(1, 0, o)
    return x


def place(buf, start_sample, burst, wrap=False):
    """Adds a burst into buf at start_sample (wraps around the end for loops)."""
    n = len(buf)
    idx = start_sample + np.arange(len(burst))
    if wrap:
        np.add.at(buf, idx % n, burst)
    else:
        ok = idx < n
        np.add.at(buf, idx[ok], burst[ok])


def click(rng, length=0.004, hp=1500.0):
    n = int(length * SR)
    x = shape(rng.standard_normal(n), band(hp, 0))
    return x * np.exp(-np.arange(n) / (SR * length / 4.0))


def resonant_burst(rng, length, partials, noise_amt=0.3, noise_band=(300, 4000)):
    """One exhaust 'pop': damped sine partials [(freq, decay_seconds, amp)] plus a short noise burst."""
    n = int(length * SR)
    t = np.arange(n) / SR
    y = np.zeros(n)
    for f, d, a in partials:
        y += a * np.sin(TWO_PI * f * t + rng.uniform(0, 1.0)) * np.exp(-t / d)
    nz = shape(rng.standard_normal(n), band(*noise_band)) * np.exp(-t / (length / 6.0))
    return y + noise_amt * nz / (np.std(nz) + 1e-9) * 0.5


ENGINE_POP = [(290, 0.010, 1.0), (610, 0.007, 0.7), (1240, 0.005, 0.45), (2500, 0.003, 0.25)]


# ------------------------------------------------------------------ loops (2 s, tones have whole cycles)

def recon_loop(name):
    """Quadcopter: four slightly detuned motor tones (they beat against each other) with air noise and a thin whine."""
    rng = rng_for(name)
    T = 2.0
    n = int(SR * T)
    t = np.arange(n) / SR
    y = np.zeros(n)
    for k, f in enumerate([208.0, 212.5, 217.0, 221.5]):
        flutter = 1.0 + 0.12 * np.sin(TWO_PI * (3 + k) / T * t + k)
        y += flutter * harmonics(f, n, 16, 1.05, rng)
    y *= 0.22
    # electric whine of the motor drivers, drifting slowly
    for f, a in [(3100.0, 0.10), (4650.0, 0.06), (1550.0, 0.08)]:
        y += a * np.sin(TWO_PI * f * t + 0.8 * np.sin(TWO_PI * 1.0 / T * t))
    # air through the propellers
    y += 0.30 * colored(n, rng, 900, 6500, 2) * (1.0 + 0.2 * np.sin(TWO_PI * 5.0 / T * t))
    y += 0.10 * colored(n, rng, 120, 500, 2)
    return peak(shape(y, band(0, 9000, 2)), -3.0)


def kamikaze_loop(name):
    """Two-stroke 'moped' engine: irregular firing pulses through exhaust resonances plus a throbbing propeller."""
    rng = rng_for(name)
    T = 2.0
    n = int(SR * T)
    t = np.arange(n) / SR
    rate = 118
    pulses = np.zeros(n)
    for k in range(int(rate * T)):
        pos = (k + 0.5 + rng.normal(0, 0.06)) / rate * SR
        a = 1.0 + rng.normal(0, 0.16)
        if k % 7 == 3:
            a *= 0.45  # a lean cycle
        i = int(pos)
        frac = pos - i
        pulses[i % n] += a * (1 - frac)
        pulses[(i + 1) % n] += a * frac
    def exhaust(f):
        h = 0.03 * np.ones_like(f)
        for fc, bw, a in [(240, 90, 1.0), (520, 160, 0.8), (1100, 330, 0.55), (2300, 700, 0.35), (4200, 1200, 0.18)]:
            h += a / (1.0 + ((f - fc) / bw) ** 2)
        return h
    body = shape(pulses, exhaust)
    # sharp edge of every pop: noise gated by the pulse
    gate = shape(pulses, lambda f: 1.0 / (1.0 + 1j * f / 300.0)).real
    gate = np.maximum(gate, 0)
    snap = colored(n, rng, 1500, 7000, 2) * gate / (np.max(gate) + 1e-9)
    y = body / (np.std(body) + 1e-9) + 0.55 * snap
    # propeller: two blades, low throb with harmonics and a swish of air
    y += 0.55 * harmonics(54.0, n, 8, 0.9, rng) / 2.0
    y += 0.25 * colored(n, rng, 200, 2500, 2) * (1.0 + 0.5 * np.sin(TWO_PI * 54.0 * t))
    y = shape(y, band(60, 9500, 2))
    y = np.tanh(y / (2.2 * np.std(y)))  # the pops are peaky: squash them so that the engine is as loud as the other loops
    return peak(y, -3.0)


def falcon_loop(name):
    """Small turbojet: compressor whine with sidebands, a rough combustion roar and a low rumble."""
    rng = rng_for(name)
    T = 2.0
    n = int(SR * T)
    t = np.arange(n) / SR
    wob = 1.5 * np.sin(TWO_PI * 1.0 / T * t) + 0.8 * np.sin(TWO_PI * 3.0 / T * t + 1.0)  # radians of phase wobble
    whine = np.zeros(n)
    for f, a in [(2650.0, 0.45), (2638.0, 0.20), (2662.0, 0.20), (5300.0, 0.17), (1325.0, 0.16), (3975.0, 0.08)]:
        whine += a * np.sin(TWO_PI * f * t + wob * (f / 2650.0) + rng.uniform(0, 6))
    rough = 1.0 + 0.22 * np.sin(TWO_PI * 13.0 / T * t) + 0.14 * np.sin(TWO_PI * 29.0 / T * t + 2.0) + 0.08 * np.sin(TWO_PI * 47.0 / T * t)
    roar = colored(n, rng, 180, 2600, 2) * rough
    rumble = colored(n, rng, 40, 240, 2) * (1.0 + 0.3 * np.sin(TWO_PI * 6.0 / T * t))
    hiss = colored(n, rng, 3500, 10000, 2)
    y = 0.42 * roar + 0.38 * rumble + 0.62 * whine + 0.08 * hiss
    return peak(y, -3.0)


def falcon_wind_loop(name):
    """Air rushing past the camera (heard by the pilot of a falcon)."""
    rng = rng_for(name)
    T = 2.0
    n = int(SR * T)
    t = np.arange(n) / SR
    y = colored(n, rng, 120, 2400, 2) * (1.0 + 0.25 * np.sin(TWO_PI * 1.0 / T * t + 0.5) + 0.12 * np.sin(TWO_PI * 5.0 / T * t))
    y += 0.55 * colored(n, rng, 1800, 7000, 2) * (1.0 + 0.3 * np.sin(TWO_PI * 3.0 / T * t))
    y += 0.12 * np.sin(TWO_PI * 1100.0 * t + 0.4 * np.sin(TWO_PI * 1.0 / T * t))  # a faint whistle on the struts
    return peak(y, -3.0)


def jet_loop(name):
    """Fighter jet: a big turbofan. Roar, deep rumble, a lower whine than the little falcon, a turbulent flutter."""
    rng = rng_for(name)
    T = 2.0
    n = int(SR * T)
    t = np.arange(n) / SR
    rough = 1.0 + 0.18 * np.sin(TWO_PI * 9.0 / T * t) + 0.12 * np.sin(TWO_PI * 23.0 / T * t + 1.3) + 0.07 * np.sin(TWO_PI * 61.0 / T * t)
    roar = colored(n, rng, 120, 2200, 2) * rough
    rumble = colored(n, rng, 35, 180, 2) * (1.0 + 0.3 * np.sin(TWO_PI * 4.0 / T * t))
    air = colored(n, rng, 2500, 9000, 2)
    whine = np.zeros(n)
    for f, a in [(1480.0, 0.40), (1470.0, 0.18), (1490.0, 0.18), (2960.0, 0.14), (740.0, 0.22)]:
        whine += a * np.sin(TWO_PI * f * t + rng.uniform(0, 6) + 0.6 * np.sin(TWO_PI * 2.0 / T * t))
    y = 0.58 * roar + 0.58 * rumble + 0.18 * air + 0.34 * whine
    return peak(y, -3.0)


def helicopter_loop(name):
    """Helicopter: ten rotor slaps a second ('wop wop'), turbine whine, tail rotor buzz and the wash of the rotor."""
    rng = rng_for(name)
    T = 1.5
    n = int(SR * T)
    t = np.arange(n) / SR
    y = np.zeros(n)
    slaps = 15  # 10 per second
    for k in range(slaps):
        start = int((k / slaps) * n + rng.normal(0, 0.0006) * SR)
        ln = int(0.07 * SR)
        tt = np.arange(ln) / SR
        slap = shape(rng.standard_normal(ln), band(160, 1700, 2)) * np.exp(-tt / 0.016)
        slap = slap / (np.max(np.abs(slap)) + 1e-9) * (0.8 + 0.2 * rng.random())
        thump = np.sin(TWO_PI * (62.0 + 20.0 * np.exp(-tt / 0.02)) * tt) * np.exp(-tt / 0.028) * 1.1
        place(y, start, slap + thump, wrap=True)
    y *= 0.9
    y += 0.30 * colored(n, rng, 70, 900, 2) * (1.0 + 0.5 * np.sin(TWO_PI * 10.0 / T * t))
    y += 0.10 * harmonics(150.0, n, 10, 1.1, rng)  # tail rotor
    y += 0.07 * np.sin(TWO_PI * 2250.0 * t + 0.5 * np.sin(TWO_PI * 2.0 / T * t))  # turbine
    y += 0.06 * np.sin(TWO_PI * 540.0 * t)  # gearbox
    return peak(y, -3.0)


def gunship_loop(name):
    """Gunship: four heavy turboprops. A deep rumble whose engines drift against each other."""
    rng = rng_for(name)
    T = 2.0
    n = int(SR * T)
    t = np.arange(n) / SR
    y = np.zeros(n)
    for k, f in enumerate([66.0, 67.5, 69.0, 70.5]):
        wob = 1.0 + 0.10 * np.sin(TWO_PI * (2 + k) / T * t + k)
        y += wob * harmonics(f, n, 14, 0.85, rng)
    y *= 0.22
    y += 0.55 * colored(n, rng, 30, 400, 2) * (1.0 + 0.3 * np.sin(TWO_PI * 3.0 / T * t))
    y += 0.20 * colored(n, rng, 600, 3500, 2)
    return peak(shape(y, band(25, 5000, 2)), -3.0)


# ------------------------------------------------------------------ one-shots

def spin_up(name):
    """Drone motors start: a few clicks, then the tone climbs and the harmonics open up."""
    rng = rng_for(name)
    n = int(0.9 * SR)
    ph = sweep(70, 235, n, 0.55)
    env = np.minimum(np.arange(n) / (0.5 * SR), 1.0) ** 1.4
    y = sum((1.0 / h) * np.sin(h * ph + rng.uniform(0, 6)) for h in range(1, 13)) * env
    y += 0.25 * colored(n, rng, 800, 6000, 2) * env
    for at in (0.0, 0.045, 0.1):
        place(y, int(at * SR), 1.6 * click(rng, 0.005, 1200))
    return peak(fade(y, 0.002, 0.18), -2.0)


def engine_start(name):
    """Kamikaze drone: pull cord, a few coughs, then the engine catches and revs up to its idle."""
    rng = rng_for(name)
    n = int(1.5 * SR)
    y = np.zeros(n)
    # the pull cord: a ratcheting rattle
    t_rattle = int(0.30 * SR)
    for k in range(14):
        place(y, int(k / 14 * t_rattle), 0.55 * click(rng, 0.006, 900 + 80 * k))
    place(y, 0, 0.25 * shape(rng.standard_normal(t_rattle), band(300, 2500)) * np.linspace(0.2, 1, t_rattle) * np.linspace(1, 0.1, t_rattle) * 2)
    # coughs and the engine catching: pulses speed up from 5 per second to ~118
    pos = 0.32
    k = 0
    while pos < 1.35:
        rate = 5.0 + (118.0 - 5.0) * min(max((pos - 0.32) / 0.8, 0.0), 1.0) ** 1.8
        a = (0.55 + 0.45 * min((pos - 0.32) / 0.5, 1.0)) * (0.55 if k % 3 == 1 and pos < 0.85 else 1.0) * (1.0 + rng.normal(0, 0.12))
        scale = 1.0 + 0.5 * max(0.0, 1.0 - (pos - 0.32) / 0.5)  # early pops are fatter and lower
        burst = resonant_burst(rng, 0.03, [(f / scale, d * scale, am) for f, d, am in ENGINE_POP], 0.5)
        place(y, int(pos * SR), a * burst)
        pos += (1.0 / rate) * (1.0 + rng.normal(0, 0.06))
        k += 1
    return peak(fade(y, 0.001, 0.1), -2.0)


def spin_down(name):
    """Drone folded up: motors wind down, a latch clicks."""
    rng = rng_for(name)
    n = int(0.8 * SR)
    m = int(0.5 * SR)
    ph = sweep(225, 45, m, 0.7)
    env = np.exp(-np.arange(m) / (0.22 * SR))
    y = np.zeros(n)
    y[:m] = sum((1.0 / h) * np.sin(h * ph + rng.uniform(0, 6)) for h in range(1, 9)) * env
    y[:m] += 0.12 * colored(m, rng, 800, 5000, 2) * env
    place(y, int(0.52 * SR), 1.4 * click(rng, 0.006, 1800))
    place(y, int(0.60 * SR), 1.0 * click(rng, 0.005, 2600))
    return peak(fade(y, 0.002, 0.1), -2.0)


def booster(name):
    """Rocket booster of the falcon: ignition thump, a roaring burn of 0.8 s, crackle, a tail that fades behind it."""
    rng = rng_for(name)
    n = int(2.2 * SR)
    t = np.arange(n) / SR
    burn = np.clip(np.minimum(t / 0.015, 1.0) * np.where(t < 0.85, 1.0, np.exp(-(t - 0.85) / 0.45)), 0, 1)
    dark = colored(n, rng, 60, 1500, 2)
    bright = colored(n, rng, 500, 9000, 2)
    mix = np.clip(1.0 - t / 1.6, 0.0, 1.0)
    roar = (0.9 * dark + 1.0 * bright * (mix ** 1.5)) * burn
    thump = np.sin(TWO_PI * np.cumsum(30.0 + 70.0 * np.exp(-t / 0.05)) / SR) * np.exp(-t / 0.18) * 2.4
    crackle = np.zeros(n)
    for _ in range(int(260 * 1.4)):
        at = rng.uniform(0, 1.6)
        place(crackle, int(at * SR), rng.uniform(0.3, 1.0) * click(rng, 0.003, 2500) * (1.0 - at / 1.7))
    y = roar * 0.55 + thump + 0.35 * crackle
    # low end flutter of the burning grain
    y *= 1.0 + 0.12 * np.sin(TWO_PI * 38.0 * t) * burn
    return peak(fade(y, 0.001, 0.25), -1.5)


def hit(name):
    """A bullet or a splinter hits the drone: bright metal clang over a short thud."""
    rng = rng_for(name)
    n = int(0.45 * SR)
    t = np.arange(n) / SR
    y = np.zeros(n)
    for f, d, a in [(1210, 0.11, 1.0), (1890, 0.08, 0.7), (2630, 0.06, 0.55), (3470, 0.045, 0.4), (4800, 0.03, 0.25), (6100, 0.02, 0.15)]:
        y += a * np.sin(TWO_PI * f * t + rng.uniform(0, 6)) * np.exp(-t / d)
    y += 1.2 * np.sin(TWO_PI * 190.0 * t) * np.exp(-t / 0.03)
    place(y, 0, 1.5 * click(rng, 0.005, 2000))
    return peak(fade(y, 0.0005, 0.08), -2.0)


def crash(name):
    """A drone that is shot down: the motor coughs and dies, then it hits the ground and bits fly off."""
    rng = rng_for(name)
    n = int(1.6 * SR)
    y = np.zeros(n)
    pos = 0.0
    k = 0
    while pos < 0.55:
        u = pos / 0.55
        rate = 90.0 - 78.0 * u
        scale = 1.0 + 1.2 * u
        burst = resonant_burst(rng, 0.03, [(f / scale, d * scale, am) for f, d, am in ENGINE_POP], 0.5)
        place(y, int(pos * SR), (1.0 - 0.5 * u) * burst * (1.0 + rng.normal(0, 0.15)))
        pos += 1.0 / rate
        k += 1
    at = int(0.58 * SR)
    m = n - at
    tt = np.arange(m) / SR
    impact = shape(rng.standard_normal(m), band(0, 3200, 2)) * np.exp(-tt / 0.12) * 3.5
    impact += np.sin(TWO_PI * (55.0 + 70.0 * np.exp(-tt / 0.03)) * tt) * np.exp(-tt / 0.09) * 3.0
    place(y, at, impact)
    for _ in range(9):
        when = 0.62 + rng.uniform(0.0, 0.7) ** 1.3 * 0.9
        f = rng.uniform(1800, 5200)
        ln = int(0.06 * SR)
        s = np.arange(ln) / SR
        place(y, int(when * SR), rng.uniform(0.25, 0.7) * np.sin(TWO_PI * f * s) * np.exp(-s / 0.012))
    return peak(fade(y, 0.001, 0.2), -1.5)


def _beep(freq, length, n_total, start, rng_phase=0.0, partials=(1, 3, 5)):
    """A soft square-ish beep with a short attack and release."""
    m = int(length * SR)
    t = np.arange(m) / SR
    x = sum((1.0 / h) * np.sin(TWO_PI * freq * h * t + rng_phase) for h in partials)
    env = np.minimum(t / 0.006, 1.0) * np.minimum((length - t) / 0.012, 1.0)
    out = np.zeros(n_total)
    place(out, int(start * SR), x * env)
    return out


def link_up(name):
    """Radio link established: two rising digital beeps."""
    n = int(0.5 * SR)
    y = _beep(900.0, 0.09, n, 0.0) + _beep(1350.0, 0.12, n, 0.12)
    echo = np.roll(y, int(0.07 * SR)) * 0.25
    echo[:int(0.07 * SR)] = 0
    return peak(fade(y + echo, 0.001, 0.08), -3.0)


def link_weak(name):
    """Signal getting weak: two short beeps."""
    n = int(0.5 * SR)
    y = _beep(1100.0, 0.08, n, 0.0) + _beep(1100.0, 0.08, n, 0.16)
    return peak(fade(y, 0.001, 0.05), -3.0)


def link_lost(name):
    """Signal gone: static, a falling tone that stutters out."""
    rng = rng_for(name)
    n = int(1.1 * SR)
    t = np.arange(n) / SR
    ph = sweep(1500, 220, n, 0.8)
    gate = (np.sin(TWO_PI * np.cumsum(np.linspace(9, 26, n)) / SR) > -0.2).astype(float)
    gate = shape(gate, band(0, 400, 2))
    y = np.sin(ph) * gate * np.exp(-t / 0.55) * 0.9
    stat = colored(n, rng, 1500, 9000, 2) * (0.35 + 0.65 * gate) * np.exp(-t / 0.6) * 0.8
    stat *= (rng.random(n) > 0.0)
    return peak(fade(y + stat, 0.002, 0.2), -2.5)


def battery_low(name):
    """Battery or fuel low: three lower beeps."""
    n = int(0.9 * SR)
    y = _beep(740.0, 0.1, n, 0.0) + _beep(740.0, 0.1, n, 0.2) + _beep(740.0, 0.1, n, 0.4)
    return peak(fade(y, 0.001, 0.05), -3.0)


def target_mark(name):
    """Target marked: a sonar-like ping with a softer echo."""
    rng = rng_for(name)
    n = int(0.6 * SR)
    t = np.arange(n) / SR
    y = np.sin(TWO_PI * 1760.0 * t) * decay(n, 0.11)
    y += 0.8 * np.sin(TWO_PI * 2640.0 * t) * decay(n, 0.10, 0.11)
    y += 0.3 * np.sin(TWO_PI * 3520.0 * t) * decay(n, 0.06)
    place(y, 0, 0.5 * click(rng, 0.003, 3000))
    return peak(fade(y, 0.0005, 0.1), -3.0)


def warhead_armed(name):
    """Warhead armed: a relay click and a short rising chirp."""
    rng = rng_for(name)
    n = int(0.35 * SR)
    t = np.arange(n) / SR
    m = int(0.07 * SR)
    chirp = np.zeros(n)
    chirp[int(0.05 * SR):int(0.05 * SR) + m] = np.sin(sweep(1000, 1900, m)) * np.hanning(m)
    y = chirp
    place(y, 0, 1.4 * click(rng, 0.006, 1500))
    return peak(fade(y, 0.0005, 0.06), -3.0)


SOUNDS = {
    'drone_recon_loop': recon_loop,
    'drone_kamikaze_loop': kamikaze_loop,
    'drone_falcon_loop': falcon_loop,
    'drone_wind_loop': falcon_wind_loop,
    'jet_engine_loop': jet_loop,
    'helicopter_rotor_loop': helicopter_loop,
    'gunship_engine_loop': gunship_loop,
    'drone_spin_up': spin_up,
    'drone_engine_start': engine_start,
    'drone_spin_down': spin_down,
    'falcon_booster': booster,
    'drone_hit': hit,
    'drone_crash': crash,
    'drone_link_up': link_up,
    'drone_link_weak': link_weak,
    'drone_link_lost': link_lost,
    'drone_battery_low': battery_low,
    'drone_target_mark': target_mark,
    'drone_warhead_armed': warhead_armed,
}


# How far a sound carries in blocks (at volume 1; the game multiplies with the volume it is played at) and the
# subtitle that goes with it. Loops are heard far: they are the engines of things you want to hear coming.
# name -> (attenuation_distance or None for the default 16, subtitle text key)
META = {
    'drone_recon_loop': (30, 'drone_recon'),
    'drone_kamikaze_loop': (64, 'drone_kamikaze'),
    'drone_falcon_loop': (96, 'drone_falcon'),
    'drone_wind_loop': (None, 'drone_wind'),
    'jet_engine_loop': (96, 'jet_engine'),
    'helicopter_rotor_loop': (80, 'helicopter_rotor'),
    'gunship_engine_loop': (96, 'gunship_engine'),
    'drone_spin_up': (None, 'drone_spin_up'),
    'drone_engine_start': (32, 'drone_engine_start'),
    'drone_spin_down': (None, 'drone_spin_down'),
    'falcon_booster': (None, 'falcon_booster'),
    'drone_hit': (24, 'drone_hit'),
    'drone_crash': (32, 'drone_crash'),
    'drone_link_up': (None, 'drone_link'),
    'drone_link_weak': (None, 'drone_link'),
    'drone_link_lost': (None, 'drone_link'),
    'drone_battery_low': (None, 'drone_link'),
    'drone_target_mark': (24, 'drone_mark'),
    'drone_warhead_armed': (None, 'drone_armed'),
}


def write_sounds_json():
    import json
    path = os.path.join(OUT, '..', 'sounds.json')
    data = {}
    for name in SOUNDS:
        att, sub = META[name]
        entry = {'name': 'militarymod:' + name}
        if att:
            entry['attenuation_distance'] = att
        data[name] = {'sounds': [entry], 'subtitle': 'subtitles.militarymod.' + sub}
    with open(path, 'w', encoding='utf-8') as f:
        json.dump(data, f, indent=2)
        f.write('\n')


# ------------------------------------------------------------------ output

def write_wav(path, x):
    pcm = np.clip(x, -1.0, 1.0)
    with wave.open(path, 'wb') as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(SR)
        w.writeframes((pcm * 32767.0).astype('<i2').tobytes())


def encode(name, x):
    os.makedirs(OUT, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        wav = os.path.join(tmp, name + '.wav')
        write_wav(wav, x)
        subprocess.run(['ffmpeg', '-y', '-loglevel', 'error', '-i', wav, '-ac', '1', '-ar', str(SR), '-c:a', 'libvorbis', '-q:a', '5',
                        '-map_metadata', '-1', '-fflags', '+bitexact', '-flags:a', '+bitexact',
                        os.path.join(OUT, name + '.ogg')], check=True)


def spectrogram_png(path, x, secs=None):
    from PIL import Image
    win = 1024
    hop = 256
    w = np.hanning(win)
    frames = [np.abs(np.fft.rfft(x[i:i + win] * w)) for i in range(0, max(len(x) - win, 1), hop)]
    s = 20 * np.log10(np.array(frames).T + 1e-6)
    s = np.clip((s - (s.max() - 80)) / 80, 0, 1)[::-1]
    img = Image.fromarray((s * 255).astype('uint8')).convert('L')
    img = img.resize((min(img.width, 900), 300))
    img.save(path)


def main():
    args = sys.argv[1:]
    spec_dir = None
    if args and args[0] == '--spectrograms':
        spec_dir = args[1]
        os.makedirs(spec_dir, exist_ok=True)
        args = args[2:]
    names = args or list(SOUNDS)
    write_sounds_json()
    for name in names:
        x = SOUNDS[name](name)
        encode(name, x)
        loop = name.endswith('_loop')
        seam = abs(x[0] - x[-1]) / (np.mean(np.abs(np.diff(x))) + 1e-9)  # about 1 or less: no click at the loop point
        print(f'{name:24s} {len(x) / SR:5.2f}s  rms {20 * np.log10(np.std(x) + 1e-9):6.1f} dB  peak {20 * np.log10(np.max(np.abs(x))):5.1f} dB'
              + (f'  seam {seam:.2f}' if loop else ''))
        if spec_dir:
            spectrogram_png(os.path.join(spec_dir, name + '.png'), x)


if __name__ == '__main__':
    main()
