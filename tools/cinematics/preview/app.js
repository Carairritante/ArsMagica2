import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
import {
  TPS,
  GROUP_LANES,
  normalizeScene,
  sampleCamera,
  applyGroupArrivalFrame,
  samplePose,
  sampleActor,
  sampleLook,
  sampleOverlays,
  toThree,
  decodeOrathionBinary,
} from './engine.js';

window.__amPreviewBooted = true;

const ui = {
  sceneSelect: document.getElementById('sceneSelect'),
  reloadBtn: document.getElementById('reloadBtn'),
  fileInput: document.getElementById('fileInput'),
  fileLabel: document.getElementById('fileLabel'),
  modeSceneBtn: document.getElementById('modeSceneBtn'),
  modeOrbitBtn: document.getElementById('modeOrbitBtn'),
  aspectSelect: document.getElementById('aspectSelect'),
  meshStatus: document.getElementById('meshStatus'),
  viewportWrap: document.getElementById('viewportWrap'),
  stageFrame: document.getElementById('stageFrame'),
  canvas: document.getElementById('glCanvas'),
  barTop: document.getElementById('barTop'),
  barBottom: document.getElementById('barBottom'),
  safeGuides: document.getElementById('safeGuides'),
  fadeOverlay: document.getElementById('fadeOverlay'),
  captionOverlay: document.getElementById('captionOverlay'),
  captionSpeaker: document.getElementById('captionSpeaker'),
  captionText: document.getElementById('captionText'),
  captionSub: document.getElementById('captionSub'),
  statusBanner: document.getElementById('statusBanner'),
  camTelemetry: document.getElementById('camTelemetry'),
  lookTelemetry: document.getElementById('lookTelemetry'),
  eventList: document.getElementById('eventList'),
  toggleLetterbox: document.getElementById('toggleLetterbox'),
  toggleGuides: document.getElementById('toggleGuides'),
  togglePath: document.getElementById('togglePath'),
  toggleFrustum: document.getElementById('toggleFrustum'),
  toggleLook: document.getElementById('toggleLook'),
  groupSlider: document.getElementById('groupSlider'),
  groupLabel: document.getElementById('groupLabel'),
  playBtn: document.getElementById('playBtn'),
  stepBackBtn: document.getElementById('stepBackBtn'),
  stepFwdBtn: document.getElementById('stepFwdBtn'),
  prevCutBtn: document.getElementById('prevCutBtn'),
  nextCutBtn: document.getElementById('nextCutBtn'),
  speedSelect: document.getElementById('speedSelect'),
  loopBtn: document.getElementById('loopBtn'),
  timeReadout: document.getElementById('timeReadout'),
  markersCanvas: document.getElementById('markersCanvas'),
  scrubber: document.getElementById('scrubber'),
};

const state = {
  scenesBase: '/src/main/resources/assets/amcinematics/scenes/',
  currentSceneName: '',
  scene: null,
  tick: 0,
  playing: false,
  speed: 1.0,
  loop: true,
  mode: 'scene', // 'scene' | 'orbit'
  showLetterbox: true,
  showGuides: false,
  showPath: true,
  showFrustum: true,
  showLook: true,
  groupCount: 0,
  orathionGeom: null,
};

// --- Three.js Renderer & Cameras ---
const renderer = new THREE.WebGLRenderer({ canvas: ui.canvas, antialias: true, powerPreference: 'high-performance' });
renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
renderer.setClearColor(0x070512, 1);

const world = new THREE.Scene();
world.fog = new THREE.FogExp2(0x080515, 0.0011);

const sceneCam = new THREE.PerspectiveCamera(70, 16 / 9, 0.15, 2800);
const orbitCam = new THREE.PerspectiveCamera(58, 16 / 9, 0.2, 4000);
orbitCam.position.set(-22, 18, -58);

const controls = new OrbitControls(orbitCam, renderer.domElement);
controls.enableDamping = true;
controls.target.set(0, 6, -15);
controls.enabled = false;

// Lighting
const ambient = new THREE.AmbientLight(0x8880b8, 0.85);
world.add(ambient);
const keyLight = new THREE.DirectionalLight(0xffe6c0, 1.35);
keyLight.position.set(-40, 90, 50);
world.add(keyLight);
const rimLight = new THREE.DirectionalLight(0x9b6dff, 1.0);
rimLight.position.set(50, 40, -60);
world.add(rimLight);

// Reference Arena Disc & Grid
const arenaGroup = new THREE.Group();
const grid = new THREE.GridHelper(160, 32, 0x3b2c68, 0x1c1534);
grid.position.y = -0.02;
arenaGroup.add(grid);

const discGeo = new THREE.CylinderGeometry(36, 36, 0.3, 48);
const discMat = new THREE.MeshStandardMaterial({ color: 0x18132d, roughness: 0.85, metalness: 0.15, transparent: true, opacity: 0.72 });
const disc = new THREE.Mesh(discGeo, discMat);
disc.position.y = -0.18;
arenaGroup.add(disc);

const ringGeo = new THREE.RingGeometry(35.4, 36.2, 64);
const ringMat = new THREE.MeshBasicMaterial({ color: 0x6ce5ff, side: THREE.DoubleSide, transparent: true, opacity: 0.45 });
const ring = new THREE.Mesh(ringGeo, ringMat);
ring.rotation.x = -Math.PI / 2;
ring.position.y = 0.02;
arenaGroup.add(ring);
world.add(arenaGroup);

// Camera helper & path visualization (visible in orbit mode)
const camHelper = new THREE.CameraHelper(sceneCam);
world.add(camHelper);
const lookLineGeo = new THREE.BufferGeometry().setFromPoints([new THREE.Vector3(), new THREE.Vector3(0, 0, 1)]);
const lookLine = new THREE.Line(lookLineGeo, new THREE.LineBasicMaterial({ color: 0xf5c96b }));
world.add(lookLine);
const pathGroup = new THREE.Group();
world.add(pathGroup);

// Dynamic actors & character rigs
const dynamicGroup = new THREE.Group();
world.add(dynamicGroup);

function buildHumanoid(bodyColor, accentColor) {
  const root = new THREE.Group();
  const bodyMat = new THREE.MeshStandardMaterial({ color: bodyColor, roughness: 0.65 });
  const accentMat = new THREE.MeshStandardMaterial({ color: accentColor, roughness: 0.45, emissive: accentColor, emissiveIntensity: 0.18 });
  const torso = new THREE.Mesh(new THREE.BoxGeometry(0.56, 0.74, 0.30), bodyMat);
  torso.position.y = 1.07;
  root.add(torso);
  const head = new THREE.Mesh(new THREE.BoxGeometry(0.46, 0.46, 0.46), accentMat);
  head.position.y = 1.68;
  root.add(head);
  const legL = new THREE.Mesh(new THREE.BoxGeometry(0.24, 0.70, 0.24), bodyMat);
  legL.position.set(0.14, 0.35, 0);
  const legR = legL.clone();
  legR.position.x = -0.14;
  root.add(legL, legR);
  const armL = new THREE.Mesh(new THREE.BoxGeometry(0.20, 0.68, 0.20), accentMat);
  armL.position.set(0.40, 1.08, 0);
  const armR = armL.clone();
  armR.position.x = -0.40;
  root.add(armL, armR);
  root.userData = { head, torso, armL, armR };
  return root;
}

const subjectRig = buildHumanoid(0x3a64b8, 0x6ce5ff);
const veteranRig = buildHumanoid(0x6e40b5, 0xf5c96b);
const guestRigs = [];
for (let i = 0; i < GROUP_LANES.length; i++) {
  guestRigs.push(buildHumanoid(i === 0 ? 0x6e40b5 : 0x2c6e6a, i === 0 ? 0xf5c96b : 0x7ef2c8));
}
world.add(subjectRig, veteranRig, ...guestRigs);

let actorMeshes = [];

function createActorMesh(actor) {
  const matColor = actor.color || 0x88ccff;
  if (actor.type === 'colossus') {
    const group = new THREE.Group();
    if (state.orathionGeom) {
      const mat = new THREE.MeshStandardMaterial({
        vertexColors: true, roughness: 0.45, metalness: 0.35, transparent: true, opacity: 1, side: THREE.DoubleSide,
      });
      const mesh = new THREE.Mesh(state.orathionGeom, mat);
      group.add(mesh);
      group.userData.mats = [mat];
    } else {
      const mat = new THREE.MeshStandardMaterial({ color: 0x3b2566, emissive: 0x251044, roughness: 0.5, transparent: true });
      const body = new THREE.Mesh(new THREE.ConeGeometry(18, 130, 10), mat);
      body.position.y = 65;
      const halo = new THREE.Mesh(new THREE.TorusGeometry(26, 2.2, 8, 32), new THREE.MeshBasicMaterial({ color: 0xf5c96b }));
      halo.position.set(0, 145, -18);
      group.add(body, halo);
      group.userData.mats = [mat];
    }
    return group;
  }
  if (actor.type === 'planet' || actor.type === 'home') {
    const mat = new THREE.MeshStandardMaterial({
      color: actor.type === 'home' ? 0x3a82d6 : matColor,
      emissive: actor.type === 'home' ? 0x102848 : 0x2b1208,
      wireframe: false, roughness: 0.7, transparent: true,
    });
    const sphere = new THREE.Mesh(new THREE.SphereGeometry(1, 24, 16), mat);
    sphere.userData.mats = [mat];
    return sphere;
  }
  if (actor.type === 'ward') {
    const mat = new THREE.MeshBasicMaterial({ color: 0x62d8ff, wireframe: true, transparent: true, opacity: 0.45 });
    const dome = new THREE.Mesh(new THREE.SphereGeometry(1, 20, 12, 0, Math.PI * 2, 0, Math.PI * 0.55), mat);
    dome.userData.mats = [mat];
    return dome;
  }
  if (actor.type === 'skyrift' || actor.type === 'tear') {
    const mat = new THREE.MeshBasicMaterial({ color: 0xc27bff, side: THREE.DoubleSide, transparent: true, opacity: 0.75 });
    const plane = new THREE.Mesh(new THREE.PlaneGeometry(14, 4), mat);
    plane.userData.mats = [mat];
    return plane;
  }
  if (actor.type === 'slash') {
    const mat = new THREE.MeshBasicMaterial({ color: 0xffd088, side: THREE.DoubleSide, transparent: true, opacity: 0.7 });
    const blade = new THREE.Mesh(new THREE.PlaneGeometry(40, 1.5), mat);
    blade.userData.mats = [mat];
    return blade;
  }
  const mat = new THREE.MeshStandardMaterial({ color: matColor, emissive: matColor, emissiveIntensity: 0.35, transparent: true });
  const orb = new THREE.Mesh(new THREE.OctahedronGeometry(0.9, 1), mat);
  orb.userData.mats = [mat];
  return orb;
}

function rebuildSceneObjects() {
  for (const m of actorMeshes) dynamicGroup.remove(m);
  actorMeshes = [];
  while (pathGroup.children.length) pathGroup.remove(pathGroup.children[0]);
  if (!state.scene) return;

  for (const actor of state.scene.actors) {
    const mesh = createActorMesh(actor);
    dynamicGroup.add(mesh);
    actorMeshes.push(mesh);
  }

  // Build camera path spline per shot (break at cuts)
  let segment = [];
  const flushSegment = () => {
    if (segment.length < 2) { segment = []; return; }
    const geo = new THREE.BufferGeometry().setFromPoints(segment);
    const line = new THREE.Line(geo, new THREE.LineBasicMaterial({ color: 0x6ce5ff, transparent: true, opacity: 0.85 }));
    pathGroup.add(line);
    segment = [];
  };
  for (let i = 0; i < state.scene.camera.length; i++) {
    const k = state.scene.camera[i];
    if (k.cut) flushSegment();
    const p = toThree(k.pos);
    segment.push(new THREE.Vector3(p[0], p[1], p[2]));
    const dot = new THREE.Mesh(
      new THREE.SphereGeometry(k.cut ? 0.42 : 0.24, 8, 8),
      new THREE.MeshBasicMaterial({ color: k.cut ? 0xff6ca8 : 0x6ce5ff }),
    );
    dot.position.set(p[0], p[1], p[2]);
    pathGroup.add(dot);
    if (i + 1 < state.scene.camera.length && !state.scene.camera[i + 1].cut) {
      const next = state.scene.camera[i + 1];
      const steps = Math.max(2, Math.min(20, Math.ceil((next.t - k.t) / 2)));
      for (let s = 1; s < steps; s++) {
        const sub = sampleCamera(state.scene, k.t + ((next.t - k.t) * s) / steps);
        const sp = toThree(sub.pos);
        segment.push(new THREE.Vector3(sp[0], sp[1], sp[2]));
      }
    }
  }
  flushSegment();
}

function drawTimelineMarkers() {
  const cvs = ui.markersCanvas;
  const ctx = cvs.getContext('2d');
  const w = cvs.width;
  const h = cvs.height;
  ctx.clearRect(0, 0, w, h);
  if (!state.scene) return;
  const dur = Math.max(1, state.scene.duration);
  const xOf = (t) => Math.max(0, Math.min(w - 2, Math.round((t / dur) * (w - 2))));

  for (const k of state.scene.camera) {
    ctx.fillStyle = k.cut ? '#ff6ca8' : '#6ce5ff';
    ctx.fillRect(xOf(k.t), k.cut ? 0 : 9, k.cut ? 3 : 2, k.cut ? h : 9);
  }
  for (const e of state.scene.events) {
    if (e.type === 'title') ctx.fillStyle = '#b37cff';
    else if (e.type === 'sound') ctx.fillStyle = '#6be5a8';
    else if (e.type === 'impact' || e.type === 'shake' || e.type === 'fade') ctx.fillStyle = '#f5c96b';
    else continue;
    const width = Math.max(2, Math.round((Math.max(1, e.duration) / dur) * w));
    ctx.fillRect(xOf(e.t), e.type === 'sound' ? 12 : 2, Math.min(width, 28), 5);
  }
  for (const c of state.scene.score) {
    ctx.fillStyle = '#6be5a8';
    ctx.fillRect(xOf(c.t), 13, 3, 5);
  }
}

function populateEventList() {
  ui.eventList.innerHTML = '';
  if (!state.scene) return;
  const items = [];
  for (const k of state.scene.camera) {
    if (k.cut || k.t === 0) items.push({ t: k.t, label: k.cut ? `CORTE fov=${k.fov}` : `INÍCIO fov=${k.fov}`, color: '#ff6ca8' });
  }
  for (const e of state.scene.events) {
    if (e.type === 'title') items.push({ t: e.t, label: `FALA: ${(e.text || '').slice(0, 26)}`, color: '#b37cff' });
    else if (e.type === 'impact') items.push({ t: e.t, label: `IMPACTO stop=${e.stop || 0}`, color: '#f5c96b' });
    else if (e.type === 'fade') items.push({ t: e.t, label: `FADE ${e.from}->${e.to}`, color: '#f5c96b' });
  }
  items.sort((a, b) => a.t - b.t);
  for (const it of items) {
    const div = document.createElement('div');
    div.className = 'event-item';
    div.innerHTML = `<span class="mono" style="color:${it.color}">t=${it.t}</span><span>${it.label}</span>`;
    div.addEventListener('click', () => {
      state.tick = it.t;
      state.playing = false;
      updatePlayButton();
      applyFrame();
    });
    ui.eventList.appendChild(div);
  }
}

function getStageAspect() {
  const rect = ui.stageFrame.getBoundingClientRect();
  return Math.max(0.45, rect.width / Math.max(1, rect.height));
}

function applyAspectLayout() {
  const wrap = ui.viewportWrap.getBoundingClientRect();
  const mode = ui.aspectSelect.value;
  if (mode === 'free') {
    ui.stageFrame.style.width = '100%';
    ui.stageFrame.style.height = '100%';
  } else {
    const [rw, rh] = mode.split('/').map(Number);
    const target = rw / rh;
    let w = wrap.width;
    let h = w / target;
    if (h > wrap.height) {
      h = wrap.height;
      w = h * target;
    }
    ui.stageFrame.style.width = `${Math.floor(w)}px`;
    ui.stageFrame.style.height = `${Math.floor(h)}px`;
  }
  const rect = ui.stageFrame.getBoundingClientRect();
  const w = Math.max(1, Math.floor(rect.width));
  const h = Math.max(1, Math.floor(rect.height));
  renderer.setSize(w, h, false);
  sceneCam.aspect = w / h;
  sceneCam.updateProjectionMatrix();
  orbitCam.aspect = w / h;
  orbitCam.updateProjectionMatrix();
}

function updateHumanoid(rig, stand, pose, visible) {
  rig.visible = visible && !(pose && pose.hidden);
  if (!rig.visible) return;
  const px = stand[0] + (pose ? pose.move[0] : 0);
  const py = stand[1] + (pose ? pose.move[1] : 0);
  const pz = stand[2] + (pose ? pose.move[2] : 0);
  const p = toThree([px, py, pz]);
  rig.position.set(p[0], p[1], p[2]);
  rig.rotation.set(
    pose ? THREE.MathUtils.degToRad(pose.lean * 0.45) : 0,
    pose ? THREE.MathUtils.degToRad(-pose.turn) : 0,
    pose ? THREE.MathUtils.degToRad(pose.roll * 0.45) : 0,
  );
  if (pose && rig.userData.armR) {
    rig.userData.armR.rotation.x = THREE.MathUtils.degToRad(pose.right[0] || 0);
    rig.userData.armL.rotation.x = THREE.MathUtils.degToRad(pose.left[0] || 0);
  }
}

function applyFrame() {
  if (!state.scene) return;
  const t = state.tick;
  const aspect = getStageAspect();
  let cam = sampleCamera(state.scene, t);
  if (state.scene.groupArrival && state.groupCount > 0) {
    cam = applyGroupArrivalFrame(cam, t, state.groupCount, aspect);
  }

  const cPos = toThree(cam.pos);
  const cLook = toThree(cam.look);
  sceneCam.fov = cam.fov;
  sceneCam.position.set(cPos[0], cPos[1], cPos[2]);
  sceneCam.up.set(0, 1, 0);
  sceneCam.lookAt(cLook[0], cLook[1], cLook[2]);
  if (Math.abs(cam.roll) > 0.001) {
    sceneCam.rotateZ(THREE.MathUtils.degToRad(cam.roll));
  }
  sceneCam.updateProjectionMatrix();
  sceneCam.updateMatrixWorld(true);

  camHelper.visible = state.mode === 'orbit' && state.showFrustum;
  camHelper.update();
  pathGroup.visible = state.mode === 'orbit' && state.showPath;
  lookLine.visible = state.mode === 'orbit' && state.showFrustum;
  lookLine.geometry.setFromPoints([
    new THREE.Vector3(cPos[0], cPos[1], cPos[2]),
    new THREE.Vector3(cLook[0], cLook[1], cLook[2]),
  ]);

  // Update characters
  const subjectPose = samplePose(state.scene.pose, t);
  updateHumanoid(subjectRig, state.scene.stand, subjectPose, true);
  const vetPose = samplePose(state.scene.second, t);
  updateHumanoid(veteranRig, [state.scene.stand[0] + 1.85, state.scene.stand[1], state.scene.stand[2] - 0.45], vetPose, state.scene.second.length > 0 && state.groupCount === 0);

  for (let i = 0; i < guestRigs.length; i++) {
    const showGuest = i < state.groupCount;
    if (!showGuest) {
      guestRigs[i].visible = false;
      continue;
    }
    const lane = GROUP_LANES[i];
    const flight = state.scene.groupArrival ? 1 - Math.max(0, Math.min(1, (t - 74) / 28)) : 0;
    const hBase = subjectPose ? Math.max(0, subjectPose.move[1]) : 0;
    const gx = state.scene.stand[0] + lane[0] * (state.scene.groupArrival ? (0.63 + 0.37 * Math.min(1, t / 27)) : 1);
    const gy = state.scene.stand[1] + (state.scene.groupArrival ? hBase + flight * lane[2] : 0);
    const gz = state.scene.stand[2] + lane[1];
    updateHumanoid(guestRigs[i], [gx, gy, gz], null, true);
  }

  // Update actors
  for (let i = 0; i < state.scene.actors.length; i++) {
    const actor = state.scene.actors[i];
    const mesh = actorMeshes[i];
    const s = sampleActor(actor, t);
    if (!s || s.alpha <= 0.004) {
      mesh.visible = false;
      continue;
    }
    mesh.visible = true;
    const p = toThree(s.pos);
    mesh.position.set(p[0], p[1], p[2]);
    if (actor.type === 'colossus') {
      const sc = Math.max(0.01, s.scale);
      mesh.scale.set(sc, sc, sc);
      mesh.rotation.set(0, THREE.MathUtils.degToRad(-s.yaw), 0);
    } else if (actor.type === 'planet' || actor.type === 'home' || actor.type === 'ward') {
      const r = Math.max(0.1, s.scale * (actor.type === 'ward' ? Math.max(0.05, s.open) : 1));
      mesh.scale.set(r, r, r);
    } else {
      const sc = Math.max(0.1, s.scale);
      mesh.scale.set(sc, sc, sc);
      mesh.rotation.set(THREE.MathUtils.degToRad(s.tilt), THREE.MathUtils.degToRad(-s.yaw), 0);
    }
    if (mesh.userData.mats) {
      for (const m of mesh.userData.mats) m.opacity = Math.max(0.05, Math.min(1, s.alpha));
    }
  }

  // Letterbox & overlays
  const overlays = sampleOverlays(state.scene, t);
  const look = sampleLook(state.scene, t);
  if (look && state.showLook) {
    keyLight.color.setHex(look.key);
    rimLight.color.setHex(look.rim);
  }
  const barPct = state.mode === 'scene' && state.showLetterbox ? state.scene.letterbox * 100 : 0;
  ui.barTop.style.height = `${barPct}%`;
  ui.barBottom.style.height = `${barPct}%`;
  ui.safeGuides.classList.toggle('show', state.showGuides);

  if (state.mode === 'scene' && state.showLook && overlays.fadeAlpha > 0.005) {
    ui.fadeOverlay.style.opacity = String(Math.min(1, overlays.fadeAlpha));
    ui.fadeOverlay.style.background = `#${overlays.fadeColor.toString(16).padStart(6, '0')}`;
  } else {
    ui.fadeOverlay.style.opacity = '0';
  }

  if (state.mode === 'scene' && overlays.titles.length > 0) {
    const title = overlays.titles[overlays.titles.length - 1];
    const voice = String(title.voice || 'narrator').toLowerCase();
    ui.captionOverlay.style.display = 'block';
    ui.captionOverlay.className = voice === 'orathion' ? 'orathion' : 'narrator';
    const yPct = Math.max(barPct + 6, Math.min(100 - barPct - 16, Number(title.y || 0.72) * 100));
    ui.captionOverlay.style.top = `${yPct}%`;
    ui.captionSpeaker.textContent = voice === 'orathion' ? '✦ ORATHION ✦' : '';
    ui.captionText.textContent = title.text || '';
    ui.captionSub.textContent = title.subtitle || '';
  } else {
    ui.captionOverlay.style.display = 'none';
  }

  // Telemetry UI
  ui.scrubber.value = String(t);
  ui.timeReadout.textContent = `t = ${t.toFixed(1)} / ${state.scene.duration} (${(t / TPS).toFixed(2)}s)`;
  ui.statusBanner.textContent = `${state.currentSceneName} • ${state.mode === 'scene' ? 'Câmera da Cena' : 'Diretor Livre'} • Plano #${cam.shotIndex + 1} (${cam.ease})`;
  ui.camTelemetry.innerHTML = [
    ['Pos', cam.pos.map((v) => v.toFixed(2)).join(', ')],
    ['Look', cam.look.map((v) => v.toFixed(2)).join(', ')],
    ['FOV / Roll', `${cam.fov.toFixed(1)}° / ${cam.roll.toFixed(1)}°`],
    ['Curva', cam.ease],
    ['Shake', overlays.shakeStrength.toFixed(2)],
    ['Sons', overlays.activeSounds.map((s) => (s.name || '').replace('arsmagica2:', '')).join(', ') || '—'],
  ].map(([k, v]) => `<div class="k">${k}</div><div class="v">${v}</div>`).join('');

  ui.lookTelemetry.innerHTML = look ? [
    ['Bloom / Shafts', `${look.bloom.toFixed(2)} / ${look.shafts.toFixed(2)}`],
    ['Air / Ember', `${look.air.toFixed(2)} / ${look.ember.toFixed(2)}`],
    ['Vignette', look.vignette.toFixed(2)],
    ['Key / Rim', `#${look.key.toString(16).padStart(6, '0')} / #${look.rim.toString(16).padStart(6, '0')}`],
  ].map(([k, v]) => `<div class="k">${k}</div><div class="v">${v}</div>`).join('') : '<div class="muted">Sem faixa look</div>';
}

function updatePlayButton() {
  ui.playBtn.textContent = state.playing ? '⏸ Pausar' : '▶ Tocar';
}

function loadSceneObject(name, raw) {
  state.currentSceneName = name;
  state.scene = normalizeScene(raw);
  state.tick = Math.min(state.tick, state.scene.duration);
  ui.scrubber.max = String(state.scene.duration);
  rebuildSceneObjects();
  drawTimelineMarkers();
  populateEventList();
  applyFrame();
}

async function fetchScene(name) {
  const res = await fetch(`${state.scenesBase}${name}?_=${Date.now()}`);
  if (!res.ok) throw new Error(`HTTP ${res.status}`);
  const text = (await res.text()).replace(/^\uFEFF/, '');
  loadSceneObject(name, JSON.parse(text));
}

async function loadOrathionMesh(url) {
  try {
    const res = await fetch(url);
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    let buf;
    if (typeof DecompressionStream !== 'undefined') {
      const ds = new DecompressionStream('gzip');
      buf = await new Response(res.body.pipeThrough(ds)).arrayBuffer();
    } else {
      throw new Error('Navegador sem DecompressionStream');
    }
    const meshes = decodeOrathionBinary(buf);
    const body = meshes[0];
    const geom = new THREE.BufferGeometry();
    geom.setAttribute('position', new THREE.BufferAttribute(body.positions, 3));
    geom.setAttribute('normal', new THREE.BufferAttribute(body.normals, 3));
    geom.setAttribute('color', new THREE.BufferAttribute(body.colors, 3));
    geom.setIndex(new THREE.BufferAttribute(body.indices, 1));
    state.orathionGeom = geom;
    ui.meshStatus.textContent = `Orathion: ${body.triangleCount.toLocaleString()} tris`;
    ui.meshStatus.style.color = '#6be5a8';
    rebuildSceneObjects();
    applyFrame();
  } catch (err) {
    ui.meshStatus.textContent = `Orathion proxy (${err.message})`;
    ui.meshStatus.style.color = '#f5c96b';
  }
}

async function init() {
  applyAspectLayout();
  try {
    const res = await fetch('/api/scenes');
    if (res.ok) {
      const info = await res.json();
      state.scenesBase = info.scenesBase || state.scenesBase;
      ui.sceneSelect.innerHTML = '';
      for (const name of info.scenes) {
        const opt = document.createElement('option');
        opt.value = name;
        opt.textContent = name.replace(/\.json$/, '');
        ui.sceneSelect.appendChild(opt);
      }
      const preferred = info.scenes.includes('orathion_chegada.json') ? 'orathion_chegada.json' : info.scenes[0];
      if (preferred) {
        ui.sceneSelect.value = preferred;
        await fetchScene(preferred);
      }
      if (info.orathionMesh) loadOrathionMesh(info.orathionMesh);
    } else {
      ui.statusBanner.textContent = 'Modo arquivo local: clique em "Abrir JSON…" ou rode serve.py';
    }
  } catch {
    ui.statusBanner.textContent = 'Modo arquivo local: clique em "Abrir JSON…" ou rode python3 tools/cinematics/preview/serve.py';
    ui.meshStatus.textContent = 'Proxy (sem serve.py)';
  }
}

// --- Events & Shortcuts ---
ui.sceneSelect.addEventListener('change', () => {
  state.tick = 0;
  fetchScene(ui.sceneSelect.value).catch((e) => { ui.statusBanner.textContent = `Erro: ${e.message}`; });
});
ui.reloadBtn.addEventListener('click', () => {
  if (ui.sceneSelect.value) fetchScene(ui.sceneSelect.value).catch((e) => { ui.statusBanner.textContent = `Erro: ${e.message}`; });
});
ui.fileInput.addEventListener('change', async (ev) => {
  const file = ev.target.files[0];
  if (!file) return;
  const text = (await file.text()).replace(/^\uFEFF/, '');
  state.tick = 0;
  loadSceneObject(file.name, JSON.parse(text));
  ui.fileLabel.textContent = file.name;
});
ui.modeSceneBtn.addEventListener('click', () => {
  state.mode = 'scene'; controls.enabled = false;
  ui.modeSceneBtn.classList.add('active'); ui.modeOrbitBtn.classList.remove('active');
  applyFrame();
});
ui.modeOrbitBtn.addEventListener('click', () => {
  state.mode = 'orbit'; controls.enabled = true;
  ui.modeOrbitBtn.classList.add('active'); ui.modeSceneBtn.classList.remove('active');
  applyFrame();
});
ui.aspectSelect.addEventListener('change', () => { applyAspectLayout(); applyFrame(); });
ui.toggleLetterbox.addEventListener('click', () => { state.showLetterbox = !state.showLetterbox; ui.toggleLetterbox.classList.toggle('active', state.showLetterbox); applyFrame(); });
ui.toggleGuides.addEventListener('click', () => { state.showGuides = !state.showGuides; ui.toggleGuides.classList.toggle('active', state.showGuides); applyFrame(); });
ui.togglePath.addEventListener('click', () => { state.showPath = !state.showPath; ui.togglePath.classList.toggle('active', state.showPath); applyFrame(); });
ui.toggleFrustum.addEventListener('click', () => { state.showFrustum = !state.showFrustum; ui.toggleFrustum.classList.toggle('active', state.showFrustum); applyFrame(); });
ui.toggleLook.addEventListener('click', () => { state.showLook = !state.showLook; ui.toggleLook.classList.toggle('active', state.showLook); applyFrame(); });
ui.groupSlider.addEventListener('input', () => {
  state.groupCount = Number(ui.groupSlider.value);
  ui.groupLabel.textContent = String(state.groupCount);
  applyFrame();
});
ui.playBtn.addEventListener('click', () => { state.playing = !state.playing; updatePlayButton(); });
ui.stepBackBtn.addEventListener('click', () => { state.playing = false; updatePlayButton(); state.tick = Math.max(0, Math.floor(state.tick) - 1); applyFrame(); });
ui.stepFwdBtn.addEventListener('click', () => { if (!state.scene) return; state.playing = false; updatePlayButton(); state.tick = Math.min(state.scene.duration, Math.floor(state.tick) + 1); applyFrame(); });
ui.prevCutBtn.addEventListener('click', () => {
  if (!state.scene) return;
  const cuts = state.scene.camera.filter((k) => k.cut || k.t === 0).map((k) => k.t);
  const prev = cuts.reverse().find((t) => t < state.tick - 0.1);
  state.tick = prev !== undefined ? prev : 0;
  applyFrame();
});
ui.nextCutBtn.addEventListener('click', () => {
  if (!state.scene) return;
  const cuts = state.scene.camera.filter((k) => k.cut).map((k) => k.t);
  const next = cuts.find((t) => t > state.tick + 0.1);
  if (next !== undefined) state.tick = next;
  applyFrame();
});
ui.speedSelect.addEventListener('change', () => { state.speed = Number(ui.speedSelect.value); });
ui.loopBtn.addEventListener('click', () => { state.loop = !state.loop; ui.loopBtn.classList.toggle('active', state.loop); });
ui.scrubber.addEventListener('input', () => { state.tick = Number(ui.scrubber.value); applyFrame(); });

window.addEventListener('keydown', (e) => {
  if (e.target.tagName === 'INPUT' || e.target.tagName === 'SELECT') return;
  if (e.code === 'Space') { e.preventDefault(); state.playing = !state.playing; updatePlayButton(); }
  else if (e.code === 'ArrowLeft') { state.playing = false; updatePlayButton(); state.tick = Math.max(0, state.tick - (e.shiftKey ? 5 : 1)); applyFrame(); }
  else if (e.code === 'ArrowRight' && state.scene) { state.playing = false; updatePlayButton(); state.tick = Math.min(state.scene.duration, state.tick + (e.shiftKey ? 5 : 1)); applyFrame(); }
  else if (e.code === 'KeyR') { ui.reloadBtn.click(); }
  else if (e.code === 'KeyC') { (state.mode === 'scene' ? ui.modeOrbitBtn : ui.modeSceneBtn).click(); }
});
window.addEventListener('resize', () => { applyAspectLayout(); applyFrame(); });

let lastNow = performance.now();
function animate(now) {
  requestAnimationFrame(animate);
  const dt = Math.min(0.1, (now - lastNow) / 1000);
  lastNow = now;
  if (state.playing && state.scene) {
    state.tick += dt * TPS * state.speed;
    if (state.tick >= state.scene.duration) {
      if (state.loop) state.tick = 0;
      else { state.tick = state.scene.duration; state.playing = false; updatePlayButton(); }
    }
    applyFrame();
  }
  if (state.mode === 'orbit') controls.update();
  renderer.render(world, state.mode === 'scene' ? sceneCam : orbitCam);
}

init();
requestAnimationFrame(animate);
