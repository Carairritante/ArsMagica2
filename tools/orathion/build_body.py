#!/usr/bin/env python3
"""Builds the smooth body of Orathion (assets/arsmagica2/models/orathion.bin.gz).

One unit is ten blocks, feet at y 0, facing +z. The head follows the drawings Nicolas approved
(version 6); hands, helmet, face and chest are distance fields turned into meshes, and cloth, gold
filigree, horns, hair and the ring are swept surfaces.

    pip install numpy scikit-image fast-simplification trimesh embreex
    python3 tools/orathion/build_body.py src/main/resources/assets/arsmagica2/models/orathion.bin.gz

File (big endian, gzip): int magic 'ORAT', int meshes, then for each mesh int vertices, int
triangles and one column after another, each value as the difference from the one before: position
x, y, z (short, / SCALE), normal x, y, z (byte), then bytes occlusion, material, bone0, bone1,
weight of bone1, cloth, part. Triangles are ints, stored as (highest index so far + 1) - index, and
split in four planes of bytes.
"""
import gzip, struct, sys
import numpy as np
import fast_simplification, trimesh
from skimage.measure import marching_cubes

SCALE = 1500.0
# materials, shared with orathion_body.frag
MANTLE, GOLD, SKIN, EYE, COSMOS, FACE, HAIR, CORE, GEM, TEAR, PLATE = 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11
# bones of the body mesh, shared with OrathionRig
ROOT, CHEST, HEAD, HELM, HALO, RUNES = 0, 1, 2, 3, 4, 5
# parts: 1 rune that glows, 2 gold of the ring
rnd = np.random.RandomState(7)


# ---------------------------------------------------------------- small vector helpers
def V(*a): return np.array(a, float)
def norm(v): return v / np.maximum(np.linalg.norm(v, axis=-1, keepdims=True), 1e-9)
def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)
def bez(p, n):
    t = np.linspace(0, 1, n)[:, None]; m = 1 - t; p = [np.array(q, float) for q in p]
    if len(p) == 3: return m * m * p[0] + 2 * m * t * p[1] + t * t * p[2]
    return m ** 3 * p[0] + 3 * m * m * t * p[1] + 3 * m * t * t * p[2] + t ** 3 * p[3]
def spline(p, n):
    """Catmull-Rom through the points."""
    p = np.array(p, float); q = np.vstack([2 * p[0] - p[1], p, 2 * p[-1] - p[-2]]); k = len(p) - 1
    s = np.linspace(0, k, n); i = np.minimum(s.astype(int), k - 1); t = (s - i)[:, None]
    a, b, c, d = q[i], q[i + 1], q[i + 2], q[i + 3]
    return .5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t ** 2 + (3 * b - a - 3 * c + d) * t ** 3)
mirror = lambda p: np.array(p, float) * V(-1, 1, 1)


# ---------------------------------------------------------------- distance fields
def smin(a, b, k):
    h = np.maximum(k - abs(a - b), 0) / k
    return np.minimum(a, b) - h * h * k * .25
def cap(p, a, b, r1, r2):
    a = np.array(a, float); u = np.array(b, float) - a
    t = np.clip(((p - a) @ u) / (u @ u), 0, 1)
    return np.linalg.norm(p - a - t[..., None] * u, axis=-1) - (r1 + (r2 - r1) * t)
def ell(p, r):
    r = np.array(r, float); k0 = np.linalg.norm(p / r, axis=-1); k1 = np.linalg.norm(p / (r * r), axis=-1)
    return k0 * (k0 - 1) / np.maximum(k1, 1e-6)
def box(p, b, r):
    q = abs(p) - np.array(b, float) + r
    return np.linalg.norm(np.maximum(q, 0), axis=-1) + np.minimum(q.max(-1), 0) - r


class Mesh:
    def __init__(self):
        self.p, self.n, self.t, self.a, self.count = [], [], [], [], 0

    def add(self, p, t, mat, bone=0, bone1=None, w=None, cloth=0., n=None, part=0):
        """bone, bone1, w, cloth, part: a value or one for each vertex."""
        p = np.asarray(p, float); t = np.asarray(t, int); k = len(p); f = lambda v: np.broadcast_to(np.asarray(v, float), (k,))
        if n is None:
            n = np.zeros((k, 3)); c = np.cross(p[t[:, 1]] - p[t[:, 0]], p[t[:, 2]] - p[t[:, 0]])
            for i in range(3): np.add.at(n, t[:, i], c)
        bone1 = bone if bone1 is None else bone1; w = 0 if w is None else w
        self.p.append(p); self.n.append(norm(n)); self.t.append(t + self.count); self.count += k
        self.a.append(np.stack([f(mat), f(bone), f(bone1), f(w), f(cloth), f(part)], 1))

    def grid(self, P, mat, closed=False, flip=False, **k):
        """P[i, j, 3]: rows i, columns j (closed: the last column joins the first)."""
        r, c = P.shape[:2]; i, j = np.meshgrid(np.arange(r - 1), np.arange(c if closed else c - 1), indexing='ij'); i, j = i.ravel(), j.ravel()
        a, b, d, e = i * c + j, i * c + (j + 1) % c, (i + 1) * c + j, (i + 1) * c + (j + 1) % c
        t = np.concatenate([np.stack([a, b, e], 1), np.stack([a, e, d], 1)]); t = t[:, ::-1] if flip else t
        self.add(P.reshape(-1, 3), t, mat, **{q: (v.reshape(r * c, -1).squeeze() if isinstance(v, np.ndarray) and v.ndim > 1 else v) for q, v in k.items()})

    def sweep(self, path, ra, rb=None, mat=GOLD, up=(0, 0, 1), sides=8, power=1., **k):
        """An elliptic tube along the path: ra across, rb along 'up'; 'up' may vary by point. Open ends are rounded."""
        path = np.asarray(path, float); m = len(path); f = lambda v: np.broadcast_to(np.asarray(v, float), (m,))
        ra = f(ra); rb = ra if rb is None else f(rb); d = np.gradient(path, axis=0); up = np.broadcast_to(np.asarray(up, float), (m, 3))
        if np.linalg.norm(path[0] - path[-1]) < 1e-6: d[0] = d[-1] = path[1] - path[-2]
        d = norm(d)
        for end, side in ((0, -1), (-1, 1)):
            r = min(ra[end], rb[end])
            if r < .02 or np.linalg.norm(path[0] - path[-1]) < 1e-6: continue
            q = np.array([.35, .7, .92, 1.]) if end else np.array([1., .92, .7, .35]); z = np.sqrt(1 - q * q) + .02
            put = (lambda v, x: np.concatenate([v, x])) if end else (lambda v, x: np.concatenate([x, v]))
            path = put(path, path[end] + side * d[end] * (q * r)[:, None]); d = put(d, np.repeat(d[[end]], 4, 0)); up = put(up, np.repeat(up[[end]], 4, 0)); ra = put(ra, ra[end] * z); rb = put(rb, rb[end] * z)
            for j in list(k):
                if isinstance(k[j], np.ndarray) and k[j].ndim == 1: k[j] = put(k[j], np.repeat(k[j][end], 4))
        m = len(path); u = up; u = norm(u - (u * d).sum(1, keepdims=True) * d); s = np.cross(d, u)
        a = np.arange(sides) * 2 * np.pi / sides; pw = lambda x: np.sign(x) * abs(x) ** power
        P = path[:, None] + s[:, None] * (pw(np.cos(a))[None, :, None] * ra[:, None, None]) + u[:, None] * (pw(np.sin(a))[None, :, None] * rb[:, None, None])
        for q in list(k):
            if isinstance(k[q], np.ndarray) and k[q].ndim == 1: k[q] = np.repeat(k[q][:, None], sides, 1)
        self.grid(P, mat, closed=True, flip=True, **k)

    def field(self, f, lo, hi, step, mat, keep=.12, target=None, bones=None, bone=0, part=0, near=.15):
        """The zero surface of f(points) in a box, thinned to 'keep' of its triangles."""
        lo, hi = V(*lo), V(*hi); ax = [np.arange(l, h + step, step) for l, h in zip(lo, hi)]
        g = np.stack(np.meshgrid(*ax, indexing='ij'), -1)
        d = np.concatenate([f(s.reshape(-1, 3)).reshape(s.shape[:-1]) for s in np.array_split(g, max(1, g.shape[0] // 24))])
        v, t, _, _ = marching_cubes(d.astype(np.float32), 0.); v = v * step + lo
        keepn = target or int(len(t) * keep)
        if keepn < len(t): v, t = fast_simplification.simplify(v.astype(np.float32), t.astype(np.int32), target_count=keepn, agg=4)
        v = v.astype(float); e = step * .5
        for _ in range(3):   # back onto the surface, which thinning leaves
            n = self.grad(f, v, e); v = v - np.clip(f(v), -near, near)[:, None] * n
        n = self.grad(f, v, e); t = t.astype(int); c = np.cross(v[t[:, 1]] - v[t[:, 0]], v[t[:, 2]] - v[t[:, 0]])
        if ((c * n[t[:, 0]]).sum(1) > 0).mean() < .5: t = t[:, ::-1]
        k = bones(v) if bones else dict(bone=bone)
        self.add(v, t, mat, n=n, part=part, **k)

    @staticmethod
    def grad(f, v, e):
        return norm(np.stack([f(v + V(e, 0, 0)) - f(v - V(e, 0, 0)), f(v + V(0, e, 0)) - f(v - V(0, e, 0)), f(v + V(0, 0, e)) - f(v - V(0, 0, e))], 1))

    def finish(self, under=()):
        self.p, self.n, self.t, self.a = map(np.concatenate, (self.p, self.n, self.t, self.a))
        # occlusion: how much of the open sky each point sees, against the whole mesh at rest
        m = 48; far = 2.2
        i = np.arange(m) + .5; ph = np.arccos(1 - i / m); th = np.pi * (1 + 5 ** .5) * i; h = np.stack([np.cos(th) * np.sin(ph), np.sin(th) * np.sin(ph), np.cos(ph)], 1)
        n = self.n; s = norm(np.cross(n, np.where(abs(n[:, 1:2]) < .9, V(0, 1, 0), V(1, 0, 0)))); b = np.cross(n, s)
        D = (h[None, :, 0:1] * s[:, None] + h[None, :, 1:2] * b[:, None] + h[None, :, 2:3] * n[:, None]).reshape(-1, 3); O = np.repeat(self.p + n * .03, m, 0)
        hit = np.zeros(len(O)); under = np.repeat(np.isin(self.a[:, 0], under) if under else np.zeros(len(self.p), bool), m)
        for rays, t in ((~under, self.t), (under, self.t[self.a[self.t[:, 0], 1] != HELM])):   # the helmet falls: it leaves no shadow on the head
            if not rays.any(): continue
            which = np.flatnonzero(rays); ray = trimesh.ray.ray_pyembree.RayMeshIntersector(trimesh.Trimesh(self.p, t, process=False))
            loc, idx, _ = ray.intersects_location(O[which], D[which], multiple_hits=False); idx = which[idx]; hit[idx] = np.clip(1 - np.linalg.norm(loc - O[idx], axis=1) / far, 0, 1)
        self.ao = 1 - (hit.reshape(-1, m) * h[None, :, 2]).sum(1) / h[:, 2].sum()
        return self

    def write(self, out):
        k = len(self.p); assert abs(self.p).max() * SCALE < 32767, abs(self.p).max()
        order = np.unique(self.t.ravel(), return_index=True)[1]; order = self.t.ravel()[np.sort(order)]; new = np.zeros(k, int); new[order] = np.arange(len(order))
        a = self.a[order]; t = new[self.t]; k = len(order)   # vertices in the order the triangles use them: better for the card and for the file
        delta = lambda v, kind: np.diff(v.astype(np.int64), prepend=0).astype(kind).tobytes()
        p = np.round(self.p[order] * SCALE); n = np.round(self.n[order] * 127)
        b = np.stack([self.ao[order] * 255, a[:, 0], a[:, 1], a[:, 2], a[:, 3] * 255, a[:, 4] * 255, a[:, 5]], 1).clip(0, 255).round()
        data = [delta(p[:, i], '>i2') for i in range(3)] + [delta(n[:, i], 'i1') for i in range(3)] + [delta(b[:, i], 'u1') for i in range(7)]
        f = t.ravel(); high = np.maximum.accumulate(np.concatenate([[-1], f[:-1]])) + 1   # from the first unused vertex: mostly small
        data.append((high - f).astype('>i4').view('u1').reshape(-1, 4).T.tobytes()); out.append(struct.pack('>ii', k, len(t)) + b''.join(data))


# ================================================================ the body
def robe_profile(y):
    r = 5.6 + (1.75 - 5.6) * smooth(0, 1, np.clip((y + 1.5) / 12.1, 0, 1) ** .62) + 1.3 * smooth(2.6, -1.5, y)
    return r
def folds(ang, y):
    return ((np.sin(ang * 13 + np.sin(y * .55) * .9) * .5 + .32 * np.sin(ang * 29 + y * .4)) * (.34 * smooth(10.6, 1., y) + .025))
def chest_field(p):
    c = ell(p - V(0, 10.75, .02), (2.2, 1.62, 1.28)); w = ell(p - V(0, 9.0, 0), (1.72, 1.9, 1.28))
    pec = ell(np.stack([abs(p[:, 0]) - .82, p[:, 1] - 10.95, p[:, 2] - .72], 1), (.92, .72, .62))
    nk = cap(p, (0, 11.6, -.2), (0, 13.1, -.02), .74, .56)
    return smin(smin(smin(c, w, .8), pec, .35), nk, .55)
def onto(f, x, y, z0=4.5, back=False):
    """z where a ray along z meets the field."""
    x, y = np.broadcast_arrays(np.asarray(x, float), np.asarray(y, float)); z = np.full(x.shape, -z0 if back else z0)
    for _ in range(80):
        z = z + (1 if back else -1) * np.clip(f(np.stack([x, y, z], 1)), -.5, .5) * .8
    return z

def build_body():
    M = Mesh()
    # ---- mantle: open at the front, folds, wide hem
    Y = np.concatenate([np.linspace(-2.4, 3, 26), np.linspace(3.2, 10.9, 26)]); rows = len(Y)
    open_x = lambda y: .62 + .19 * np.maximum(0, 9.6 - y) + .05 * np.sin(y * 2.)
    cols = 200; P = np.zeros((rows, cols, 3)); edge = []
    for i, y in enumerate(Y):
        r = robe_profile(y); a0 = np.arcsin(min(.95, open_x(y) / r)); a = np.linspace(a0, 2 * np.pi - a0, cols)
        d = np.minimum(a - a0, 2 * np.pi - a0 - a); f = folds(np.where(a > np.pi, a - 2 * np.pi, a), y) * smooth(0, .3, d); rr = r + f + .12 * smooth(.35, 0, d)
        P[i] = np.stack([rr * np.sin(a), np.full(cols, y), rr * np.cos(a) / 1.25], 1)
    w = smooth(6.5, 10, P[..., 1]); cl = .95 * smooth(9., -1., P[..., 1])
    M.grid(P, MANTLE, bone=ROOT, bone1=CHEST, w=w, cloth=cl)
    for c in (0, -1):   # gold along both edges
        q = P[:, c]; e = norm(P[:, c] - P[:, 6 if c == 0 else -7]); M.sweep(q, .15, .055, up=norm(np.cross(np.gradient(q, axis=0), e)), sides=8, bone=ROOT, bone1=CHEST, w=w[:, c], cloth=cl[:, c])
    # gold bands near the hem, and curls between the folds
    def on_robe(a, y, off=.05):
        r = robe_profile(y); a0 = np.arcsin(np.minimum(.95, open_x(y) / r)); d = np.minimum(a - a0, 2 * np.pi - a0 - a)
        rr = r + folds(np.where(a > np.pi, a - 2 * np.pi, a), y) * smooth(0, .3, d) + .12 * smooth(.35, 0, d) + off
        return np.stack([rr * np.sin(a), y, rr * np.cos(a) / 1.25], 1)
    for y0, r in ((2.55, .05), (2.05, .085)):
        a0 = np.arcsin(min(.95, open_x(y0) / robe_profile(y0))) + .02; a = np.linspace(a0, 2 * np.pi - a0, 260); q = on_robe(a, np.full(260, y0))
        M.sweep(q, r, .045, up=norm(q * V(1, 0, 1.5)), sides=5, bone=ROOT, cloth=.95 * smooth(9., -1., q[:, 1]))
    for s in (1, -1):   # two long curves on each front panel, as in the reference
        for j, (a1, y1, a2, y2) in enumerate([(.62, 8.2, 1.5, 2.55), (.50, 6.4, 1.12, 2.55), (.95, 8.4, 2.1, 3.1)]):
            t = np.linspace(0, 1, 60); a = a1 + (a2 - a1) * t ** 1.7; y = y1 + (y2 - y1) * t ** .8; q = on_robe(a, y); q[:, 0] *= s
            M.sweep(q, .05 * (1 - t * .6), .04, up=norm(q * V(1, 0, 1.5)), sides=5, bone=ROOT, bone1=CHEST, w=smooth(6.5, 10, q[:, 1]), cloth=.95 * smooth(9., -1., q[:, 1]))
    # ---- the universe inside
    Y2 = np.linspace(-2.4, 10.4, 44); a = np.linspace(0, 2 * np.pi, 120, endpoint=False); P2 = np.zeros((44, 120, 3))
    for i, y in enumerate(Y2):
        r = robe_profile(y) - .42 - .34 * smooth(9., 0., y) + .10 * np.sin(a * 21 + y * .7); P2[i] = np.stack([r * np.sin(a), np.full(120, y), r * np.cos(a) / 1.25], 1)
    M.grid(P2, COSMOS, closed=True, bone=ROOT, bone1=CHEST, w=smooth(6.5, 10, P2[..., 1]), cloth=.8 * smooth(9., -1., P2[..., 1]))
    # ---- the pointed banner in front, with a gold border and a diamond
    n = 40; t = np.linspace(0, 1, n); y = 8.7 - t * 7.4; half = .42 + .52 * t ** 1.1; half = np.where(t > .84, half * (1 - (t - .84) / .16) + 1e-3, half); zc = robe_profile(y) / 1.25 + .12 + .06 * np.sin(t * 9)
    s = np.linspace(-1, 1, 9); B = np.stack([half[:, None] * s, np.broadcast_to(y[:, None], (n, 9)), zc[:, None] - .10 * s ** 2], -1); cb = np.broadcast_to((.9 * t)[:, None], (n, 9)); wb = smooth(6.5, 10, B[..., 1])
    M.grid(B, PLATE, flip=True, bone=ROOT, bone1=CHEST, w=wb, cloth=cb)
    for e in (0, 8): M.sweep(B[:, e], .07, .05, sides=6, bone=ROOT, bone1=CHEST, w=wb[:, e], cloth=cb[:, e])
    d0 = B[31, 4] + V(0, 0, .04); dia = lambda k: d0 + V(0, 1, 0) * k[1] + V(1, 0, 0) * k[0]
    for r in (1., .62): M.sweep(spline([dia((x * r, z * r)) for x, z in ((0, .7), (.12, .22), (.42, 0), (.12, -.22), (0, -.7), (-.12, -.22), (-.42, 0), (-.12, .22), (0, .7))], 40), .035, sides=5, bone=ROOT, cloth=.9 * t[31])
    for sg in (1, -1): M.sweep(spline([(sg * .34, 7.9, 0), (sg * .1, 6.9, 0), (sg * .36, 5.9, 0), (sg * .16, 5.0, 0), (sg * .5, 4.3, 0)], 40) + np.stack([np.zeros(40), np.zeros(40), np.interp(np.linspace(7.9, 4.3, 40), y[::-1], zc[::-1]) + .03], 1), .035, sides=5, bone=ROOT, bone1=CHEST, w=smooth(6.5, 10, np.linspace(7.9, 4.3, 40)), cloth=np.linspace(.09, .5, 40))
    # ---- chest and neck
    M.field(chest_field, (-2.6, 7.2, -1.7), (2.6, 13.3, 1.9), .07, PLATE, target=9000, bone=CHEST)
    def line(pts, r=.05, rb=.05, both=True, k=40, lift=.02, sides=6):
        q = spline([(x, y, 0) for x, y in pts], k); q[:, 2] = onto(chest_field, q[:, 0], q[:, 1]) + lift; u = Mesh.grad(chest_field, q, .05)
        for o in ((q, u), (mirror(q), mirror(u))) if both else ((q, u),): M.sweep(o[0], r, rb, up=o[1], sides=sides, bone=CHEST)
    line([(0, 11.72), (.75, 12.02), (1.35, 12.0)], .06); line([(.62, 11.15), (.95, 11.6), (.80, 12.15)], .055); line([(.68, 10.9), (1.35, 11.05), (1.72, 10.6), (1.45, 9.8), (.75, 9.3)], .06)
    line([(.45, 10.0), (.62, 9.6), (.25, 9.0), (0, 8.55)], .05); line([(.62, 10.35), (1.1, 10.1), (.95, 9.5), (.4, 8.75), (0, 8.2)], .045); line([(0, 9.95), (.10, 9.7), (0, 9.05)], .05)
    ch = lambda x, y: float(onto(chest_field, [x], [y])[0])
    z0 = ch(0, 10.75); a = np.linspace(0, 2 * np.pi, 49)
    for r, w0 in ((.62, .085), (.86, .045)): M.sweep(np.stack([np.cos(a) * r, 10.75 + np.sin(a) * r, np.full(49, z0 + .06)], 1), w0, sides=8, bone=CHEST)
    for i in range(8):
        b = i * np.pi / 4 + np.pi / 2; d = V(np.cos(b), np.sin(b), 0); L = .55 if i % 2 == 0 else .3; L = 1.0 if i == 4 else L
        t = np.linspace(0, 1, 8); q = V(0, 10.75, z0 + .06) + d * (.84 + t[:, None] * L); q[:, 2] = np.maximum(q[:, 2] - .25 * t ** 2, onto(chest_field, q[:, 0], q[:, 1]) + .03); M.sweep(q, .13 * (1 - t) + .004, .06 * (1 - t) + .004, up=(0, 0, 1), sides=4, bone=CHEST)
    th = np.linspace(0, np.pi / 2, 8); ph = np.linspace(0, 2 * np.pi, 33)[:-1]
    M.grid(np.stack([np.sin(th)[:, None] * np.cos(ph) * .50, 10.75 + np.sin(th)[:, None] * np.sin(ph) * .50, z0 - .05 + np.cos(th)[:, None] * .2 * np.ones(32)], -1), CORE, closed=True, flip=True, bone=CHEST)
    # belt: a deep V of gold over the mantle
    bx = np.linspace(-1, 1, 61); ang = bx * np.pi * 1.004; yb = 8.75 - .95 * np.exp(-(bx * 7.5) ** 2) - .22 * np.exp(-(bx * 3) ** 2); r = robe_profile(yb) + .10
    q = np.stack([r * np.sin(ang), yb, r * np.cos(ang) / 1.25], 1); hh = .20 + .15 * np.exp(-(bx * 7) ** 2); M.sweep(q, hh, .09, up=norm(q * V(1, 0, 1.5)), sides=8, power=.6, bone=CHEST)
    for o in (.30, -.30): M.sweep(q + V(0, 1, 0) * (o * hh / .2 * .75)[:, None] + norm(q * V(1, 0, 1.5)) * .03, .045, sides=6, up=(0, 1, 0), bone=CHEST)
    # ---- shoulders: layered blades with gold edges and a seal
    for s in (1, -1):
        for j, (p, W, T) in enumerate([
            ([(.95, 12.30, .10), (2.35, 12.62, .15), (3.7, 12.75, .05), (5.5, 13.65, -.25)], 1.12, .20),
            ([(1.15, 11.85, .20), (2.5, 11.92, .30), (3.8, 11.78, .20), (5.35, 12.25, .0)], .98, .17),
            ([(.80, 11.25, .10), (2.4, 11.3, .40), (3.3, 11.05, .35), (4.35, 11.15, .2)], .78, .14)]):
            q = bez(p, 26); t = np.linspace(0, 1, 26); wd = W * (1 - t ** 2.6) * (.62 + .38 * smooth(0, .25, t)) + .012; tk = T * (1 - t ** 2.2) + .01; up = V(-.12, 1, .55)
            sg = (lambda v: v) if s > 0 else mirror; q = sg(q); up = sg(up)
            M.sweep(q, wd, tk, PLATE, up=up, sides=14, bone=CHEST, power=.8)
            d = norm(np.gradient(q, axis=0)); u = norm(up - (d @ up)[:, None] * d); side = np.cross(d, u)
            for o in (1, -1): M.sweep(q + side * wd[:, None] * o, .085 * (1 - t * .75), .075 * (1 - t * .75), up=u, sides=7, bone=CHEST)
            M.sweep(q + u * tk[:, None], .05 * (1 - t * .8), .035, up=u, sides=5, bone=CHEST)
        c = V(s * 1.75, 11.93, 1.28); a = np.linspace(0, 2 * np.pi, 33)   # seal
        for r in (.36, .24): M.sweep(c + np.stack([np.cos(a) * r, np.sin(a) * r, 0 * a], 1), .05, sides=6, bone=CHEST)
        M.grid(c + np.stack([np.sin(th)[:, None] * np.cos(ph) * .21, np.sin(th)[:, None] * np.sin(ph) * .21, np.cos(th)[:, None] * .1 * np.ones(32)], -1), GEM, closed=True, flip=True, bone=CHEST)
        # shoulder ball, so the arm never shows a gap
        t = np.linspace(0, 1, 18); M.sweep(spline([V(s * 1.0, 11.2, .02), V(s * 1.7, 11.35, .05), V(s * 2.4, 11.33, .1), V(s * 3.1, 11.1, .12)], 18), .90 * np.sqrt(np.maximum(0, 1 - (2 * t - 1) ** 4)) + .004, None, MANTLE, sides=36, bone=CHEST)
    # standing collar, open at the front
    ca = np.linspace(-1.75, 1.75, 49); cr = np.linspace(0, 1, 9); C = np.zeros((9, 49, 3)); top = lambda a: 1.30 - .30 * abs(a) ** 1.3
    for i, k in enumerate(cr):
        R = 1.02 + .62 * k ** 1.5; yy = 11.95 + top(ca) * k; C[i] = np.stack([R * np.sin(ca), yy, -.12 - R * np.cos(ca) * .92], 1)
    M.grid(C, MANTLE, flip=True, bone=CHEST); M.sweep(C[-1], .085, sides=7, up=(0, 1, 0), bone=CHEST)
    for c in (0, -1): M.sweep(C[3:, c], np.linspace(.004, .085, 6), sides=7, bone=CHEST)
    build_head(M); build_halo(M)
    return M.finish(under=(FACE, HAIR))


# ================================================================ head (version 6 of the drawings)
K, HC = 1.32, V(0, 13.85, .15)
def face_field(h):
    hx = abs(h[:, 0]); g = np.stack([hx, h[:, 1], h[:, 2]], 1); f = ell(h - V(0, .22, -.08), (.74, .92, .86))
    ty = np.clip((.25 - h[:, 1]) / 1.25, 0, 1); j = h - V(0, .02, -.06); j[:, 0] = j[:, 0] / (1 - .50 * ty * ty); eg = ell(j, (.735, 1.02, .86)) * .75
    pn = (np.stack([np.sqrt(hx * hx + .0064), g[:, 1], g[:, 2]], 1) - V(.08, -.45, .745)) @ norm(V(.42, -.10, 1.)); eg = -smin(-eg, -pn, .16); f = smin(f, eg, .06)
    f = smin(f, cap(h, (0, .16, .775), (0, -.15, .865), .030, .046), .17); f = smin(f, cap(g, (.06, .17, .80), (.52, .34, .58), .05, .045), .11)
    f = smin(f, cap(g, (.40, -.18, .52), (.55, -.05, .40), .12, .10), .22)           # cheekbones
    return np.maximum(f, -eye_field(g))
def eye_q(g, z=0.):
    q = g - V(.27, .03, .74 + z); c, s = .94, .34; return np.stack([q[:, 0] * c + q[:, 1] * s, -q[:, 0] * s + q[:, 1] * c, q[:, 2]], 1)
def eye_field(g): return ell(eye_q(g), (.20, .062, .22))
def head_neck(h): return smin(face_field(h), cap(h, (0, -.45, -.15), (0, -1.9, -.1), .36, .46), .10)
def helm_field(h):
    hx = abs(h[:, 0]); y = h[:, 1]; el = ell(h - V(0, .28, -.14), (.87, 1.08, 1.02)); op = np.maximum(hx - .565 - .07 * y, y - .29 - .42 * hx)
    up = y - np.maximum(1.30 - 2.2 * hx, .70 + .10 * np.sin(hx * 4)); gd = np.maximum(op - .34 * smooth(-1.05, .35, y), up)
    pl = np.maximum(np.maximum(abs(el) - .06, np.maximum(-op, gd)), -h[:, 2] + .02) * .6
    e = np.maximum(np.maximum(abs(el) - .10, abs(op - .02) - .035), np.maximum(np.maximum(-h[:, 2] + .02, up), -(y + .98))) * .6
    e2 = np.maximum(np.maximum(abs(el) - .09, abs(up) - .03), np.maximum(-h[:, 2] + .02, hx - .8)) * .6
    return np.minimum(np.minimum(pl, e), e2)

def build_head(M):
    S = lambda h: np.asarray(h) * K + HC; inv = lambda p: (p - HC) / K; lo, hi = S(V(-1.1, -1.5, -1.3)), S(V(1.1, 1.5, 1.2))
    M.field(lambda p: head_neck(inv(p)) * K, lo, hi, .032, FACE, target=9000, bone=HEAD)
    M.field(lambda p: helm_field(inv(p)) * K, S(V(-1.05, -1.1, -.05)), S(V(1.05, 1.5, 1.1)), .018, GOLD, target=14000, bone=HELM, near=.05)
    zs = lambda x, y, k: -.14 + 1.02 * k * np.sqrt(np.maximum(0, 1 - ((x / .87) ** 2 + ((y - .28) / 1.08) ** 2) / k ** 2)); t = np.linspace(0, 1, 26)
    side = np.stack([.565 + .07 * (-.78 + 1.32 * t), -.78 + 1.32 * t], 1); brow = np.stack([.603 * (1 - t), .29 + .42 * .603 * (1 - t)], 1)
    for m in (np.array, mirror):
        for q in (side, brow): q = np.column_stack([q, zs(q[:, 0], q[:, 1], 1.05)]); M.sweep(m(S(q)), .050 * K, .055 * K, up=m(norm((q - V(0, .28, -.14)) / V(.87, 1.08, 1.02) ** 2)), sides=10, bone=HELM)
    # eyes, tears, brow gem
    for s in (1, -1):
        c0 = V(.27, .03, .70); t = .5 - .5 * np.cos(np.linspace(0, np.pi, 19)); e = np.stack([-.19 + .38 * t] * 1, 1); q = c0 + np.stack([e[:, 0] * .94, e[:, 0] * .34, .02 - .10 * abs(2 * t - 1) ** 2], 1)
        z = np.sqrt(np.maximum(0, 1 - (2 * t - 1) ** 2)); M.sweep(S(q * V(s, 1, 1)), z * .062 * K + .004, z * .07 * K + .004, EYE, up=(0, 1, 0), sides=14, bone=HEAD)
        ty = np.linspace(-.02, -.66, 26); tx = .27 + .05 * np.sin(ty * 9); tp = np.stack([tx, ty], 1); z = np.full(26, 1.2)
        for _ in range(60): z -= np.clip(smin(face_field(np.stack([tx, ty, z], 1)), 9., .1), -.3, .3) * .8
        M.sweep(S(np.stack([tx * s, ty, z + .004], 1)), np.linspace(.030, .012, 26) * K, .014 * K, TEAR, sides=6, bone=HEAD)
    c = V(0, .60, .99); D = [V(0, .30, 0), V(.13, 0, 0), V(0, -.30, 0), V(-.13, 0, 0)]; tilt = lambda v: v * V(1, .96, 1) + V(0, 0, -v[1] * .28)
    pts = np.array([S(c + tilt(d)) for d in D] + [S(c + V(0, 0, .13))]); ft = [(1, 0, 4), (2, 1, 4), (3, 2, 4), (0, 3, 4)]; p2 = pts[np.array(ft).ravel()]; M.add(p2, np.arange(12).reshape(4, 3), GEM, bone=HELM)
    M.sweep(np.array([S(c + tilt(d * 1.18)) for d in (*D, D[0], D[1])]), .05, .06, sides=6, bone=HELM)
    # horns with soft rings
    for a, b, c1, d, w in [((.40, .70, .62), (1.55, 1.02, .25), (.42, 2.0, 0), (.80, 3.05, -.1), .175), ((.74, .26, .32), (1.75, .08, .05), (1.62, 1.05, -.05), (1.08, 1.62, -.1), .165), ((.24, .92, .74), (.78, 1.05, .62), (.62, 1.55, .5), (.40, 1.95, .45), .10)]:
        t = np.linspace(0, 1, 44); q = S(bez([a, b, c1, d], 44)); r = w * K * (1 - t ** 2 * .97) * (1 + .035 * np.sin(t * 70) * smooth(.75, .1, t))
        for m in (q, mirror(q)): M.sweep(m, r, sides=12, bone=HELM)
    for s in (1, -1): M.sweep(S(np.array([V(.70 * s, -.15, .42), V(.66 * s, -.5, .52), V(.58 * s, -.82, .60), V(.47 * s, -1.18, .64)])), np.array([.10, .085, .055, .008]) * K, sides=8, bone=HELM)
    # hair: a cap over the skull and long loose locks
    M.field(lambda p: (lambda h: np.maximum(ell(h - V(0, .34, -.26), (.86, 1.02, .97)) + .013 * smooth(.12, .7, np.hypot(h[:, 0], h[:, 1] - .2)) * np.sin(np.arctan2(h[:, 0], h[:, 1] - .2) * 26), -np.maximum(np.maximum(abs(h[:, 0]) - .62, h[:, 1] - .62), -h[:, 2])) * .8 * K)(inv(p)), S(V(-1, -1, -1.4)), S(V(1, 1.5, .9)), .032, HAIR, target=13000, bone=HEAD)
    for s in (1, -1):
        for i in range(26):
            k = i / 25.; a = V(.60 + .18 * np.sin(k * 3) - .45 * k ** 3, .62 - .75 * k * (1 - k) - .1 * k, -.10 - .95 * k); out = rnd.uniform(.6, 1.) * (1.25 - .55 * k); drop = rnd.uniform(2.2, 4.6) * (.75 + .4 * k); bk = -.6 - 1.1 * k - rnd.uniform(0, .5)
            q = spline([a, a + V(.42 * out, -.55, -.12), a + V(.55 * out, -1.35, .3 * bk), a + V((1.0 + rnd.uniform(-.2, .3)) * out, -.55 * drop, .8 * bk), a + V((1.5 + rnd.uniform(-.4, .5)) * out, -.80 * drop + .2, 1.1 * bk), a + V((2.0 + rnd.uniform(-.3, .7)) * out, -.95 * drop + rnd.uniform(0, .8), 1.3 * bk)], 26)
            q = S(q * V(s, 1, 1)); t = np.linspace(0, 1, 26); w = rnd.uniform(.17, .25) * K * (1 - t ** 1.8 * .985) * (.7 + .3 * smooth(0, .2, t))
            q[:, 2] = np.minimum(q[:, 2], np.where(q[:, 1] < 13.1, -1.05 - .25 * k, 9)) if k > .25 else q[:, 2]
            M.sweep(q, w, w * .5, HAIR, up=norm(q - V(0, 13.5, -.4)), sides=7, bone=HEAD, bone1=CHEST, w=smooth(.1, .6, t) * .7, cloth=.9 * t ** 1.5)
        for i in range(11):   # the locks the wind lifts over his shoulders
            k = i / 10.; a = V(.74 + .06 * k, .10 - .22 * k, -.12 - .5 * k); out = 1.35 + 1.25 * k + rnd.uniform(-.2, .3); lift = rnd.uniform(-.35, .35)
            q = spline([a, a + V(.20, -.42, 0), a + V(.45 * out, -.62 + .2 * lift, -.12), a + V(.85 * out, -.42 + lift * .5, -.25 - .2 * k), a + V(1.2 * out, -.62 + lift, -.35 - .3 * k), a + V(1.62 * out, -.25 + lift * 1.3, -.45 - .3 * k)], 30)
            t = np.linspace(0, 1, 30); q[:, 1] += .10 * np.sin(t * 9 + i * 1.7) * t; q = S(q * V(s, 1, 1)); w = rnd.uniform(.15, .21) * K * (1 - t ** 1.7 * .985) * (.75 + .25 * smooth(0, .2, t))
            M.sweep(q, w, w * .55, HAIR, up=(0, 0, 1), sides=7, bone=HEAD, bone1=CHEST, w=smooth(.15, .7, t) * .5, cloth=t ** 1.5)

    for i in range(9):   # the locks that close the gap at his nape
        x = (i - 4) / 4 * .30; q = spline([V(x * .8, .55, -1.02), V(x, .05, -1.14), V(x * 1.25, -.6, -1.12), V(x * 1.7, -1.5, -1.2 - .06 * (i % 2)), V(x * 2.4, -2.5 - .25 * (i % 3), -1.35)], 24); t = np.linspace(0, 1, 24); w = .155 * K * (1 - t ** 2.2 * .98) * (.6 + .4 * smooth(0, .2, t))
        M.sweep(S(q), w, w * .5, HAIR, up=(0, 0, -1), sides=7, bone=HEAD, bone1=CHEST, w=smooth(.1, .6, t) * .7, cloth=.7 * t ** 1.5)


# ================================================================ the ring behind the head
def build_halo(M):
    c, R = V(0, 15.3, -2.0), 3.5; pol = lambda a, r, z=0: c + np.stack([np.sin(a) * r, np.cos(a) * r, np.zeros_like(a) + z], -1); a = np.linspace(0, 2 * np.pi, 129)
    for q, w in ((1, .055), (.95, .02), (.80, .02), (.77, .05), (.66, .025)): M.sweep(pol(a, R * q), w * 1.2, w, sides=8, up=(0, 0, 1), bone=HALO, part=2)
    runes = np.random.RandomState(900)
    for i in range(64):
        if i % 4 == 0: continue
        b = i / 64 * 2 * np.pi; o = pol(np.array([b]), R * .875)[0]; ux, uy = V(np.cos(b), -np.sin(b), 0), V(np.sin(b), np.cos(b), 0)
        for _ in range(4):
            e = np.round(runes.rand(4) * 2) / 2 - .5
            if abs(e[0] - e[2]) + abs(e[1] - e[3]) < .1: continue
            M.sweep(np.array([o + ux * e[0] * .2 + uy * e[1] * .27, o + ux * e[2] * .2 + uy * e[3] * .27]), .022, sides=4, bone=RUNES, part=1)
    for i in range(16):
        b = i / 16 * 2 * np.pi; big = i % 2 == 0; o, n, w = (1.72, .42, .15) if i == 0 else (1.42, .58, .13) if big else (1.20, .93, .05)
        ux = V(np.cos(b), -np.sin(b), 0); x = np.concatenate([np.linspace(n, .90, 9), np.linspace(.90, o, 14)[1:]]) if big else np.linspace(n, o, 12)
        k = np.where(x < .90, (x - n) / (.90 - n), (o - x) / (o - .90)) if big else 1 - (x - n) / (o - n); wd = R * w * np.clip(k, 0, 1) ** 1.7 + .004
        M.sweep(pol(np.full(len(x), b), R * x), wd, wd * .42 + .003, sides=4, up=(0, 0, 1), bone=HALO, part=2)
        if big:
            z = R * w * .42 + .02; m = pol(np.array([b]), R * .90, z)[0]; q = np.linspace(0, 2 * np.pi, 25)
            M.sweep(m + np.stack([np.cos(q), np.sin(q), 0 * q], 1) * R * w * .5, .035, sides=6, bone=HALO, part=2)
            rr = np.linspace(0, 1, 4); M.grid(m + np.stack([rr[:, None] * np.cos(q[:-1]), rr[:, None] * np.sin(q[:-1]), 0 * rr[:, None] * q[:-1]], -1) * R * w * .5 - V(0, 0, .015), PLATE, closed=True, flip=True, bone=HALO, part=2)
            for _ in range(4):
                e = (np.round(runes.rand(4) * 2) / 2 - .5) * R * w * .55
                if abs(e[0] - e[2]) + abs(e[1] - e[3]) > .02: M.sweep(np.array([m + V(e[0], e[1], .02), m + V(e[2], e[3], .02)]), .02, sides=4, bone=HALO, part=1)


# ================================================================ one arm, straight along +y, palm to +z, thumb to +x (his right arm)
L1, L2 = 3.5, 3.2; HS = 1.45   # shared with OrathionRig
FX = [-.33 + i * .22 for i in range(4)]; FL = [1 - .13 * abs(i - 1.4) for i in range(4)]
def finger(i):
    a = V(FX[i], .84, 0); b = a + V((i - 1.5) * .05, .46 * FL[i], 0); c = b + V((i - 1.5) * .035, .36 * FL[i], 0); return a, b, c, c + V(0, .32 * FL[i], 0)
THUMB = (V(.34, .20, .04), V(.70, .56, .10), V(.88, .98, .14))
def hand_field(p):
    q = p.copy(); q[:, 2] = q[:, 2] + .10 * (q[:, 0] / .5) ** 2; d = box(q - V(0, .44, 0), (.43, .47, .165), .155)
    d = smin(d, ell(p - V(.24, .30, .10), (.20, .32, .13)), .1); d = smin(d, ell(p - V(-.27, .32, .09), (.15, .34, .11)), .1); d = smin(d, cap(p, (0, -.35, 0), (0, .12, 0), .26, .30), .22)
    for i in range(4):
        a, b, c, e = finger(i); f = np.minimum(cap(p, a, b, .122, .108), np.minimum(cap(p, b, c, .113, .094), cap(p, c, e, .097, .035))); d = smin(d, f, .05)
    return smin(d, np.minimum(cap(p, THUMB[0], THUMB[1], .17, .12), cap(p, THUMB[1], THUMB[2], .118, .038)), .1)
def hand_bones(p):
    """Bone and blend of each point: 2 the hand, 3 + 3f + j the fingers, 15 and 16 the thumb."""
    k = len(p); b0 = np.full(k, 2.); b1 = np.full(k, 2.); w = np.zeros(k); D = np.stack([cap(p, finger(i)[0], finger(i)[3], .1, .04) for i in range(4)] + [np.minimum(cap(p, THUMB[0], THUMB[1], .15, .12), cap(p, THUMB[1], THUMB[2], .118, .04))], 1); near = D.argmin(1)
    for i in range(4):
        a, b, c, e = finger(i); m = (near == i) & (p[:, 1] > .70); y = p[:, 1]
        for j, (lo, first, second) in enumerate([(a[1], 2, 3 + 3 * i), (b[1], 3 + 3 * i, 4 + 3 * i), (c[1], 4 + 3 * i, 5 + 3 * i)]):
            s = m & (y > lo - .12); b0[s] = first; b1[s] = second; w[s] = smooth(lo - .10, lo + .10, y[s])
    m = (near == 4) & (D[:, 4] < .12); u = norm(THUMB[1] - THUMB[0]); y = (p - THUMB[0]) @ u; L = np.linalg.norm(THUMB[1] - THUMB[0]); s = m & (y > .02); b0[s] = 2; b1[s] = 15; w[s] = smooth(.02, .26, y[s])
    s = m & (y > L - .12); b0[s] = 15; b1[s] = 16; w[s] = smooth(L - .10, L + .10, y[s]); return dict(bone=b0, bone1=b1, w=w)

def build_arm():
    M = Mesh(); n = 64; a = np.linspace(0, 2 * np.pi, n, endpoint=False)
    def tube(ys, rs, mat, fold=0., cloth=None, seg=n, ruffle=9, mouth=0.):
        ys, rs = np.asarray(ys, float), np.asarray(rs, float); th = np.linspace(0, 2 * np.pi, seg, endpoint=False); f = np.broadcast_to(np.asarray(fold, float), ys.shape); r = rs[:, None] + f[:, None] * np.sin(th * ruffle + ys[:, None] * 1.3)
        slant = mouth * smooth(L1 + 1.0, ys[-1], ys)[:, None] * (-np.cos(th)); P = np.stack([r * np.sin(th), ys[:, None] + slant, r * np.cos(th)], -1); y = P[..., 1]
        w = smooth(L1 - .55, L1 + .55, y); c = np.zeros_like(y) if cloth is None else np.broadcast_to(np.asarray(cloth)[:, None], y.shape); M.grid(P, mat, closed=True, bone=0, bone1=1, w=w, cloth=c); return P, w, c
    ring = lambda y, r, ra, rb, bone=0, mat=GOLD, sides=8: M.sweep(np.stack([r * np.sin(np.append(a, 0)), np.full(n + 1, y), r * np.cos(np.append(a, 0))], 1), ra, rb, mat, up=(0, 1, 0), sides=sides, bone=bone)
    ys = np.concatenate([-.72 * np.cos(np.linspace(0, np.pi / 2, 8)), np.linspace(.18, L1 + 1.0, 23), np.linspace(L1 + 1.15, L1 + L2 - .45, 14)]); t = (ys - L1 - .4) / (L2 - .85)
    rs = np.where(ys < L1, .80 - .06 * ys, .59) - .10 * np.exp(-((ys - 1.75) / .35) ** 2) + .74 * np.clip(t, 0, 1) ** 1.6; rs = np.where(ys < 0, .80 * np.sqrt(np.maximum(0, 1 - (ys / .721) ** 2)) + .01, rs)
    P, w, c = tube(ys, rs, MANTLE, fold=.010 + .040 * np.clip(t, 0, 1), cloth=.75 * np.clip(t, 0, 1) ** 1.4, mouth=.42)
    M.sweep(np.vstack([P[-1], P[-1][:1]]), .085, .10, sides=8, up=(0, 1, 0), bone=1, cloth=.75)
    q = P[-3] * V(1.02, 1, 1.02); M.sweep(np.vstack([q, q[:1]]), .035, sides=5, up=(0, 1, 0), bone=1, cloth=.62)
    for y, r in ((1.42, .73), (2.08, .70)): ring(y, r, .055, .055)      # armband with diamonds
    for i in range(10):
        b = i / 10 * 2 * np.pi; o = V(np.sin(b), 0, np.cos(b)); s = V(np.cos(b), 0, -np.sin(b)); M.sweep(np.array([V(0, 1.75, 0) + o * .68 + d for d in (V(0, .24, 0), s * .16, V(0, -.24, 0), -s * .16, V(0, .24, 0), s * .16)]), .025, sides=4, up=o, bone=0)
    # forearm of stars, bracer, wrist rings
    tube(np.linspace(L1 + .2, L1 + L2 + .05, 14), np.linspace(.44, .36, 14), SKIN, seg=24)
    tube(np.linspace(L1 + L2 - 1.0, L1 + L2 - .08, 6), [.50, .47, .45, .45, .46, .49], PLATE, seg=32)
    for y, r, k in ((-1.0, .50, .06), (-.55, .46, .03), (-.08, .50, .075)): ring(L1 + L2 + y, r, k, k, 1)
    H = lambda p: p * HS + V(0, L1 + L2, 0); inv = lambda p: (p - V(0, L1 + L2, 0)) / HS
    M.field(lambda p: hand_field(inv(p)) * HS, H(V(-.75, -.5, -.42)), H(V(1.05, 2.15, .45)), .042, SKIN, target=9000, bones=lambda p: hand_bones(inv(p)))
    # gold on the fingers: two rings and a claw, and a plate on the back of the hand
    def fring(c, d, r, bone, k=.022):
        d = norm(d); s = norm(np.cross(d, V(0, 0, 1))); u = np.cross(s, d); b = np.linspace(0, 2 * np.pi, 17); M.sweep(H(c + np.cos(b)[:, None] * s * r + np.sin(b)[:, None] * u * r), k * HS, k * 1.7 * HS, sides=6, up=d, bone=bone)
    def claw(c, e, r, bone): x = np.linspace(0, 1, 7)[:, None]; M.sweep(H(c + (e - c) * x * 1.36), r * HS * np.sqrt(1 - x[:, 0] ** 2.2) + .004, sides=10, bone=bone)
    for i in range(4):
        f = finger(i); fring((f[0] + f[1]) / 2, f[1] - f[0], .122, 3 + 3 * i); fring((f[1] + f[2]) / 2, f[2] - f[1], .110, 4 + 3 * i); claw(f[2] + (f[3] - f[2]) * .42, f[3], .078, 5 + 3 * i)
    fring((THUMB[0] + THUMB[1]) / 2 + V(.02, .02, 0), THUMB[1] - THUMB[0], .150, 15); claw(THUMB[1] + (THUMB[2] - THUMB[1]) * .45, THUMB[2], .088, 16)
    c0 = V(0, .46, -.20); q = np.linspace(0, 2 * np.pi, 25); M.sweep(H(c0 + np.stack([np.cos(q) * .19, np.sin(q) * .19, 0 * q], 1)), .032 * HS, sides=6, bone=2)
    th = np.linspace(0, np.pi / 2, 6); M.grid(H(c0 + np.stack([np.sin(th)[:, None] * np.cos(q[:-1]) * .15, np.sin(th)[:, None] * np.sin(q[:-1]) * .15, -np.cos(th)[:, None] * .07 * np.ones(24)], -1)), GEM, closed=True, bone=2)
    for i in range(4): f = finger(i); M.sweep(H(np.array([c0 + V(FX[i] * .55, .17, 0), c0 + V(FX[i] * .8, .30, .02), V(FX[i], .90, -.135)])), .020 * HS, sides=5, bone=2)
    return M.finish()


if __name__ == '__main__':
    out = []
    for name, b in (('body', build_body), ('arm', build_arm)):
        m = b(); m.write(out); print(name, len(m.p), 'vertices', len(m.t), 'triangles', m.p.min(0).round(1), m.p.max(0).round(1))
    with open(sys.argv[1], 'wb') as f:
        f.write(gzip.compress(struct.pack('>ii', 0x4F524154, len(out)) + b''.join(out), 9, mtime=0)); print(f.tell(), 'bytes')
