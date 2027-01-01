// AMCinematics pure JS scene engine + Orathion binary mesh decoder.
// Keeps 1:1 parity with Scene.java (11 Ease curves), GroupArrival.java, and OrathionBody.java.

export const TPS = 20;

export const GROUP_LANES = [
  [1.85, -0.45, 0.86], [-1.85, -0.45, -0.39], [3.7, -0.92, -0.58], [-3.7, -0.92, 0.64],
  [0.96, -2.74, 3.05], [-0.96, -2.74, 2.5], [2.86, -2.74, 2.63], [-2.86, -2.74, 3.12],
  [4.76, -2.74, 3.31], [-4.76, -2.74, 2.48],
  [1.9, -4.65, 5.6], [-1.9, -4.65, 5.25], [3.8, -4.65, 5.1], [-3.8, -4.65, 5.65],
];

// Material palette shared with tools/orathion/build_body.py & orathion_body.frag
export const ORATHION_MATERIALS = {
  1: [0.10, 0.08, 0.17], // MANTLE
  2: [0.90, 0.72, 0.30], // GOLD
  3: [0.22, 0.18, 0.30], // SKIN
  4: [0.35, 0.82, 1.00], // EYE
  5: [0.06, 0.04, 0.14], // COSMOS
  6: [0.16, 0.14, 0.24], // FACE
  7: [0.24, 0.16, 0.42], // HAIR
  8: [1.00, 0.62, 0.22], // CORE
  9: [0.68, 0.40, 1.00], // GEM
  10: [0.42, 0.88, 1.00], // TEAR
  11: [0.30, 0.27, 0.40], // PLATE
};

function cubic1D(t, a, b) {
  const v = 1 - t;
  return 3 * v * t * (v * a + t * b) + t * t * t;
}

export function evalEase(name, u, controls) {
  if (u <= 0) return 0;
  if (u >= 1) return 1;
  const v = 1 - u;
  switch (name) {
    case 'linear': return u;
    case 'in': return u * u;
    case 'out': return u * (2 - u);
    case 'inOut': return u * u * (3 - 2 * u);
    case 'easeInExpo': return (Math.pow(2, 10 * u) - 1) / 1023;
    case 'easeOutExpo': return 1 - (Math.pow(2, 10 * v) - 1) / 1023;
    case 'easeOutCubic': return 1 - v * v * v;
    case 'easeInOutQuint': return u < 0.5 ? 16 * Math.pow(u, 5) : 1 - 16 * Math.pow(v, 5);
    case 'easeOutBack': return 1 + v * v * (1.70158 - 2.70158 * v);
    case 'spring': return 1 - v * v * Math.exp(-3 * u) * (Math.cos(12 * u) + (5 / 12) * Math.sin(12 * u));
    case 'bezier': {
      const c = controls && controls.length === 4 ? controls : [0.4, 0, 0.2, 1];
      let lo = 0;
      let hi = 1;
      for (let i = 0; i < 24; i++) {
        const m = (lo + hi) * 0.5;
        if (cubic1D(m, c[0], c[2]) < u) lo = m;
        else hi = m;
      }
      return cubic1D((lo + hi) * 0.5, c[1], c[3]);
    }
    default: return u;
  }
}

export function ramp(t, a, b) {
  const u = Math.max(0, Math.min(1, (t - a) / (b - a)));
  return u * u * (3 - 2 * u);
}

export function mix(a, b, u) {
  return a + (b - a) * u;
}

/** Converts AMCinematics local (right, up, forward) to Three.js right-handed (-right, up, forward). */
export function toThree(p) {
  return [-p[0], p[1], p[2]];
}

export function parseColorInt(val, fallback = 0xffffff) {
  if (typeof val === 'number') return val & 0xffffff;
  if (typeof val === 'string') {
    const clean = val.replace(/^#/, '').trim();
    const parsed = parseInt(clean, 16);
    if (!Number.isNaN(parsed)) return parsed & 0xffffff;
  }
  return fallback;
}

/** Normalizes a raw AMCinematics JSON scene into ready-to-sample tracks. */
export function normalizeScene(raw) {
  const duration = Number(raw.duration || 1);
  const camera = (raw.camera || []).map((k, idx) => ({
    t: Number(k.t),
    pos: (k.pos || [0, 2, -5]).map(Number),
    look: (k.look || [0, 1, 0]).map(Number),
    fov: k.fov !== undefined ? Number(k.fov) : 70,
    roll: k.roll !== undefined ? Number(k.roll) : 0,
    cut: Boolean(k.cut),
    ease: k.ease || (idx === 0 ? 'linear' : 'linear'),
    bezier: Array.isArray(k.bezier) ? k.bezier.map(Number) : null,
  }));

  const normalizePoseTrack = (arr) => {
    const out = [];
    let prev = {
      t: 0, w: 1, move: [0, 0, 0], turn: 0, lean: 0, roll: 0, waist: 0, head: 0, headYaw: 0,
      hipYaw: 0, chestYaw: 0, chestRoll: 0, rootDrop: 0, hidden: false,
      right: [0, 0, 0, 0], left: [0, 0, 0, 0], rightLeg: [0, 0, 0], leftLeg: [0, 0, 0],
    };
    for (const item of arr || []) {
      const k = {
        ...prev,
        ...item,
        t: Number(item.t),
        ease: item.ease || 'inOut',
        bezier: Array.isArray(item.bezier) ? item.bezier.map(Number) : null,
        move: item.move ? item.move.map(Number) : prev.move.slice(),
        right: item.right ? item.right.map(Number) : prev.right.slice(),
        left: item.left ? item.left.map(Number) : prev.left.slice(),
        rightLeg: item.rightLeg ? item.rightLeg.map(Number) : prev.rightLeg.slice(),
        leftLeg: item.leftLeg ? item.leftLeg.map(Number) : prev.leftLeg.slice(),
      };
      out.push(k);
      prev = k;
    }
    return out;
  };

  const normalizeActorKeys = (keys) => {
    const out = [];
    let prev = { t: 0, pos: [0, 0, 0], scale: 1, alpha: 1, open: 1, yaw: 0, tilt: 65, pulse: -1, extra: {} };
    for (const item of keys || []) {
      const extra = { ...prev.extra };
      for (const ch of ['reach', 'pull', 'drain', 'slump', 'death', 'planets', 'gazex', 'gazey', 'aimx', 'aimy',
        'over', 'haul', 'squeeze', 'offer', 'offerback', 'bare', 'heat', 'crack', 'blocks', 'split', 'burst',
        'beam', 'grip', 'roll', 'arm', 'hold', 'glide', 'fold', 'broken', 'mood']) {
        if (item[ch] !== undefined) extra[ch] = Number(item[ch]);
      }
      const k = {
        t: Number(item.t),
        pos: item.pos ? item.pos.map(Number) : prev.pos.slice(),
        scale: item.scale !== undefined ? Number(item.scale) : prev.scale,
        alpha: item.alpha !== undefined ? Number(item.alpha) : prev.alpha,
        open: item.open !== undefined ? Number(item.open) : prev.open,
        yaw: item.yaw !== undefined ? Number(item.yaw) : prev.yaw,
        tilt: item.tilt !== undefined ? Number(item.tilt) : prev.tilt,
        pulse: item.pulse !== undefined ? Number(item.pulse) : prev.pulse,
        ease: item.ease || 'inOut',
        bezier: Array.isArray(item.bezier) ? item.bezier.map(Number) : null,
        extra,
      };
      out.push(k);
      prev = k;
    }
    return out;
  };

  const actors = (raw.actors || []).map((a, idx) => ({
    index: idx,
    type: String(a.type || 'orb').toLowerCase(),
    color: parseColorInt(a.color, 0x80c8ff),
    meta: Number(a.meta || 0),
    keys: normalizeActorKeys(a.keys),
  }));

  const events = (raw.events || []).map((e) => ({
    ...e,
    t: Number(e.t || 0),
    duration: Number(e.duration || 0),
    type: String(e.type || '').toLowerCase(),
  }));

  const look = [];
  let prevLook = { bloom: 0, shafts: 0, vignette: 0, air: 0, ember: 0, key: 0xffffff, rim: 0x9a6cff };
  for (const item of raw.look || []) {
    const k = {
      ...prevLook,
      ...item,
      t: Number(item.t),
      cut: Boolean(item.cut),
      key: item.key !== undefined ? parseColorInt(item.key, prevLook.key) : prevLook.key,
      rim: item.rim !== undefined ? parseColorInt(item.rim, prevLook.rim) : prevLook.rim,
    };
    look.push(k);
    prevLook = k;
  }

  return {
    duration,
    letterbox: raw.letterbox !== undefined ? Number(raw.letterbox) : 0.12,
    groupArrival: Boolean(raw.groupArrival && raw.stand && (raw.pose || []).length > 0),
    stand: raw.stand ? raw.stand.map(Number) : [0, 0, 0],
    sustain: raw.sustain !== undefined ? Number(raw.sustain) : -1,
    camera,
    pose: normalizePoseTrack(raw.pose),
    second: normalizePoseTrack(raw.second),
    actors,
    events,
    look,
    score: raw.score || [],
  };
}

function sameVec(a, b) {
  return a[0] === b[0] && a[1] === b[1] && a[2] === b[2];
}

function cameraTangent(keys, i, axis, isLook, segmentSlope) {
  const k = keys[i];
  const before = i > 0 && !k.cut ? keys[i - 1] : null;
  const after = i + 1 < keys.length && !keys[i + 1].cut ? keys[i + 1] : null;
  const field = isLook ? 'look' : 'pos';
  if (before && sameVec(before[field], k[field])) return 0;
  if (after && sameVec(k[field], after[field])) return 0;
  if (!before || !after) return segmentSlope;
  return (after[field][axis] - before[field][axis]) / (after.t - before.t);
}

function cameraHermite(keys, i, axis, isLook, u, h) {
  const field = isLook ? 'look' : 'pos';
  const p0 = keys[i][field][axis];
  const p1 = keys[i + 1][field][axis];
  const slope = (p1 - p0) / h;
  const m0 = cameraTangent(keys, i, axis, isLook, slope);
  const m1 = cameraTangent(keys, i + 1, axis, isLook, slope);
  const u2 = u * u;
  const u3 = u2 * u;
  return (2 * u3 - 3 * u2 + 1) * p0 + (u3 - 2 * u2 + u) * h * m0
    + (-2 * u3 + 3 * u2) * p1 + (u3 - u2) * h * m1;
}

export function sampleCamera(scene, time) {
  const keys = scene.camera;
  if (!keys.length) return { pos: [0, 2, -5], look: [0, 1, 0], fov: 70, roll: 0, ease: 'linear', shotIndex: 0 };
  let i = 0;
  let shotIndex = 0;
  while (i + 1 < keys.length && keys[i + 1].t <= time) {
    i++;
    if (keys[i].cut) shotIndex++;
  }
  const a = keys[i];
  const b = i + 1 < keys.length ? keys[i + 1] : null;
  if (!b || b.cut || time <= a.t) {
    return { pos: a.pos.slice(), look: a.look.slice(), fov: a.fov, roll: a.roll, ease: a.ease, shotIndex };
  }
  const h = b.t - a.t;
  const u = evalEase(b.ease, (time - a.t) / h, b.bezier);
  const pos = [0, 1, 2].map((axis) => cameraHermite(keys, i, axis, false, u, h));
  const look = [0, 1, 2].map((axis) => cameraHermite(keys, i, axis, true, u, h));
  const fov = Math.max(10, Math.min(150, mix(a.fov, b.fov, u)));
  return { pos, look, fov, roll: mix(a.roll, b.roll, u), ease: b.ease, shotIndex };
}

/** Applies GroupArrival.frame parity for solo/party preview (0..14 guests). */
export function applyGroupArrivalFrame(cam, time, count, aspect) {
  if (count <= 0) return cam;
  const out = { ...cam, pos: cam.pos.slice(), look: cam.look.slice() };
  if (time >= 123) {
    const spread = Math.min(count, 8) / 8.0;
    const narrowBoost = aspect < 1.5 ? 1.2 : 1.0;
    if (time >= 216 && time <= 252) {
      out.pos[2] -= (1.4 + 2.2 * spread) * narrowBoost;
      out.pos[1] += 0.25 * spread;
      out.fov = Math.min(88, out.fov + 3.0 * spread);
    } else if (time >= 424 && time <= 469) {
      out.pos[2] -= (1.6 + 2.8 * spread) * narrowBoost;
      out.pos[1] += 0.35 * spread;
      out.fov = Math.min(84, out.fov + 2.5 * spread);
    } else if (time >= 546) {
      out.pos[2] -= (1.3 + 2.4 * spread) * narrowBoost;
      out.pos[1] += 0.30 * spread;
      out.fov = Math.min(82, out.fov + 2.0 * spread);
    }
    return out;
  }
  if (count > 4) {
    const high = count > 10 ? 5.6 : 3.1;
    const flight = 1 - ramp(time, 74, 102);
    const tan = Math.tan((out.fov * 0.5 * Math.PI) / 180);
    const distance = Math.max((4.5 + high * 0.54) / tan, 7.2 / (Math.max(0.45, aspect) * tan));
    const arc = time < 39 ? 0.09 : time < 77 ? -0.1 + 0.114 * ramp(time, 39, 77) : 0.055;
    out.look[1] += high * 0.41 * flight;
    out.look[2] -= count > 10 ? 2.17 : 1.47;
    out.pos[0] = arc * distance;
    out.pos[1] = out.look[1] + distance * (0.09 + 0.58 * ramp(time, 69, 103));
    out.pos[2] = out.look[2] + distance;
    return out;
  }
  const center = count === 1 ? 0.9 : count === 3 ? 0.92 : 0;
  const width = count < 2 ? 2.4 : count < 3 ? 3.3 : count < 4 ? 4.55 : 5.6;
  const distance = Math.max(5.05, width / (Math.max(0.45, aspect) * Math.tan((out.fov * 0.5 * Math.PI) / 180)));
  out.look[0] = center;
  out.look[1] += 0.24 * (1 - ramp(time, 74, 100));
  out.look[2] -= 0.26;
  const arc = time < 39 ? 0.19 : time < 77 ? -0.16 + 0.19 * ramp(time, 39, 77) : 0.12;
  out.pos[0] = center + arc * distance;
  out.pos[2] = out.look[2] + distance + (time < 39 ? 1.05 : 0);
  out.pos[1] = Math.max(0.6, out.look[1] + (time < 39 ? -1.3 : time < 77 ? 1 : -0.62));
  return out;
}

export function samplePose(track, time) {
  if (!track || !track.length) return null;
  if (time <= track[0].t) return track[0];
  let i = 0;
  while (i + 2 < track.length && track[i + 1].t <= time) i++;
  const a = track[i];
  const b = track[Math.min(i + 1, track.length - 1)];
  if (b.t === a.t || time >= b.t) return b;
  const u = evalEase(b.ease, (time - a.t) / (b.t - a.t), b.bezier);
  const lerpArr = (x, y) => x.map((v, idx) => mix(v, y[idx], u));
  return {
    t: time,
    w: mix(a.w, b.w, Math.max(0, Math.min(1, u))),
    move: lerpArr(a.move, b.move),
    turn: mix(a.turn, b.turn, u),
    lean: mix(a.lean, b.lean, u),
    roll: mix(a.roll, b.roll, u),
    waist: mix(a.waist, b.waist, u),
    head: mix(a.head, b.head, u),
    headYaw: mix(a.headYaw, b.headYaw, u),
    hidden: u < 0.5 ? a.hidden : b.hidden,
    right: lerpArr(a.right, b.right),
    left: lerpArr(a.left, b.left),
  };
}

export function sampleActor(actor, time) {
  const keys = actor.keys;
  if (!keys.length || time < keys[0].t || time > keys[keys.length - 1].t) return null;
  let i = 0;
  while (i + 2 < keys.length && keys[i + 1].t <= time) i++;
  const a = keys[i];
  const b = keys[Math.min(i + 1, keys.length - 1)];
  const u = b.t === a.t ? 0 : evalEase(b.ease, (time - a.t) / (b.t - a.t), b.bezier);
  const bounded = Math.max(0, Math.min(1, u));
  const extra = {};
  for (const k of Object.keys({ ...a.extra, ...b.extra })) {
    extra[k] = mix(a.extra[k] || 0, b.extra[k] || 0, bounded);
  }
  return {
    pos: [mix(a.pos[0], b.pos[0], u), mix(a.pos[1], b.pos[1], u), mix(a.pos[2], b.pos[2], u)],
    scale: mix(a.scale, b.scale, bounded),
    alpha: mix(a.alpha, b.alpha, bounded),
    open: mix(a.open, b.open, bounded),
    yaw: mix(a.yaw, b.yaw, u),
    tilt: mix(a.tilt, b.tilt, u),
    extra,
  };
}

export function sampleLook(scene, time) {
  const keys = scene.look;
  if (!keys.length) return null;
  let i = 0;
  while (i + 2 < keys.length && keys[i + 1].t <= time) i++;
  const a = keys[i];
  const b = keys[Math.min(i + 1, keys.length - 1)];
  if (b.cut || b.t === a.t || time >= b.t) return time >= b.t ? b : a;
  const u = Math.max(0, Math.min(1, (time - a.t) / (b.t - a.t)));
  return {
    bloom: mix(a.bloom, b.bloom, u),
    shafts: mix(a.shafts, b.shafts, u),
    vignette: mix(a.vignette, b.vignette, u),
    air: mix(a.air, b.air, u),
    ember: mix(a.ember, b.ember, u),
    key: a.key,
    rim: a.rim,
  };
}

export function sampleOverlays(scene, time) {
  let fadeAlpha = 0;
  let fadeColor = 0x000000;
  const titles = [];
  const activeSounds = [];
  let shakeStrength = 0;
  for (const e of scene.events) {
    if (e.type === 'fade' && time >= e.t && time <= e.t + e.duration) {
      const u = e.duration <= 0 ? 1 : Math.max(0, Math.min(1, (time - e.t) / e.duration));
      const a = mix(Number(e.from || 0), Number(e.to || 0), u);
      if (a >= fadeAlpha) {
        fadeAlpha = a;
        fadeColor = parseColorInt(e.color, 0x000000);
      }
    } else if (e.type === 'title' && time >= e.t && time <= e.t + e.duration) {
      titles.push(e);
    } else if (e.type === 'shake' && time >= e.t && time <= e.t + e.duration) {
      const left = 1 - (time - e.t) / Math.max(1, e.duration);
      shakeStrength += Number(e.strength || 1) * left * Math.sqrt(Math.max(0, left));
    } else if (e.type === 'sound' && Math.abs(time - e.t) < 2) {
      activeSounds.push(e);
    }
  }
  return { fadeAlpha, fadeColor, titles, activeSounds, shakeStrength };
}

/**
 * Decodes uncompressed `orathion.bin` bytes (after gzip decompression).
 * Format: int32 'ORAT' (0x4F524154), int32 count (2), then body & arm meshes.
 */
export function decodeOrathionBinary(buffer) {
  const view = new DataView(buffer);
  const bytes = new Uint8Array(buffer);
  let off = 0;
  const magic = view.getInt32(off, false); off += 4;
  if (magic !== 0x4f524154) throw new Error('Magic inválido em orathion.bin.gz');
  const meshCount = view.getInt32(off, false); off += 4;
  const MESH_SCALE = 1500.0;
  const meshes = [];
  for (let m = 0; m < meshCount; m++) {
    const vCount = view.getInt32(off, false); off += 4;
    const tCount = view.getInt32(off, false); off += 4;
    const idxCount = tCount * 3;
    const posCols = [new Int16Array(vCount), new Int16Array(vCount), new Int16Array(vCount)];
    for (let k = 0; k < 3; k++) {
      let acc = 0;
      for (let i = 0; i < vCount; i++) {
        acc = (acc + view.getInt16(off, false)) << 16 >> 16;
        off += 2;
        posCols[k][i] = acc;
      }
    }
    const byteCols = [];
    for (let k = 0; k < 10; k++) {
      const col = new Uint8Array(vCount);
      let acc = 0;
      for (let i = 0; i < vCount; i++) {
        acc = (acc + bytes[off++]) & 0xff;
        col[i] = acc;
      }
      byteCols.push(col);
    }
    const indices = new Uint32Array(idxCount);
    for (let shift = 24; shift >= 0; shift -= 8) {
      for (let i = 0; i < idxCount; i++) {
        indices[i] |= (bytes[off++] & 0xff) << shift;
      }
    }
    let next = 0;
    for (let i = 0; i < idxCount; i++) {
      indices[i] = (next - indices[i]) >>> 0;
      if (indices[i] + 1 > next) next = indices[i] + 1;
    }

    const positions = new Float32Array(vCount * 3);
    const normals = new Float32Array(vCount * 3);
    const colors = new Float32Array(vCount * 3);
    const materials = byteCols[4]; // look[1] = material id
    for (let i = 0; i < vCount; i++) {
      // Scale to blocks (10 blocks per Orathion unit) and map x -> -x for Three.js right-handed space
      positions[i * 3] = -(posCols[0][i] / MESH_SCALE) * 10.0;
      positions[i * 3 + 1] = (posCols[1][i] / MESH_SCALE) * 10.0;
      positions[i * 3 + 2] = (posCols[2][i] / MESH_SCALE) * 10.0;
      const nx = (byteCols[0][i] << 24 >> 24) / 127.0;
      const ny = (byteCols[1][i] << 24 >> 24) / 127.0;
      const nz = (byteCols[2][i] << 24 >> 24) / 127.0;
      normals[i * 3] = -nx;
      normals[i * 3 + 1] = ny;
      normals[i * 3 + 2] = nz;
      const pal = ORATHION_MATERIALS[materials[i]] || [0.45, 0.38, 0.62];
      colors[i * 3] = pal[0];
      colors[i * 3 + 1] = pal[1];
      colors[i * 3 + 2] = pal[2];
    }
    // Flip winding because x was mirrored
    for (let i = 0; i < idxCount; i += 3) {
      const tmp = indices[i + 1];
      indices[i + 1] = indices[i + 2];
      indices[i + 2] = tmp;
    }
    meshes.push({ vertexCount: vCount, triangleCount: tCount, positions, normals, colors, indices });
  }
  return meshes;
}
