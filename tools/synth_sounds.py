#!/usr/bin/env python3
"""Synthesizes every sound of the game from scratch and writes them as OGG files.

Usage: python3 tools/synth_sounds.py   (needs numpy, scipy and ffmpeg)
The output is deterministic: same script, same sounds.
"""
import pathlib
import subprocess

import numpy as np
from scipy.signal import butter, fftconvolve, sosfilt

SR = 48_000  # native rate of practically every Android device, so nothing gets resampled
OUT = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/res/raw"
rng = np.random.default_rng(8)


def seconds(length):
    return np.arange(int(SR * length)) / SR


def note(semitones, base=261.63):
    return base * 2 ** (semitones / 12)


def lowpass(x, freq, order=2):
    return sosfilt(butter(order, min(freq, SR * 0.45), "low", fs=SR, output="sos"), x)


def bandpass(x, low, high):
    return sosfilt(butter(2, [low, high], "band", fs=SR, output="sos"), x)


def noise(length):
    return rng.standard_normal(int(SR * length))


def attack(x, ms):
    n = max(1, int(SR * ms / 1000))
    x = x.copy()
    x[:n] *= np.sin(np.linspace(0, np.pi / 2, n)) ** 2
    return x


def glide(start, end, length, bend):
    """Sine whose pitch falls or rises exponentially from start to end."""
    t = seconds(length)
    freq = end + (start - end) * np.exp(-t / bend)
    return np.sin(2 * np.pi * np.cumsum(freq) / SR)


def mallet(freq, length=0.6, brightness=0.5, decay=0.22):
    """Soft wooden mallet: a round fundamental, a warm octave and quickly fading bar partials."""
    t = seconds(length)
    partials = [
        (1.0, 1.0, decay), (2.0, 0.22, decay * 0.7),
        (3.93, 0.30 * brightness, decay * 0.32), (9.5, 0.10 * brightness, decay * 0.12),
    ]
    x = sum(a * np.sin(2 * np.pi * freq * m * t) * np.exp(-t / d) for m, a, d in partials if freq * m < SR * 0.42)
    knock = lowpass(noise(length), 1_800) * np.exp(-t / 0.006) * 0.25
    return attack(x + knock, 1.5)


def bell(freq, length=1.0, decay=0.35, index=1.4):
    """Glassy FM tone for the sparkle on top."""
    t = seconds(length)
    mod = np.sin(2 * np.pi * freq * 2.0 * t) * index * np.exp(-t / (decay * 0.35))
    return attack(np.sin(2 * np.pi * freq * t + mod) * np.exp(-t / decay), 3)


def pad(freq, length, rise, decay):
    """Warm detuned layer without any hard edge."""
    t = seconds(length)
    x = sum(np.sin(2 * np.pi * freq * k * d * t + p) / k ** 1.8
            for k in (1, 2, 3) for d, p in ((0.997, 0.0), (1.003, 1.3)))
    return x * (1 - np.exp(-t / rise)) * np.exp(-t / decay)


def thump(length=0.25, start=170, end=62, decay=0.07):
    return attack(glide(start, end, length, 0.028) * np.exp(-seconds(length) / decay), 1.5)


def mix(length, *layers):
    """Each layer is (signal, start in seconds, gain)."""
    out = np.zeros(int(SR * length))
    for x, start, gain in layers:
        i = int(SR * start)
        n = min(len(x), len(out) - i)
        out[i:i + n] += x[:n] * gain
    return out


def room(x, amount, length=0.5, tone=3_500):
    """Small stereo room, so the dry mono core stays punchy and the tail gets wide."""
    t = seconds(length)
    sides = []
    for _ in range(2):
        tail = lowpass(noise(length), tone) * np.exp(-t / (length * 0.26))
        tail[: int(SR * 0.006)] = 0
        tail /= np.sqrt(np.sum(tail ** 2))
        sides.append(x + amount * fftconvolve(x, tail)[: len(x)])
    return np.stack(sides, axis=1)


def master(x, peak):
    if x.ndim == 1:
        x = np.stack([x, x], axis=1)
    x = x - x.mean(axis=0)
    x = np.tanh(x / np.abs(x).max() * 1.25)  # gentle saturation adds body
    fade = min(len(x), int(SR * 0.03))
    x[-fade:] *= np.linspace(1, 0, fade)[:, None] ** 2
    return x / np.abs(x).max() * peak


def pickup():
    t = seconds(0.11)
    pop = glide(300, 560, 0.11, 0.03) * np.exp(-t / 0.028)
    return room(mix(0.18, (attack(pop, 2), 0, 1.0), (bandpass(noise(0.05), 900, 2_600) * np.exp(-seconds(0.05) / 0.008), 0, 0.12)), 0.12, 0.15)


def place():
    return room(mix(
        0.32, (thump(0.24, 210, 88, 0.055), 0, 1.0), (mallet(note(-5), 0.3, 0.35, 0.07), 0, 0.42),
        (lowpass(noise(0.04), 2_400) * np.exp(-seconds(0.04) / 0.005), 0, 0.22),
    ), 0.14, 0.2, 2_600)


def invalid():
    def dull(freq):
        return lowpass(mallet(freq, 0.25, 0.1, 0.075), 900)
    return room(mix(0.38, (dull(note(-10)), 0, 1.0), (dull(note(-14)), 0.095, 1.0)), 0.12, 0.2, 1_500)


PENTATONIC = [0, 2, 4, 7, 9, 12, 14, 16, 19, 21, 24, 26, 28, 31, 33, 36]


def clear(level):
    """Level 1 is a soft triad; each level climbs the scale and adds sparkle, body and length."""
    drive = (level - 1) / 7
    length = 0.75 + 0.55 * drive
    layers = [(thump(0.3, 150 + 60 * drive, 52, 0.08 + 0.05 * drive), 0, 0.75 + 0.35 * drive)]
    count = 3 + (level + 1) // 2
    step = 0.052 - 0.014 * drive
    for i in range(count):
        freq = note(PENTATONIC[level - 1 + i])
        layers.append((mallet(freq, 0.6, 0.45 + 0.55 * drive, 0.17 + 0.05 * drive), i * step, 0.62))
        if level >= 3:
            layers.append((bell(freq * 2, 0.7, 0.16 + 0.12 * drive), i * step, 0.07 + 0.17 * drive))
    sweep_len = 0.35 + 0.25 * drive
    t = seconds(sweep_len)
    air = bandpass(noise(sweep_len), 1_400 + 1_800 * drive, 5_000 + 5_000 * drive)
    layers.append((air * np.sin(np.pi * t / sweep_len) ** 2, 0.0, 0.05 + 0.13 * drive))
    if level >= 5:
        layers.append((pad(note(PENTATONIC[level - 1] - 12), length, 0.03, 0.3), 0.0, 0.16 * drive))
    return room(mix(length, *layers), 0.22 + 0.16 * drive, 0.5 + 0.2 * drive, 3_500 + 2_500 * drive)


def combo():
    length = 0.95
    t = seconds(0.3)
    whoosh = bandpass(noise(0.3), 500, 3_200) * (t / 0.3) ** 2 * np.exp(-((t - 0.24) / 0.09) ** 2)
    layers = [(whoosh, 0, 0.28), (thump(0.4, 190, 46, 0.12), 0.0, 1.0)]
    for i, s in enumerate((0, 7, 12, 16)):
        layers += [(mallet(note(s), 0.7, 0.9, 0.24), 0.03 + i * 0.03, 0.42), (bell(note(s + 12), 0.8, 0.26), 0.03 + i * 0.03, 0.13)]
    return room(mix(length, *layers), 0.34, 0.65, 5_000)


def highscore():
    length = 2.5
    layers = [(thump(0.5, 160, 49, 0.16), 0.48, 0.9)]
    for i, s in enumerate((0, 4, 7, 12)):
        layers += [(mallet(note(s), 0.8, 0.8, 0.28), i * 0.12, 0.6), (bell(note(s + 12), 0.9, 0.3), i * 0.12, 0.12)]
    for s in (-12, 0, 4, 7, 12):
        layers.append((pad(note(s), 2.0, 0.04, 0.6), 0.48, 0.17))
    for i, s in enumerate((16, 19, 24, 28, 31)):
        layers.append((bell(note(s + 12), 1.0, 0.32), 0.62 + i * 0.085, 0.10))
    return room(mix(length, *layers), 0.42, 0.9, 5_000)


def game_over():
    length = 2.1
    layers = []
    for i, s in enumerate((7, 4, 0, -5)):
        layers.append((mallet(note(s), 1.0, 0.3, 0.32), i * 0.19, 0.7))
        layers.append((lowpass(pad(note(s - 12), 1.1, 0.03, 0.3), 1_200), i * 0.19, 0.14))
    for s in (-24, -12, -8, -5):
        layers.append((lowpass(pad(note(s), 1.3, 0.08, 0.5), 1_000), 0.62, 0.15))
    return room(mix(length, *layers), 0.36, 0.9, 2_400)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    sounds = {
        "pickup": (pickup(), 0.42), "place": (place(), 0.72), "invalid": (invalid(), 0.55),
        "combo": (combo(), 0.80), "highscore": (highscore(), 0.85), "game_over": (game_over(), 0.75),
    }
    for level in range(1, 9):
        sounds[f"clear_{level}"] = (clear(level), 0.62 + 0.033 * level)
    for name, (signal, peak) in sounds.items():
        pcm = (master(signal, peak) * 32_767).astype("<i2").tobytes()
        subprocess.run(
            ["ffmpeg", "-v", "error", "-y", "-f", "s16le", "-ar", str(SR), "-ac", "2", "-i", "-",
             "-c:a", "libvorbis", "-q:a", "5", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact",
             str(OUT / f"{name}.ogg")],
            input=pcm, check=True,
        )


if __name__ == "__main__":
    main()
