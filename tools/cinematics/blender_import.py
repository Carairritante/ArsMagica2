#!/usr/bin/env python3
"""Importador AMCinematics -> Blender (bpy) para trailers em Cycles/EEVEE.

Lê o mesmo JSON declarativo de `assets/amcinematics/scenes/*.json` e opcionalmente a
malha binária `assets/arsmagica2/models/orathion.bin.gz`, reconstruindo câmera (pos,
look, FOV vertical, roll, cortes e as 11 curvas Scene.Ease), atores, marcadores de
eventos/áudio e o corpo do Orathion no sistema de coordenadas compatível com mapas
Minecraft 1.7.10 exportados via Mineways / jMc2Obj + MCprep.

Uso dentro do Blender (headless ou GUI):
    blender --background --python tools/cinematics/blender_import.py -- \\
        src/main/resources/assets/amcinematics/scenes/orathion_chegada.json \\
        --fps 60 --group 0 --anchor 0 64 0 --yaw 0 \\
        --save /tmp/orathion_chegada.blend

Validação fora do Blender (sem bpy instalado):
    python3 tools/cinematics/blender_import.py \\
        src/main/resources/assets/amcinematics/scenes/orathion_chegada.json --dry-run
"""
from __future__ import annotations

import argparse
import gzip
import json
import math
import struct
import sys
from pathlib import Path
from typing import Any, Dict, List, Optional, Sequence, Tuple

TPS = 20.0
MESH_SCALE = 1500.0
ORATHION_BLOCKS_PER_UNIT = 10.0
REPO_ROOT = Path(__file__).resolve().parents[2]
DEFAULT_ORATHION_BIN = REPO_ROOT / "src" / "main" / "resources" / "assets" / "arsmagica2" / "models" / "orathion.bin.gz"

MATERIAL_NAMES = {
    1: ("Orathion_Mantle", (0.09, 0.07, 0.16, 1.0), 0.72, 0.10, 0.0),
    2: ("Orathion_Gold", (0.90, 0.70, 0.26, 1.0), 0.28, 0.85, 0.15),
    3: ("Orathion_Skin", (0.20, 0.16, 0.28, 1.0), 0.65, 0.05, 0.0),
    4: ("Orathion_Eye", (0.30, 0.82, 1.00, 1.0), 0.15, 0.0, 2.5),
    5: ("Orathion_Cosmos", (0.04, 0.02, 0.11, 1.0), 0.45, 0.0, 0.35),
    6: ("Orathion_Face", (0.14, 0.12, 0.22, 1.0), 0.60, 0.10, 0.0),
    7: ("Orathion_Hair", (0.22, 0.14, 0.40, 1.0), 0.55, 0.05, 0.0),
    8: ("Orathion_Core", (1.00, 0.58, 0.18, 1.0), 0.20, 0.0, 3.0),
    9: ("Orathion_Gem", (0.68, 0.36, 1.00, 1.0), 0.15, 0.20, 1.8),
    10: ("Orathion_Tear", (0.42, 0.88, 1.00, 1.0), 0.15, 0.0, 2.0),
    11: ("Orathion_Plate", (0.28, 0.24, 0.38, 1.0), 0.40, 0.55, 0.0),
}

GROUP_LANES = [
    (1.85, -0.45, 0.86), (-1.85, -0.45, -0.39), (3.7, -0.92, -0.58), (-3.7, -0.92, 0.64),
    (0.96, -2.74, 3.05), (-0.96, -2.74, 2.5), (2.86, -2.74, 2.63), (-2.86, -2.74, 3.12),
    (4.76, -2.74, 3.31), (-4.76, -2.74, 2.48),
    (1.9, -4.65, 5.6), (-1.9, -4.65, 5.25), (3.8, -4.65, 5.1), (-3.8, -4.65, 5.65),
]


# ------------------------------------------------------------------ easing & math parity

def _cubic1d(t: float, a: float, b: float) -> float:
    v = 1.0 - t
    return 3.0 * v * t * (v * a + t * b) + t * t * t


def eval_ease(name: str, u: float, controls: Optional[Sequence[float]] = None) -> float:
    if u <= 0.0:
        return 0.0
    if u >= 1.0:
        return 1.0
    v = 1.0 - u
    if name == "linear":
        return u
    if name == "in":
        return u * u
    if name == "out":
        return u * (2.0 - u)
    if name == "inOut":
        return u * u * (3.0 - 2.0 * u)
    if name == "easeInExpo":
        return (math.pow(2.0, 10.0 * u) - 1.0) / 1023.0
    if name == "easeOutExpo":
        return 1.0 - (math.pow(2.0, 10.0 * v) - 1.0) / 1023.0
    if name == "easeOutCubic":
        return 1.0 - v * v * v
    if name == "easeInOutQuint":
        return 16.0 * (u ** 5) if u < 0.5 else 1.0 - 16.0 * (v ** 5)
    if name == "easeOutBack":
        return 1.0 + v * v * (1.70158 - 2.70158 * v)
    if name == "spring":
        return 1.0 - v * v * math.exp(-3.0 * u) * (math.cos(12.0 * u) + (5.0 / 12.0) * math.sin(12.0 * u))
    if name == "bezier":
        c = controls if controls and len(controls) == 4 else (0.4, 0.0, 0.2, 1.0)
        lo, hi = 0.0, 1.0
        for _ in range(24):
            m = 0.5 * (lo + hi)
            if _cubic1d(m, c[0], c[2]) < u:
                lo = m
            else:
                hi = m
        return _cubic1d(0.5 * (lo + hi), c[1], c[3])
    return u


def mix(a: float, b: float, u: float) -> float:
    return a + (b - a) * u


def ramp(t: float, a: float, b: float) -> float:
    u = max(0.0, min(1.0, (t - a) / (b - a)))
    return u * u * (3.0 - 2.0 * u)


def am_to_minecraft(local: Sequence[float], anchor: Tuple[float, float, float], yaw_deg: float) -> Tuple[float, float, float]:
    """Mesma transformação de Scene.rotate(local, yaw) somada à âncora (x, y, z) no mundo 1.7.10."""
    rad = math.radians(yaw_deg)
    s, c = math.sin(rad), math.cos(rad)
    right, up, forward = float(local[0]), float(local[1]), float(local[2])
    mx = anchor[0] - c * right - s * forward
    my = anchor[1] + up
    mz = anchor[2] - s * right + c * forward
    return (mx, my, mz)


def minecraft_to_blender(mc_pos: Tuple[float, float, float]) -> Tuple[float, float, float]:
    """Convenção Mineways / jMc2Obj + MCprep: (mx, my, mz) -> Blender (mx, -mz, my) com Z para cima."""
    mx, my, mz = mc_pos
    return (mx, -mz, my)


def am_to_blender(local: Sequence[float], anchor: Tuple[float, float, float], yaw_deg: float) -> Tuple[float, float, float]:
    return minecraft_to_blender(am_to_minecraft(local, anchor, yaw_deg))


# ------------------------------------------------------------------ scene sampling

def _same_vec(a: Sequence[float], b: Sequence[float]) -> bool:
    return float(a[0]) == float(b[0]) and float(a[1]) == float(b[1]) and float(a[2]) == float(b[2])


def _camera_tangent(keys: Sequence[Dict[str, Any]], i: int, axis: int, field: str, segment_slope: float) -> float:
    k = keys[i]
    before = keys[i - 1] if i > 0 and not k.get("cut") else None
    after = keys[i + 1] if i + 1 < len(keys) and not keys[i + 1].get("cut") else None
    if before is not None and _same_vec(before[field], k[field]):
        return 0.0
    if after is not None and _same_vec(k[field], after[field]):
        return 0.0
    if before is None or after is None:
        return segment_slope
    return (float(after[field][axis]) - float(before[field][axis])) / float(after["t"] - before["t"])


def _camera_hermite(keys: Sequence[Dict[str, Any]], i: int, axis: int, field: str, u: float, h: float) -> float:
    p0 = float(keys[i][field][axis])
    p1 = float(keys[i + 1][field][axis])
    slope = (p1 - p0) / h
    m0 = _camera_tangent(keys, i, axis, field, slope)
    m1 = _camera_tangent(keys, i + 1, axis, field, slope)
    u2 = u * u
    u3 = u2 * u
    return ((2.0 * u3 - 3.0 * u2 + 1.0) * p0 + (u3 - 2.0 * u2 + u) * h * m0
            + (-2.0 * u3 + 3.0 * u2) * p1 + (u3 - u2) * h * m1)


def sample_camera(scene: Dict[str, Any], time_tick: float, group_count: int = 0, aspect: float = 16.0 / 9.0) -> Dict[str, Any]:
    keys = scene.get("camera", [])
    if not keys:
        return {"pos": [0.0, 2.0, -5.0], "look": [0.0, 1.0, 0.0], "fov": 70.0, "roll": 0.0, "cut": False}
    i = 0
    while i + 1 < len(keys) and float(keys[i + 1]["t"]) <= time_tick:
        i += 1
    a = keys[i]
    b = keys[i + 1] if i + 1 < len(keys) else None
    if b is None or b.get("cut") or time_tick <= float(a["t"]):
        cam = {
            "pos": list(map(float, a["pos"])),
            "look": list(map(float, a["look"])),
            "fov": float(a.get("fov", 70.0)),
            "roll": float(a.get("roll", 0.0)),
            "cut": bool(a.get("cut") and abs(time_tick - float(a["t"])) < 1e-6),
        }
    else:
        h = float(b["t"]) - float(a["t"])
        u = eval_ease(b.get("ease", "linear"), (time_tick - float(a["t"])) / h, b.get("bezier"))
        cam = {
            "pos": [_camera_hermite(keys, i, k, "pos", u, h) for k in range(3)],
            "look": [_camera_hermite(keys, i, k, "look", u, h) for k in range(3)],
            "fov": max(10.0, min(150.0, mix(float(a.get("fov", 70.0)), float(b.get("fov", 70.0)), u))),
            "roll": mix(float(a.get("roll", 0.0)), float(b.get("roll", 0.0)), u),
            "cut": False,
        }
    if scene.get("groupArrival") and group_count > 0:
        cam = apply_group_arrival_frame(cam, time_tick, group_count, aspect)
    return cam


def apply_group_arrival_frame(cam: Dict[str, Any], time: float, count: int, aspect: float) -> Dict[str, Any]:
    out = {"pos": list(cam["pos"]), "look": list(cam["look"]), "fov": cam["fov"], "roll": cam["roll"], "cut": cam["cut"]}
    if time >= 123.0:
        spread = min(count, 8) / 8.0
        narrow_boost = 1.2 if aspect < 1.5 else 1.0
        if 216.0 <= time <= 252.0:
            out["pos"][2] -= (1.4 + 2.2 * spread) * narrow_boost
            out["pos"][1] += 0.25 * spread
            out["fov"] = min(88.0, out["fov"] + 3.0 * spread)
        elif 424.0 <= time <= 469.0:
            out["pos"][2] -= (1.6 + 2.8 * spread) * narrow_boost
            out["pos"][1] += 0.35 * spread
            out["fov"] = min(84.0, out["fov"] + 2.5 * spread)
        elif time >= 546.0:
            out["pos"][2] -= (1.3 + 2.4 * spread) * narrow_boost
            out["pos"][1] += 0.30 * spread
            out["fov"] = min(82.0, out["fov"] + 2.0 * spread)
        return out
    if count > 4:
        high = 5.6 if count > 10 else 3.1
        flight = 1.0 - ramp(time, 74.0, 102.0)
        tan_half = math.tan(math.radians(out["fov"] * 0.5))
        distance = max((4.5 + high * 0.54) / tan_half, 7.2 / (max(0.45, aspect) * tan_half))
        arc = 0.09 if time < 39.0 else (-0.1 + 0.114 * ramp(time, 39.0, 77.0) if time < 77.0 else 0.055)
        out["look"][1] += high * 0.41 * flight
        out["look"][2] -= 2.17 if count > 10 else 1.47
        out["pos"][0] = arc * distance
        out["pos"][1] = out["look"][1] + distance * (0.09 + 0.58 * ramp(time, 69.0, 103.0))
        out["pos"][2] = out["look"][2] + distance
        return out
    center = 0.9 if count == 1 else (0.92 if count == 3 else 0.0)
    width = 2.4 if count < 2 else (3.3 if count < 3 else (4.55 if count < 4 else 5.6))
    distance = max(5.05, width / (max(0.45, aspect) * math.tan(math.radians(out["fov"] * 0.5))))
    out["look"][0] = center
    out["look"][1] += 0.24 * (1.0 - ramp(time, 74.0, 100.0))
    out["look"][2] -= 0.26
    arc = 0.19 if time < 39.0 else (-0.16 + 0.19 * ramp(time, 39.0, 77.0) if time < 77.0 else 0.12)
    out["pos"][0] = center + arc * distance
    out["pos"][2] = out["look"][2] + distance + (1.05 if time < 39.0 else 0.0)
    out["pos"][1] = max(0.6, out["look"][1] + (-1.3 if time < 39.0 else (1.0 if time < 77.0 else -0.62)))
    return out


def normalize_actor_keys(raw_keys: Sequence[Dict[str, Any]]) -> List[Dict[str, Any]]:
    out: List[Dict[str, Any]] = []
    prev = {"t": 0.0, "pos": [0.0, 0.0, 0.0], "scale": 1.0, "alpha": 1.0, "open": 1.0, "yaw": 0.0, "tilt": 65.0}
    for item in raw_keys:
        k = {
            "t": float(item["t"]),
            "pos": [float(v) for v in item["pos"]] if "pos" in item else list(prev["pos"]),
            "scale": float(item.get("scale", prev["scale"])),
            "alpha": float(item.get("alpha", prev["alpha"])),
            "open": float(item.get("open", prev["open"])),
            "yaw": float(item.get("yaw", prev["yaw"])),
            "tilt": float(item.get("tilt", prev["tilt"])),
            "ease": str(item.get("ease", "inOut")),
            "bezier": item.get("bezier"),
        }
        out.append(k)
        prev = k
    return out


def sample_actor(keys: Sequence[Dict[str, Any]], time_tick: float) -> Optional[Dict[str, Any]]:
    if not keys or time_tick < keys[0]["t"] or time_tick > keys[-1]["t"]:
        return None
    i = 0
    while i + 2 < len(keys) and keys[i + 1]["t"] <= time_tick:
        i += 1
    a = keys[i]
    b = keys[min(i + 1, len(keys) - 1)]
    u = 0.0 if b["t"] == a["t"] else eval_ease(b["ease"], (time_tick - a["t"]) / (b["t"] - a["t"]), b.get("bezier"))
    bounded = max(0.0, min(1.0, u))
    return {
        "pos": [mix(a["pos"][k], b["pos"][k], u) for k in range(3)],
        "scale": mix(a["scale"], b["scale"], bounded),
        "alpha": mix(a["alpha"], b["alpha"], bounded),
        "open": mix(a["open"], b["open"], bounded),
        "yaw": mix(a["yaw"], b["yaw"], u),
        "tilt": mix(a["tilt"], b["tilt"], u),
    }


# ------------------------------------------------------------------ orathion.bin.gz decoder

def decode_orathion_bin(path: Path) -> List[Dict[str, Any]]:
    """Decodifica `orathion.bin.gz` em Python puro (compatível com OrathionBody.java)."""
    with gzip.open(path, "rb") as fh:
        raw = fh.read()
    off = 0
    magic, mesh_count = struct.unpack_from(">ii", raw, off)
    off += 8
    if magic != 0x4F524154:
        raise ValueError(f"Magic inválido em {path}: {magic:#x}")
    meshes: List[Dict[str, Any]] = []
    for _ in range(mesh_count):
        v_count, t_count = struct.unpack_from(">ii", raw, off)
        off += 8
        idx_count = t_count * 3
        pos_cols = []
        for _k in range(3):
            deltas = struct.unpack_from(f">{v_count}h", raw, off)
            off += 2 * v_count
            col = [0] * v_count
            acc = 0
            for i, d in enumerate(deltas):
                acc = ((acc + d + 32768) & 0xFFFF) - 32768
                col[i] = acc
            pos_cols.append(col)
        byte_cols = []
        for _k in range(10):
            deltas = raw[off:off + v_count]
            off += v_count
            col = [0] * v_count
            acc = 0
            for i, d in enumerate(deltas):
                acc = (acc + d) & 0xFF
                col[i] = acc
            byte_cols.append(col)
        indices = [0] * idx_count
        for shift in (24, 16, 8, 0):
            plane = raw[off:off + idx_count]
            off += idx_count
            for i, b in enumerate(plane):
                indices[i] |= b << shift
        nxt = 0
        for i in range(idx_count):
            indices[i] = nxt - indices[i]
            if indices[i] + 1 > nxt:
                nxt = indices[i] + 1
        # Converte para unidades de bloco em espaço Blender (x = -right, y = -forward, z = up)
        verts = []
        for i in range(v_count):
            ux = (pos_cols[0][i] / MESH_SCALE) * ORATHION_BLOCKS_PER_UNIT
            uy = (pos_cols[1][i] / MESH_SCALE) * ORATHION_BLOCKS_PER_UNIT
            uz = (pos_cols[2][i] / MESH_SCALE) * ORATHION_BLOCKS_PER_UNIT
            verts.append((-ux, -uz, uy))
        faces = [(indices[i], indices[i + 2], indices[i + 1]) for i in range(0, idx_count, 3)]
        materials = byte_cols[4]
        meshes.append({"vertices": verts, "faces": faces, "vertex_materials": materials})
    return meshes


# ------------------------------------------------------------------ Blender import

def import_into_blender(scene: Dict[str, Any], args: argparse.Namespace) -> None:
    import bpy  # type: ignore
    from mathutils import Euler, Matrix, Vector  # type: ignore

    bscene = bpy.context.scene
    if not args.keep_default:
        default_cube = bpy.data.objects.get("Cube")
        if default_cube is not None and default_cube.type == "MESH":
            bpy.data.objects.remove(default_cube, do_unlink=True)
    fps = int(args.fps)
    duration_ticks = int(scene["duration"])
    total_frames = max(1, int(round(duration_ticks * fps / TPS)))
    bscene.render.fps = fps
    bscene.frame_start = 1
    bscene.frame_end = total_frames
    bscene.render.resolution_x = args.res_x
    bscene.render.resolution_y = args.res_y
    aspect = args.res_x / float(max(1, args.res_y))

    coll_name = f"AMCinematics_{Path(args.scene).stem}"
    coll = bpy.data.collections.new(coll_name)
    bscene.collection.children.link(coll)

    anchor = (args.anchor[0], args.anchor[1], args.anchor[2])
    yaw_deg = float(args.yaw)

    # Câmera com FOV vertical exato (sensor_fit = VERTICAL, sensor_height = 24 mm)
    cam_data = bpy.data.cameras.new(f"{coll_name}_Camera")
    cam_data.sensor_fit = "VERTICAL"
    cam_data.sensor_height = 24.0
    cam_data.clip_start = 0.1
    cam_data.clip_end = 4000.0
    cam_obj = bpy.data.objects.new(f"{coll_name}_Camera", cam_data)
    coll.objects.link(cam_obj)
    bscene.camera = cam_obj

    target_obj = bpy.data.objects.new(f"{coll_name}_LookTarget", None)
    target_obj.empty_display_type = "PLAIN_AXES"
    target_obj.empty_display_size = 1.5
    coll.objects.link(target_obj)

    for frame in range(1, total_frames + 1):
        tick = (frame - 1) * TPS / float(fps)
        c = sample_camera(scene, tick, args.group, aspect)
        pos_b = Vector(am_to_blender(c["pos"], anchor, yaw_deg))
        look_b = Vector(am_to_blender(c["look"], anchor, yaw_deg))
        direction = look_b - pos_b
        if direction.length < 1e-6:
            direction = Vector((0.0, 1.0, 0.0))
        rot_quat = direction.to_track_quat("-Z", "Y")
        if abs(c["roll"]) > 1e-4:
            rot_quat = rot_quat @ Euler((0.0, 0.0, math.radians(c["roll"])), "XYZ").to_quaternion()

        cam_obj.location = pos_b
        cam_obj.rotation_mode = "QUATERNION"
        cam_obj.rotation_quaternion = rot_quat
        cam_data.lens = 24.0 / (2.0 * math.tan(math.radians(max(5.0, min(160.0, c["fov"])) * 0.5)))
        cam_obj.keyframe_insert(data_path="location", frame=frame)
        cam_obj.keyframe_insert(data_path="rotation_quaternion", frame=frame)
        cam_data.keyframe_insert(data_path="lens", frame=frame)

        target_obj.location = look_b
        target_obj.keyframe_insert(data_path="location", frame=frame)

    # Malha opcional do Orathion (orathion.bin.gz)
    orathion_meshes = None
    mesh_path = Path(args.orathion_bin) if args.orathion_bin else DEFAULT_ORATHION_BIN
    if not args.no_mesh and mesh_path.is_file():
        orathion_meshes = decode_orathion_bin(mesh_path)

    def make_orathion_mesh_object(name: str, data_dict: Dict[str, Any]):
        mesh = bpy.data.meshes.new(name)
        mesh.from_pydata(data_dict["vertices"], [], data_dict["faces"])
        mesh.update()
        mat_slot_by_id: Dict[int, int] = {}
        for mat_id, (mname, rgba, rough, metal, emit) in MATERIAL_NAMES.items():
            mat = bpy.data.materials.get(mname) or bpy.data.materials.new(mname)
            mat.use_nodes = True
            bsdf = mat.node_tree.nodes.get("Principled BSDF")
            if bsdf is not None:
                bsdf.inputs["Base Color"].default_value = rgba
                bsdf.inputs["Roughness"].default_value = rough
                bsdf.inputs["Metallic"].default_value = metal
                if "Emission Color" in bsdf.inputs and emit > 0:
                    bsdf.inputs["Emission Color"].default_value = rgba
                    bsdf.inputs["Emission Strength"].default_value = emit
            mat_slot_by_id[mat_id] = len(mesh.materials)
            mesh.materials.append(mat)
        v_mats = data_dict["vertex_materials"]
        for poly in mesh.polygons:
            mid = v_mats[poly.vertices[0]]
            poly.material_index = mat_slot_by_id.get(mid, 0)
            poly.use_smooth = True
        obj = bpy.data.objects.new(name, mesh)
        coll.objects.link(obj)
        return obj

    # Atores da cena
    step = max(1, int(round(fps / TPS)))
    for idx, actor in enumerate(scene.get("actors", [])):
        atype = str(actor.get("type", "actor")).lower()
        keys = normalize_actor_keys(actor.get("keys", []))
        if not keys:
            continue
        aname = f"{coll_name}_{atype}_{idx}"
        if atype == "colossus" and orathion_meshes:
            obj = make_orathion_mesh_object(aname, orathion_meshes[0])
        else:
            obj = bpy.data.objects.new(aname, None)
            obj.empty_display_type = "SPHERE" if atype in ("planet", "home", "orb", "ward") else "ARROWS"
            coll.objects.link(obj)
        for frame in range(1, total_frames + 1, step):
            tick = (frame - 1) * TPS / float(fps)
            s = sample_actor(keys, tick)
            visible = s is not None and s["alpha"] > 0.004
            obj.hide_viewport = not visible
            obj.hide_render = not visible
            obj.keyframe_insert(data_path="hide_viewport", frame=frame)
            obj.keyframe_insert(data_path="hide_render", frame=frame)
            if s is not None:
                obj.location = Vector(am_to_blender(s["pos"], anchor, yaw_deg))
                sc = max(0.001, s["scale"])
                obj.scale = Vector((sc, sc, sc))
                obj.rotation_euler = Euler((0.0, 0.0, math.radians(-(yaw_deg + s["yaw"]))), "XYZ")
                obj.keyframe_insert(data_path="location", frame=frame)
                obj.keyframe_insert(data_path="scale", frame=frame)
                obj.keyframe_insert(data_path="rotation_euler", frame=frame)

    # Stand do jogador e grupo multiplayer (empties de referência)
    stand = scene.get("stand", [0.0, 0.0, 0.0])
    subject_empty = bpy.data.objects.new(f"{coll_name}_PlayerStand", None)
    subject_empty.empty_display_type = "SINGLE_ARROW"
    subject_empty.location = Vector(am_to_blender(stand, anchor, yaw_deg))
    coll.objects.link(subject_empty)
    for g in range(min(args.group, len(GROUP_LANES))):
        lane = GROUP_LANES[g]
        gobj = bpy.data.objects.new(f"{coll_name}_Guest_{g + 1}", None)
        gobj.empty_display_type = "SINGLE_ARROW"
        gobj.location = Vector(am_to_blender([stand[0] + lane[0], stand[1], stand[2] + lane[1]], anchor, yaw_deg))
        coll.objects.link(gobj)

    # Marcadores na timeline para cortes, títulos, impactos, fades e áudio
    for k in scene.get("camera", []):
        if k.get("cut"):
            f = 1 + int(round(float(k["t"]) * fps / TPS))
            bscene.timeline_markers.new(f"CUT t={k['t']}", frame=f)
    for e in scene.get("events", []):
        et = str(e.get("type", "")).lower()
        if et in ("title", "impact", "shake", "fade", "sound"):
            f = 1 + int(round(float(e.get("t", 0)) * fps / TPS))
            label = et.upper()
            if et == "title":
                label = f"TITLE: {str(e.get('text', ''))[:24]}"
            elif et == "sound":
                label = f"SFX: {str(e.get('name', '')).replace('arsmagica2:', '')}"
            bscene.timeline_markers.new(label, frame=f)
    for cue in scene.get("score", []):
        f = 1 + int(round(float(cue.get("t", 0)) * fps / TPS))
        bscene.timeline_markers.new(f"MUSIC: {cue.get('name', '')}", frame=f)

    if args.save:
        bpy.ops.wm.save_as_mainfile(filepath=str(Path(args.save).resolve()))


def parse_args(argv: List[str]) -> argparse.Namespace:
    if "--" in argv:
        argv = argv[argv.index("--") + 1:]
    parser = argparse.ArgumentParser(description="Importa cena AMCinematics JSON + orathion.bin.gz no Blender")
    parser.add_argument("scene", help="Caminho para o arquivo JSON da cena")
    parser.add_argument("--fps", type=int, default=60, help="FPS da timeline do Blender (padrão: 60)")
    parser.add_argument("--res-x", type=int, default=1920)
    parser.add_argument("--res-y", type=int, default=1080)
    parser.add_argument("--anchor", type=float, nargs=3, default=[0.0, 0.0, 0.0], metavar=("X", "Y", "Z"),
                        help="Âncora da cena no mundo Minecraft 1.7.10 (para alinhar com Mineways/jMc2Obj)")
    parser.add_argument("--yaw", type=float, default=0.0, help="Yaw da âncora da cena em graus")
    parser.add_argument("--group", type=int, default=0, help="Número de aliados groupArrival (0..14)")
    parser.add_argument("--orathion-bin", default="", help="Caminho alternativo para orathion.bin.gz")
    parser.add_argument("--no-mesh", action="store_true", help="Usa empties leves em vez de importar a malha do Orathion")
    parser.add_argument("--keep-default", action="store_true", help="Mantém o cubo padrão do Blender na cena")
    parser.add_argument("--save", default="", help="Salva o projeto .blend ao finalizar")
    parser.add_argument("--dry-run", action="store_true", help="Valida JSON, curvas, coordenadas e malha sem precisar do Blender")
    return parser.parse_args(argv)


def main() -> int:
    args = parse_args(sys.argv[1:])
    scene_path = Path(args.scene)
    scene = json.loads(scene_path.read_text(encoding="utf-8-sig"))
    duration = int(scene["duration"])
    total_frames = max(1, int(round(duration * args.fps / TPS)))

    if args.dry_run:
        aspect = args.res_x / float(max(1, args.res_y))
        c0 = sample_camera(scene, 0.0, args.group, aspect)
        c_mid = sample_camera(scene, duration * 0.5, args.group, aspect)
        c_end = sample_camera(scene, float(duration), args.group, aspect)
        b0 = am_to_blender(c0["pos"], tuple(args.anchor), args.yaw)
        b_end = am_to_blender(c_end["pos"], tuple(args.anchor), args.yaw)
        cuts = sum(1 for k in scene.get("camera", []) if k.get("cut"))
        actors = len(scene.get("actors", []))
        mesh_info = "ignorado (--no-mesh)"
        mesh_path = Path(args.orathion_bin) if args.orathion_bin else DEFAULT_ORATHION_BIN
        if not args.no_mesh and mesh_path.is_file():
            meshes = decode_orathion_bin(mesh_path)
            mesh_info = ", ".join(f"mesh[{i}]: {len(m['vertices'])}v/{len(m['faces'])}f" for i, m in enumerate(meshes))
        print(f"[DRY-RUN OK] {scene_path.name}: {duration} ticks -> {total_frames} frames @ {args.fps} fps | "
              f"cuts={cuts}, actors={actors}, group={args.group}")
        print(f"  cam start Blender={tuple(round(v, 2) for v in b0)} fov={c0['fov']:.1f} | "
              f"mid fov={c_mid['fov']:.1f} | end Blender={tuple(round(v, 2) for v in b_end)} fov={c_end['fov']:.1f}")
        print(f"  orathion.bin.gz: {mesh_info}")
        return 0

    import_into_blender(scene, args)
    print(f"Importação concluída no Blender: {scene_path.name} ({total_frames} frames @ {args.fps} fps)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
