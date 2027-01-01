#!/usr/bin/env python3
"""Mixa o audio_manifest.json exportado pelo /amdiretor gravar sobre o .mp4 mudo.

Uso:
    python3 tools/cinematics/mux_audio.py <pasta_da_captura> [--ffmpeg ffmpeg] [--out saida.mp4]

Busca os .ogg primeiro em <pasta_da_captura>/audio/ e, se ausentes, resolve pelo
sounds.json do repositório em src/main/resources/assets/arsmagica2/.
"""
import argparse
import json
import subprocess
import sys
from pathlib import Path


def load_sounds_table(assets_root: Path):
    sounds_json = assets_root / "sounds.json"
    if not sounds_json.is_file():
        return {}
    data = json.loads(sounds_json.read_text(encoding="utf-8"))
    table = {}
    for key, entry in data.items():
        if not isinstance(entry, dict) or "sounds" not in entry:
            continue
        paths = []
        for item in entry["sounds"]:
            if isinstance(item, str):
                paths.append(item)
            elif isinstance(item, dict) and "name" in item:
                paths.append(item["name"])
        if paths:
            table[key] = paths
    return table


def resolve_file(capture_dir: Path, assets_root: Path, table: dict, entry: dict, seed_tick: int):
    resolved = entry.get("resolvedFile")
    if resolved:
        candidate = capture_dir / "audio" / resolved
        if candidate.is_file():
            return candidate
    sound_id = entry.get("id", "")
    if ":" in sound_id:
        domain, key = sound_id.split(":", 1)
    else:
        domain, key = "arsmagica2", sound_id
    if domain != "arsmagica2":
        return None
    variants = table.get(key)
    if not variants:
        return None
    rel = variants[abs(seed_tick * 31 + sum(ord(c) for c in key)) % len(variants)]
    if ":" in rel:
        _, rel = rel.split(":", 1)
    candidate = assets_root / "sounds" / f"{rel}.ogg"
    return candidate if candidate.is_file() else None


def build_command(ffmpeg: str, raw_video: Path, out_video: Path, tracks: list, total_sec: float):
    cmd = [ffmpeg, "-y", "-i", str(raw_video)]
    for tr in tracks:
        if tr["loop"]:
            cmd += ["-stream_loop", "-1"]
        cmd += ["-i", str(tr["file"])]

    parts = []
    for i, tr in enumerate(tracks):
        chain = f"[{i + 1}:a]aformat=sample_rates=44100:channel_layouts=stereo"
        pitch = tr.get("pitch", 1.0)
        if abs(pitch - 1.0) > 0.005:
            rate = max(8000, min(192000, round(44100 * pitch)))
            chain += f",asetrate={rate},aresample=44100"
        dur = tr.get("duration", 0.0)
        if dur > 0:
            chain += f",atrim=0:{dur:.3f},asetpts=PTS-STARTPTS"
        fade_in = tr.get("fade_in", 0.0)
        if fade_in > 0.01:
            chain += f",afade=t=in:st=0:d={fade_in:.3f}"
        fade_out = tr.get("fade_out", 0.0)
        if fade_out > 0.01 and dur > fade_out + 0.02:
            chain += f",afade=t=out:st={dur - fade_out:.3f}:d={fade_out:.3f}"
        vol = max(0.0, min(4.0, tr.get("volume", 1.0)))
        chain += f",volume={vol:.3f}"
        delay_ms = round(tr.get("start", 0.0) * 1000)
        if delay_ms > 0:
            chain += f",adelay={delay_ms}|{delay_ms}"
        chain += f"[a{i}]"
        parts.append(chain)

    if len(tracks) == 1:
        parts.append(f"[a0]atrim=0:{total_sec:.3f},alimiter=limit=0.95[aout]")
    else:
        inputs = "".join(f"[a{i}]" for i in range(len(tracks)))
        parts.append(
            f"{inputs}amix=inputs={len(tracks)}:duration=longest:dropout_transition=0:normalize=0,"
            f"atrim=0:{total_sec:.3f},alimiter=limit=0.95[aout]"
        )

    cmd += [
        "-filter_complex", ";".join(parts),
        "-map", "0:v:0",
        "-map", "[aout]",
        "-c:v", "copy",
        "-c:a", "aac",
        "-b:a", "192k",
        "-shortest",
        "-movflags", "+faststart",
        str(out_video),
    ]
    return cmd


def main():
    parser = argparse.ArgumentParser(description="Mixa audio_manifest.json no vídeo capturado pelo /amdiretor.")
    parser.add_argument("capture_dir", type=Path)
    parser.add_argument("--ffmpeg", default="ffmpeg")
    parser.add_argument("--raw", type=Path, default=None)
    parser.add_argument("--out", type=Path, default=None)
    parser.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()

    manifest_path = args.capture_dir / "audio_manifest.json"
    if not manifest_path.is_file():
        sys.exit(f"Manifest não encontrado: {manifest_path}")
    manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    scene = manifest["scene"]
    total_sec = float(manifest["durationSeconds"])
    raw_video = args.raw or (args.capture_dir / f"{scene}_raw.mp4")
    out_video = args.out or (args.capture_dir / f"{scene}.mp4")

    repo_root = Path(__file__).resolve().parents[2]
    assets_root = repo_root / "src/main/resources/assets/arsmagica2"
    table = load_sounds_table(assets_root)

    tracks = []
    missing = []
    for s in manifest.get("sounds", []):
        f = resolve_file(args.capture_dir, assets_root, table, s, int(s["tick"]))
        if f:
            tracks.append({"file": f, "start": float(s["sec"]), "duration": 0.0,
                           "volume": float(s["volume"]), "pitch": float(s.get("pitch", 1.0)), "loop": False})
        else:
            missing.append(s.get("id", "?"))
    for sc in manifest.get("score", []):
        f = resolve_file(args.capture_dir, assets_root, table, sc, int(sc["startTick"]))
        if f:
            dur = max(0.1, float(sc["endSec"]) - float(sc["startSec"]))
            fade_out = float(sc.get("fadeOutSec", 1.5)) if int(sc["endTick"]) < int(manifest["toTick"]) else 0.0
            tracks.append({"file": f, "start": float(sc["startSec"]), "duration": dur,
                           "volume": float(sc["volume"]), "pitch": 1.0, "loop": bool(sc.get("loop", False)),
                           "fade_out": fade_out})
        else:
            missing.append(sc.get("id", "?"))
    for lp in manifest.get("loops", []):
        f = resolve_file(args.capture_dir, assets_root, table, lp, int(lp["startTick"]))
        if f:
            dur = max(0.1, float(lp["endSec"]) - float(lp["startSec"]))
            samples = max(1, int(lp.get("samples", 1)))
            vol = float(lp.get("volumeSum", 0.5)) / samples
            fade = min(0.6, dur * 0.35)
            tracks.append({"file": f, "start": float(lp["startSec"]), "duration": dur,
                           "volume": vol, "pitch": float(lp.get("pitch", 1.0)), "loop": True,
                           "fade_in": fade, "fade_out": fade})
        else:
            missing.append(lp.get("id", "?"))

    if missing:
        print(f"Aviso: {len(missing)} som(ns) não resolvido(s): {', '.join(sorted(set(missing)))}", file=sys.stderr)
    if not tracks:
        sys.exit("Nenhuma faixa de áudio resolvida para mixagem.")

    cmd = build_command(args.ffmpeg, raw_video, out_video, tracks, total_sec)
    if args.dry_run:
        print(" ".join(cmd))
        return
    subprocess.run(cmd, check=True)
    print(f"Vídeo final gerado: {out_video}")


if __name__ == "__main__":
    main()
