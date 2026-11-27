/**
 * GBKStadium - model 3D Stadion Utama Gelora Bung Karno dengan Three.js.
 *
 * Dibuat mendekati ciri khas GBK pascarenovasi 2018 (berdasarkan foto referensi):
 *  - mangkuk oval dua tingkat tribun mengelilingi lintasan atletik merah,
 *  - kursi tunggal bermotif "pixel" merah-putih,
 *  - atap cincin "temu gelang" dari rangka baja putih dengan barisan lampu sorot di tepi dalam
 *    dan tiang-tiang bendera di atasnya,
 *  - panel kerawang putih di celah antara tribun atas dan atap,
 *  - layar raksasa di ujung utara & selatan, ruang kaca VIP/VVIP di sisi barat,
 *  - pagar kaca di tepi lapangan, papan LED, fasad berlampu merah-putih,
 *  - kawasan hijau GBK dan gedung-gedung SCBD di sisi selatan.
 * Ukuran dan detail tetap merupakan pendekatan, bukan replika arsitektur resmi.
 */
import * as THREE from 'three';
import { OrbitControls } from 'three/addons/controls/OrbitControls.js';
import { mergeGeometries } from 'three/addons/utils/BufferGeometryUtils.js';
import { GEO, SEGMENTS, ZONE_RULES, ellipsePoint, ovalNormal, sectionCenterAngle, classifyPoint, cornerBoundaryAngle, zLimitAngle } from './stadium-layout.js';

const VIEWS = {
    isometric: { pos: [235, 175, 235], target: [0, 6, 0] },
    aerial:    { pos: [0, 470, 1],     target: [0, 0, 0] },
    sideline:  { pos: [-102, 36, 0],   target: [30, 2, 0] },
    goal:      { pos: [0, 37, 122],    target: [0, 2, -12] }
};

const GBK_RED = new THREE.Color(0xa80a22);
const GBK_WHITE = new THREE.Color(0xf1f2f6);
const GBK_GREY = new THREE.Color(0xb9bfca);

const easeInOutCubic = t => (t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2);
const hash = n => { const s = Math.sin(n * 127.1 + 311.7) * 43758.5453; return s - Math.floor(s); };

function canvasTexture(w, h, draw, { repeatU = 1, srgb = true } = {}) {
    const c = document.createElement('canvas');
    c.width = w; c.height = h;
    draw(c.getContext('2d'), w, h);
    const t = new THREE.CanvasTexture(c);
    if (srgb) t.colorSpace = THREE.SRGBColorSpace;
    t.wrapS = THREE.RepeatWrapping;
    t.repeat.set(repeatU, 1);
    t.anisotropy = 4;
    return t;
}

export class GBKStadium {
    constructor(container, opts = {}) {
        this.container = container;
        this.sections = new Map((opts.sections || []).map(s => [s.code, s]));
        this.eventType = opts.eventType || 'FOOTBALL';
        this.stagePosition = opts.stagePosition || null;
        this.onSelect = opts.onSelect || (() => {});
        this.onHover = opts.onHover || (() => {});
        this.pickables = [];
        this.materials = new Map();   // pijakan tribun per kategori
        this.seatMeshes = new Map();  // kode -> { mesh, real, cat, mode }
        this.categoryColors = false;
        this.selected = null;
        this.hovered = null;
        this.tween = null;
        this.clock = new THREE.Clock();

        this.#initRenderer();
        this.#buildEnvironment();
        this.#buildField();
        this.#buildStands();
        this.#buildRoof();
        this.#buildFacade();
        this.#buildScreens();
        this.#buildLights();
        if (this.eventType === 'CONCERT') this.#buildStage(this.stagePosition || 'NORTH');
        this.#bindEvents();
        this.#refreshMaterials();
        this.setView('isometric', false);
        this.renderer.setAnimationLoop(() => this.#tick());
    }

    /* ================================================================ setup */
    #initRenderer() {
        const w = this.container.clientWidth || 800, h = this.container.clientHeight || 500;
        this.renderer = new THREE.WebGLRenderer({ antialias: true, powerPreference: 'high-performance' });
        this.renderer.setPixelRatio(Math.min(window.devicePixelRatio, 2));
        this.renderer.setSize(w, h);
        this.renderer.toneMapping = THREE.ACESFilmicToneMapping;
        this.renderer.toneMappingExposure = 1.1;
        this.container.appendChild(this.renderer.domElement);

        this.scene = new THREE.Scene();
        this.scene.background = new THREE.Color(0x060a16);
        this.scene.fog = new THREE.FogExp2(0x0a1022, 0.0009);

        this.camera = new THREE.PerspectiveCamera(45, w / h, 1, 3500);
        this.controls = new OrbitControls(this.camera, this.renderer.domElement);
        this.controls.enableDamping = true;
        this.controls.dampingFactor = 0.08;
        this.controls.minDistance = 30;
        this.controls.maxDistance = 720;
        this.controls.maxPolarAngle = Math.PI * 0.497;
        this.controls.autoRotateSpeed = 1.0;
        this.controls.addEventListener('start', () => { this.tween = null; });
    }

    /** Pita elips (indexed + UV) dari offset dA/hA ke dB/hB, opsional hanya rentang sudut a0..a1. */
    #band(dA, hA, dB, hB, { segs = 240, u = 1, a0 = 0, a1 = 360 } = {}) {
        const pos = [], uv = [], idx = [];
        for (let i = 0; i <= segs; i++) {
            const deg = a0 + (a1 - a0) * i / segs;
            const p = ellipsePoint(deg, dA), q = ellipsePoint(deg, dB);
            pos.push(p.x, hA, p.z, q.x, hB, q.z);
            uv.push(u * i / segs, 0, u * i / segs, 1);
            if (i < segs) { const k = i * 2; idx.push(k, k + 2, k + 1, k + 1, k + 2, k + 3); }
        }
        const g = new THREE.BufferGeometry();
        g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3));
        g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2));
        g.setIndex(idx);
        g.computeVertexNormals();
        return g;
    }

    /** Shape oval (bentuk lintasan) pada offset d, opsional dengan lubang pada offset dHole. */
    #ovalShape(d, dHole = null, n = 160) {
        const pts = i => { const p = ellipsePoint(360 * i / n, d); return new THREE.Vector2(p.x, -p.z); };
        const shape = new THREE.Shape(Array.from({ length: n }, (_, i) => pts(i)));
        if (dHole !== null) {
            const hole = new THREE.Path(Array.from({ length: n }, (_, i) => { const p = ellipsePoint(360 * (n - i) / n, dHole); return new THREE.Vector2(p.x, -p.z); }));
            shape.holes.push(hole);
        }
        return shape;
    }

    #flatOval(d, color, y, dHole = null, roughness = 0.9) {
        const m = new THREE.Mesh(new THREE.ShapeGeometry(this.#ovalShape(d, dHole)), new THREE.MeshStandardMaterial({ color, roughness }));
        m.rotation.x = -Math.PI / 2; m.position.y = y;
        this.scene.add(m);
        return m;
    }

    #buildEnvironment() {
        // langit
        const starGeo = new THREE.BufferGeometry();
        const pts = [];
        for (let i = 0; i < 1400; i++) {
            const u = Math.random() * Math.PI * 2, v = Math.random() * 0.45 * Math.PI, r = 1600;
            pts.push(r * Math.cos(u) * Math.cos(v), 120 + r * Math.sin(v), r * Math.sin(u) * Math.cos(v));
        }
        starGeo.setAttribute('position', new THREE.Float32BufferAttribute(pts, 3));
        this.scene.add(new THREE.Points(starGeo, new THREE.PointsMaterial({ color: 0xbcd4ff, size: 2, sizeAttenuation: false, fog: false })));

        // tanah: kota gelap, taman hijau GBK, plaza beton sekeliling stadion
        const flat = (geo, color, y, sx = 1, sz = 1) => {
            const m = new THREE.Mesh(geo, new THREE.MeshStandardMaterial({ color, roughness: 1 }));
            m.rotation.x = -Math.PI / 2; m.position.y = y; m.scale.set(sx, sz, 1);
            this.scene.add(m);
        };
        flat(new THREE.CircleGeometry(2200, 64), 0x070b14, -0.1);
        this.#flatOval(260, 0x0f2416, -0.06);            // kawasan hijau GBK
        this.#flatOval(95, 0x3a4050, -0.03);             // plaza beton sekeliling stadion
        this.#flatOval(140, 0x5b6272, -0.02, 128);       // jalan lingkar

        // pepohonan kawasan GBK (hutan kota)
        const trees = 460;
        const trunkGeo = new THREE.CylinderGeometry(0.4, 0.6, 5, 5); trunkGeo.translate(0, 2.5, 0);
        const crownGeo = new THREE.IcosahedronGeometry(4.2, 0); crownGeo.translate(0, 7.5, 0);
        const trunks = new THREE.InstancedMesh(trunkGeo, new THREE.MeshStandardMaterial({ color: 0x2b2118 }), trees);
        const crowns = new THREE.InstancedMesh(crownGeo, new THREE.MeshStandardMaterial({ color: 0x1d4a2a, roughness: 1, flatShading: true }), trees);
        const m = new THREE.Matrix4(), q = new THREE.Quaternion(), up = new THREE.Vector3(0, 1, 0), c = new THREE.Color();
        let placed = 0;
        for (let i = 0; placed < trees && i < trees * 3; i++) {
            const deg = Math.random() * 360;
            if ([0, 90, 180, 270].some(a => Math.abs(((deg - a + 540) % 360) - 180) < 5)) continue; // jalan masuk
            const dd = 100 + Math.random() * 150;
            if (Math.abs(dd - 134) < 9) continue;                                   // jalan lingkar
            const { x, z } = ellipsePoint(deg, dd);
            const s = 0.7 + Math.random() * 0.7;
            q.setFromAxisAngle(up, Math.random() * Math.PI);
            m.compose(new THREE.Vector3(x, 0, z), q, new THREE.Vector3(s, s, s));
            trunks.setMatrixAt(placed, m);
            crowns.setMatrixAt(placed, m);
            crowns.setColorAt(placed, c.setHSL(0.36 + Math.random() * 0.05, 0.45, 0.14 + Math.random() * 0.08));
            placed++;
        }
        trunks.count = crowns.count = placed;
        this.scene.add(trunks, crowns);

        // gedung: kota rendah di sekeliling + gugus pencakar langit SCBD/Sudirman di selatan
        const windows = canvasTexture(64, 128, (g, w, h) => {
            g.fillStyle = '#000'; g.fillRect(0, 0, w, h);
            for (let y = 4; y < h; y += 8) for (let x = 3; x < w; x += 8) {
                if (Math.random() < 0.45) { g.fillStyle = Math.random() < 0.7 ? '#ffd9a0' : '#cfe3ff'; g.fillRect(x, y, 4, 4); }
            }
        });
        windows.wrapT = THREE.RepeatWrapping;
        const box = new THREE.BoxGeometry(1, 1, 1); box.translate(0, 0.5, 0);
        const buildings = [];
        for (let i = 0; i < 150; i++) {
            const a = Math.random() * Math.PI * 2, r = 470 + Math.random() * 520;
            buildings.push([Math.cos(a) * r, Math.sin(a) * r, 20 + Math.random() * 60, 18 + Math.random() * 30]);
        }
        for (let i = 0; i < 46; i++) {      // SCBD: selatan (+Z), sedikit ke timur
            buildings.push([40 + (Math.random() - 0.3) * 380, 470 + Math.random() * 260, 90 + Math.pow(Math.random(), 1.5) * 200, 22 + Math.random() * 22]);
        }
        const cityMat = new THREE.MeshStandardMaterial({ color: 0x0c1224, roughness: 0.6, metalness: 0.3, emissive: 0xffffff, emissiveMap: windows, emissiveIntensity: 0.55 });
        const city = new THREE.InstancedMesh(box, cityMat, buildings.length);
        buildings.forEach(([x, z, h, s], i) => {
            q.setFromAxisAngle(up, Math.random() * 0.6);
            m.compose(new THREE.Vector3(x, 0, z), q, new THREE.Vector3(s, h, s * (0.7 + Math.random() * 0.6)));
            city.setMatrixAt(i, m);
        });
        this.scene.add(city);
    }

    #pitchTexture() {
        const ppm = 10, W = GEO.pitch.w, L = GEO.pitch.l, pad = 4;
        return {
            tex: canvasTexture((W + pad * 2) * ppm, (L + pad * 2) * ppm, (g, cw, ch) => {
                const stripes = 18;
                for (let i = 0; i < stripes; i++) {
                    g.fillStyle = i % 2 ? '#3a9a46' : '#2f873c';
                    g.fillRect(0, (i * ch) / stripes, cw, ch / stripes + 1);
                }
                g.strokeStyle = 'rgba(255,255,255,0.95)'; g.fillStyle = '#fff'; g.lineWidth = 2.4;
                const X = v => (v + pad) * ppm, Y = v => (v + pad) * ppm;
                g.strokeRect(X(0), Y(0), W * ppm, L * ppm);
                g.beginPath(); g.moveTo(X(0), Y(L / 2)); g.lineTo(X(W), Y(L / 2)); g.stroke();
                g.beginPath(); g.arc(X(W / 2), Y(L / 2), 9.15 * ppm, 0, Math.PI * 2); g.stroke();
                g.beginPath(); g.arc(X(W / 2), Y(L / 2), 3, 0, Math.PI * 2); g.fill();
                [[0, 1], [L, -1]].forEach(([y0, dir]) => {
                    const pb = 40.32, pd = 16.5, gb = 18.32, gd = 5.5;
                    g.strokeRect(X((W - pb) / 2), dir > 0 ? Y(y0) : Y(y0 - pd), pb * ppm, pd * ppm);
                    g.strokeRect(X((W - gb) / 2), dir > 0 ? Y(y0) : Y(y0 - gd), gb * ppm, gd * ppm);
                    g.beginPath(); g.arc(X(W / 2), Y(y0 + dir * 11), 3, 0, Math.PI * 2); g.fill();
                    g.beginPath();
                    g.arc(X(W / 2), Y(y0 + dir * 11), 9.15 * ppm, dir > 0 ? 0.2 * Math.PI : 1.2 * Math.PI, dir > 0 ? 0.8 * Math.PI : 1.8 * Math.PI);
                    g.stroke();
                });
            }),
            w: W + pad * 2, l: L + pad * 2
        };
    }

    #buildField() {
        // lintasan atletik 400 m (8 lajur, merah) mengikuti bentuk oval GBK + area aman
        const T = GEO.track;
        this.#flatOval(0, 0x9c3a29, 0.01);                       // area aman sampai tepi tribun
        this.#flatOval(T.outerD, 0xb4442e, 0.02);                 // lintasan
        const laneMat = new THREE.LineBasicMaterial({ color: 0xffffff, transparent: true, opacity: 0.5 });
        for (let i = 0; i <= T.lanes; i++) {
            const d = T.innerD + i * T.laneWidth;
            const p = Array.from({ length: 241 }, (_, k) => { const q = ellipsePoint(360 * k / 240, d); return new THREE.Vector3(q.x, 0.05, q.z); });
            this.scene.add(new THREE.Line(new THREE.BufferGeometry().setFromPoints(p), laneMat));
        }
        this.#flatOval(T.innerD, 0x2a7a35, 0.06, null, 0.95);    // area dalam (rumput & D-area)

        const { tex, w, l } = this.#pitchTexture();
        const pitch = new THREE.Mesh(new THREE.PlaneGeometry(w, l),
            new THREE.MeshStandardMaterial({ map: tex, emissiveMap: tex, emissive: 0xffffff, emissiveIntensity: 0.22, roughness: 0.9 }));
        pitch.rotation.x = -Math.PI / 2; pitch.position.y = 0.1;
        this.scene.add(pitch);

        // papan iklan LED di sekeliling lapangan
        this.adTex = canvasTexture(1024, 64, (g, cw, ch) => {
            const grd = g.createLinearGradient(0, 0, cw, 0);
            grd.addColorStop(0, '#0b3fb8'); grd.addColorStop(0.5, '#1f7bff'); grd.addColorStop(1, '#0b3fb8');
            g.fillStyle = grd; g.fillRect(0, 0, cw, ch);
            g.fillStyle = '#fff'; g.font = 'bold 34px Arial'; g.textBaseline = 'middle';
            for (let x = 10; x < cw; x += 512) g.fillText('GBK ARENA EXPERIENCE  •  JAKARTA', x, ch / 2 + 2);
        }, { repeatU: 6 });
        const adMat = new THREE.MeshBasicMaterial({ map: this.adTex, side: THREE.DoubleSide, toneMapped: false });
        const hw = GEO.pitch.w / 2 + 5, hl = GEO.pitch.l / 2 + 4.5;
        [[0, -hl, 0, GEO.pitch.w + 6], [0, hl, Math.PI, GEO.pitch.w + 6], [hw, 0, -Math.PI / 2, GEO.pitch.l * 0.8], [-hw, 0, Math.PI / 2, GEO.pitch.l * 0.8]]
            .forEach(([x, z, ry, len]) => {
                if (this.eventType === 'CONCERT' && x === 0) return;
                const b = new THREE.Mesh(new THREE.PlaneGeometry(len, 0.95), adMat);
                b.position.set(x, 0.55, z); b.rotation.y = ry + Math.PI;   // menghadap penonton di tribun
                this.scene.add(b);
            });

        if (this.eventType !== 'CONCERT') {
            // gawang
            const mat = new THREE.MeshStandardMaterial({ color: 0xffffff, emissive: 0xffffff, emissiveIntensity: 0.5 });
            [-1, 1].forEach(dir => {
                const goal = new THREE.Group();
                const post = new THREE.CylinderGeometry(0.12, 0.12, 2.44, 8);
                [-3.66, 3.66].forEach(x => { const p = new THREE.Mesh(post, mat); p.position.set(x, 1.22, 0); goal.add(p); });
                const bar = new THREE.Mesh(new THREE.CylinderGeometry(0.12, 0.12, 7.32, 8), mat);
                bar.rotation.z = Math.PI / 2; bar.position.y = 2.44; goal.add(bar);
                const net = new THREE.Mesh(new THREE.BoxGeometry(7.32, 2.44, 2), new THREE.MeshBasicMaterial({ color: 0xffffff, wireframe: true, transparent: true, opacity: 0.25 }));
                net.position.set(0, 1.22, dir); goal.add(net);
                goal.position.z = dir * GEO.pitch.l / 2;
                this.scene.add(goal);
            });
            // bangku cadangan (dugout) beratap kaca di sisi barat
            const dug = new THREE.CylinderGeometry(1.6, 1.6, 9, 16, 1, true, 0, Math.PI);
            dug.rotateZ(Math.PI / 2); dug.rotateY(Math.PI / 2);
            const dugMat = new THREE.MeshStandardMaterial({ color: 0xdfe8f5, transparent: true, opacity: 0.45, side: THREE.DoubleSide });
            [-9, 9].forEach(z => { const d = new THREE.Mesh(dug, dugMat); d.position.set(-GEO.pitch.w / 2 - 7, 0, z); d.rotation.y = Math.PI / 2; this.scene.add(d); });
        }
    }

    /* ============================================================ tribun */
    #stepGeometry(a0, a1, tier, color) {
        const { d0, d1, h0, h1, rows } = tier;
        const steps = Math.max(2, Math.ceil((a1 - a0) / 2));
        const pos = [], col = [];
        const tread = new THREE.Color(0x8c93a3).lerp(new THREE.Color(color), 0.06);
        const riser = tread.clone().multiplyScalar(0.62);
        const quad = (p1, p2, p3, p4, c) => {
            pos.push(...p1, ...p2, ...p3, ...p1, ...p3, ...p4);
            for (let i = 0; i < 6; i++) col.push(c.r, c.g, c.b);
        };
        const P = (a, d, h) => { const e = ellipsePoint(a, d); return [e.x, h, e.z]; };
        for (let r = 0; r < rows; r++) {
            const da = d0 + (d1 - d0) * r / rows, db = d0 + (d1 - d0) * (r + 1) / rows;
            const ha = h0 + (h1 - h0) * r / rows, hb = h0 + (h1 - h0) * (r + 1) / rows;
            for (let s = 0; s < steps; s++) {
                const t0 = a0 + (a1 - a0) * s / steps, t1 = a0 + (a1 - a0) * (s + 1) / steps;
                quad(P(t0, da, ha), P(t1, da, ha), P(t1, db, ha), P(t0, db, ha), tread);
                quad(P(t0, db, ha), P(t1, db, ha), P(t1, db, hb), P(t0, db, hb), riser);
            }
        }
        const g = new THREE.BufferGeometry();
        g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3));
        g.setAttribute('color', new THREE.Float32BufferAttribute(col, 3));
        g.computeVertexNormals();
        return g;
    }

    #buildStands() {
        const L = GEO.lower, U = GEO.upper;
        const concrete = new THREE.MeshStandardMaterial({ color: 0x6c7384, roughness: 0.95, side: THREE.DoubleSide });
        const white = new THREE.MeshStandardMaterial({ color: 0xe9ecf2, roughness: 0.6, side: THREE.DoubleSide });
        const add = (geo, mat) => { const m = new THREE.Mesh(geo, mat); this.scene.add(m); return m; };

        // dinding tepi lapangan putih + pagar kaca
        add(this.#band(L.d0, 0, L.d0, L.h0), white);
        add(this.#band(L.d0 - 0.15, L.h0, L.d0 - 0.15, L.h0 + 1.1),
            new THREE.MeshStandardMaterial({ color: 0xcfe2f5, transparent: true, opacity: 0.25, side: THREE.DoubleSide, depthWrite: false }));
        // beton di bawah tribun & concourse
        // beton di bawah tribun juga bisa diklik, agar klik di celah tangga tetap terdeteksi
        this.pickables.push(add(this.#band(L.d0, L.h0 - 0.3, L.d1, L.h1 - 0.3), concrete));
        add(this.#band(L.d1, L.h1, U.d0, L.h1), concrete);
        this.pickables.push(add(this.#band(U.d0, U.h0 - 0.3, U.d1, U.h1 - 0.3), concrete));
        add(this.#band(U.d1, U.h1, U.d1, U.h1 + 2.6), white);                 // dinding belakang tribun atas
        add(this.#band(U.d1, U.h1 + 2.6, GEO.facade.d, U.h1 + 2.6), concrete); // concourse atas

        // fascia putih di antara tribun bawah & atas + pita LED
        add(this.#band(U.d0, L.h1, U.d0, U.h0), white);
        this.ledMat = new THREE.MeshBasicMaterial({ color: 0xff2a3a, side: THREE.DoubleSide, toneMapped: false });
        add(this.#band(U.d0 - 0.05, U.h0 - 1.7, U.d0 - 0.05, U.h0 - 1.0), this.ledMat);
        // ruang kaca VIP/VVIP di tengah tribun barat
        add(this.#band(U.d0 - 0.4, L.h1 + 0.4, U.d0 - 0.4, U.h0 - 1.9, { a0: 160, a1: 200, segs: 40 }),
            new THREE.MeshStandardMaterial({ color: 0x9ec4ea, emissive: 0xffd7a0, emissiveIntensity: 0.55, transparent: true, opacity: 0.9, side: THREE.DoubleSide }));

        // pijakan tribun (target klik). Kategori TIDAK melekat pada segmen: setiap kursi dan setiap titik klik
        // diklasifikasikan secara geografis lewat classifyPoint() (aturan yang sama dengan Java).
        const seatData = new Map([...this.sections.keys()].map(code => [code, { matrices: [], real: [] }]));
        const treadMat = new THREE.MeshStandardMaterial({ vertexColors: true, roughness: 0.95, side: THREE.DoubleSide });
        SEGMENTS.forEach(seg => {
            const tier = seg.tier === 'lower' ? L : U;
            const mesh = new THREE.Mesh(this.#stepGeometry(seg.a0, seg.a1, tier, '#8c93a3'), treadMat);
            mesh.userData.tier = seg.tier;
            this.scene.add(mesh);
            this.pickables.push(mesh);
            this.#collectSeats(seg, tier, seatData);
        });

        // kursi: satu InstancedMesh per kategori, warna merah-putih per kursi
        const seatGeo = GBKStadium.#seatGeometry();
        this.seatCount = 0;
        seatData.forEach(({ matrices, real }, code) => {
            if (!matrices.length) return;
            const mat = new THREE.MeshStandardMaterial({ color: 0xffffff, roughness: 0.5, metalness: 0.05, emissive: 0xffffff, emissiveIntensity: 0.04 });
            const mesh = new THREE.InstancedMesh(seatGeo, mat, matrices.length);
            const realArr = new Float32Array(matrices.length * 3), catArr = new Float32Array(matrices.length * 3);
            const cat = new THREE.Color(this.sections.get(code)?.color || '#888888');
            matrices.forEach((m, i) => {
                mesh.setMatrixAt(i, m);
                real[i].toArray(realArr, i * 3);
                // warna kategori dengan sedikit variasi agar kursi tetap terbaca
                cat.clone().multiplyScalar(0.88 + hash(i) * 0.12).toArray(catArr, i * 3);
            });
            mesh.instanceColor = new THREE.InstancedBufferAttribute(realArr.slice(), 3);
            mesh.instanceMatrix.needsUpdate = true;
            this.scene.add(mesh);
            this.seatMeshes.set(code, { mesh, real: realArr, cat: catArr, mode: 'real' });
            this.seatCount += matrices.length;
        });
    }

    /** Kursi tunggal GBK: dudukan + sandaran tinggi (menghadap +Z lokal). */
    static #seatGeometry() {
        const pan = new THREE.BoxGeometry(0.78, 0.1, 0.55); pan.translate(0, 0.46, 0.04);
        const back = new THREE.BoxGeometry(0.78, 0.66, 0.08); back.rotateX(-0.14); back.translate(0, 0.84, -0.24);
        return mergeGeometries([pan, back]);
    }

    /** Pola "pixel" merah-putih khas kursi GBK. */
    #seatColor(upper, r, rows, deg) {
        const f = (r + 0.5) / rows;
        const w = Math.sin(deg * Math.PI / 180 * (upper ? 4 : 3) + (upper ? 1.7 : 0.4));
        const w2 = Math.sin(deg * Math.PI / 180 * 7 + 2.1);
        const lo = upper ? 0.0 : 0.2 + 0.08 * w;
        const hi = upper ? 0.42 + 0.2 * w + 0.08 * w2 : 0.66 + 0.18 * w;
        const bx = Math.floor(deg * 0.7), by = Math.floor(r / 2);
        const jitter = (hash(bx * 31 + by * 17 + (upper ? 7 : 0)) - 0.5) * 0.28;
        if (f > lo + jitter * 0.4 && f < hi + jitter) return GBK_RED;
        return hash(bx * 13 + r * 5 + 3) > 0.82 ? GBK_GREY : GBK_WHITE;
    }

    /** Hitung kursi tiap baris pada satu segmen, lalu kelompokkan per kategori hasil classifyPoint(). */
    #collectSeats(seg, tier, byCode) {
        const { d0, d1, h0, h1, rows } = tier;
        const upper = seg.tier === 'upper';
        const spacing = 0.98;
        const dummy = new THREE.Object3D();
        for (let r = 0; r < rows; r++) {
            const da = d0 + (d1 - d0) * r / rows, db = d0 + (d1 - d0) * (r + 1) / rows;
            const ha = h0 + (h1 - h0) * r / rows;
            const d = da + (db - da) * 0.55;
            let len = 0, prev = ellipsePoint(seg.a0, d);
            for (let k = 1; k <= 8; k++) {
                const p = ellipsePoint(seg.a0 + (seg.a1 - seg.a0) * k / 8, d);
                len += Math.hypot(p.x - prev.x, p.z - prev.z); prev = p;
            }
            const n = Math.max(1, Math.floor(len / spacing));
            for (let i = 0; i < n; i++) {
                const deg = seg.a0 + (seg.a1 - seg.a0) * (i + 0.5) / n;
                const p = ellipsePoint(deg, d);
                dummy.position.set(p.x, ha, p.z);
                const nrm = ovalNormal(deg, d);                 // kursi menghadap ke dalam (ke lapangan)
                dummy.rotation.set(0, Math.atan2(-nrm.x, -nrm.z), 0);
                dummy.updateMatrix();
                const code = classifyPoint(p.x, ha, p.z);
                const out = byCode.get(code);
                if (!out) continue;
                out.matrices.push(dummy.matrix.clone());
                out.real.push(code === 'VVIP' ? GBK_RED : this.#seatColor(upper, r, rows, deg));
            }
        }
    }

    /* ============================================================== atap */
    #buildRoof() {
        const R = GEO.roof;
        this.roofGroup = new THREE.Group();
        const g = this.roofGroup;
        const hAt = d => R.hIn + (R.hOut - R.hIn) * (d - R.dIn) / (R.dOut - R.dIn);

        // penutup atap putih (semi transparan agar tribun tetap terlihat)
        g.add(new THREE.Mesh(this.#band(R.dIn, R.hIn, R.dOut, R.hOut, { segs: 300 }),
            new THREE.MeshStandardMaterial({ color: 0xf3f5f9, roughness: 0.55, metalness: 0.2, transparent: true, opacity: 0.6, side: THREE.DoubleSide, depthWrite: false })));

        // rangka baja ruang (space frame) di bawah atap
        const lines = [];
        const N = 200, depth = 3.2;
        const ringsD = [0, 0.2, 0.4, 0.6, 0.8, 1].map(f => R.dIn + (R.dOut - R.dIn) * f);
        for (let i = 0; i < N; i++) {
            const a = 360 * i / N, b = 360 * (i + 1) / N;
            for (let k = 0; k < ringsD.length; k++) {
                const d = ringsD[k], h = hAt(d);
                const p = ellipsePoint(a, d), q = ellipsePoint(b, d);
                lines.push(p.x, h - depth, p.z, q.x, h - depth, q.z);          // chord bawah
                if (k < ringsD.length - 1) {                                    // radial + diagonal
                    const d2 = ringsD[k + 1], p2 = ellipsePoint(a, d2), q2 = ellipsePoint(b, d2);
                    lines.push(p.x, h - depth, p.z, p2.x, hAt(d2) - depth, p2.z);
                    lines.push(p.x, h - depth, p.z, q2.x, hAt(d2) - 0.2, q2.z);
                }
                lines.push(p.x, h - depth, p.z, p.x, h - 0.2, p.z);            // vertikal
            }
        }
        const lg = new THREE.BufferGeometry();
        lg.setAttribute('position', new THREE.Float32BufferAttribute(lines, 3));
        g.add(new THREE.LineSegments(lg, new THREE.LineBasicMaterial({ color: 0xe6ebf3, transparent: true, opacity: 0.55 })));

        // balok tepi dalam berlapis kisi putih
        const lattice = canvasTexture(128, 64, (c, w, h) => {
            c.clearRect(0, 0, w, h);
            c.strokeStyle = '#fff'; c.lineWidth = 6;
            c.strokeRect(3, 3, w - 6, h - 6);
            c.beginPath(); c.moveTo(0, h); c.lineTo(w / 2, 0); c.lineTo(w, h); c.stroke();
        }, { repeatU: 220 });
        g.add(new THREE.Mesh(this.#band(R.dIn, R.hIn - depth - 0.6, R.dIn, R.hIn + 0.3, { segs: 300, u: 220 }),
            new THREE.MeshStandardMaterial({ map: lattice, transparent: true, alphaTest: 0.4, side: THREE.DoubleSide, color: 0xffffff, emissive: 0x30343c })));

        // dua barisan lampu sorot LED menyala di tepi dalam (ciri GBK malam hari)
        const lampMat = new THREE.MeshBasicMaterial({ color: 0xffffff, side: THREE.DoubleSide, toneMapped: false });
        g.add(new THREE.Mesh(this.#band(R.dIn + 0.6, R.hIn - depth - 0.2, R.dIn + 0.6, R.hIn - depth + 0.45, { segs: 300 }), lampMat));
        g.add(new THREE.Mesh(this.#band(R.dIn + 4.5, hAt(R.dIn + 4.5) - depth - 0.1, R.dIn + 4.5, hAt(R.dIn + 4.5) - depth + 0.4, { segs: 300 }), lampMat));
        // halo lampu
        const glow = new THREE.MeshBasicMaterial({ color: 0xfff6dd, transparent: true, opacity: 0.18, side: THREE.DoubleSide, depthWrite: false, toneMapped: false });
        g.add(new THREE.Mesh(this.#band(R.dIn + 0.4, R.hIn - depth - 1.4, R.dIn + 0.4, R.hIn - depth + 1.4, { segs: 300 }), glow));

        // tiang-tiang bendera merah-putih di atas atap
        const masts = 80;
        const mastMesh = new THREE.InstancedMesh(new THREE.CylinderGeometry(0.1, 0.14, 8, 5).translate(0, 4, 0), new THREE.MeshStandardMaterial({ color: 0xe9edf3 }), masts);
        const flagTex = canvasTexture(32, 32, (c, w, h) => { c.fillStyle = '#d0102e'; c.fillRect(0, 0, w, h / 2); c.fillStyle = '#fff'; c.fillRect(0, h / 2, w, h / 2); });
        const flagGeo = new THREE.PlaneGeometry(1.6, 1.07); flagGeo.translate(0.8, 7.3, 0);
        const flags = new THREE.InstancedMesh(flagGeo, new THREE.MeshBasicMaterial({ map: flagTex, side: THREE.DoubleSide }), masts);
        const m = new THREE.Matrix4(), q = new THREE.Quaternion(), up = new THREE.Vector3(0, 1, 0);
        for (let i = 0; i < masts; i++) {
            const a = 360 * i / masts, d = R.dIn + 6, p = ellipsePoint(a, d);
            const nr = ovalNormal(a, d);
            q.setFromAxisAngle(up, Math.atan2(nr.x, nr.z) - Math.PI / 2);
            m.compose(new THREE.Vector3(p.x, hAt(d), p.z), q, new THREE.Vector3(1, 1, 1));
            mastMesh.setMatrixAt(i, m); flags.setMatrixAt(i, m);
        }
        g.add(mastMesh, flags);

        // panel kerawang putih di celah antara tribun atas dan atap
        const kerawang = canvasTexture(128, 128, (c, w, h) => {
            c.clearRect(0, 0, w, h);
            c.fillStyle = '#f4f6fa';
            for (let y = 0; y < 4; y++) for (let x = 0; x < 4; x++) {
                const cx = x * 32 + 16, cy = y * 32 + 16;
                c.beginPath(); c.moveTo(cx, cy - 14); c.lineTo(cx + 14, cy); c.lineTo(cx, cy + 14); c.lineTo(cx - 14, cy); c.closePath(); c.fill();
            }
            c.globalCompositeOperation = 'destination-out';
            for (let y = 0; y < 4; y++) for (let x = 0; x < 4; x++) { c.beginPath(); c.arc(x * 32 + 16, y * 32 + 16, 5, 0, Math.PI * 2); c.fill(); }
        }, { repeatU: 420 });
        const U = GEO.upper, kd = U.d1 + 0.6;
        this.scene.add(new THREE.Mesh(this.#band(kd, U.h1 + 2.6, kd, hAt(kd) - depth, { segs: 300, u: 420 }),
            new THREE.MeshStandardMaterial({ map: kerawang, transparent: true, alphaTest: 0.35, side: THREE.DoubleSide, emissive: 0x2a2f38 })));

        this.scene.add(g);
    }

    /* ============================================================ fasad */
    #buildFacade() {
        const F = GEO.facade, R = GEO.roof;
        const slots = (glow) => canvasTexture(128, 512, (c, w, h) => {
            c.fillStyle = glow ? '#000' : '#dde1e8'; c.fillRect(0, 0, w, h);
            for (let row = 0; row < 8; row++) {
                const y = 20 + row * 62;
                for (let col = 0; col < 3; col++) {
                    const x = 14 + col * 40;
                    c.fillStyle = glow ? (row >= 4 ? '#ff2438' : '#fff2dd') : '#2b3242';
                    c.fillRect(x, y, 20, 46);
                }
            }
        }, { repeatU: 95 });
        this.facadeMat = new THREE.MeshStandardMaterial({ map: slots(false), emissiveMap: slots(true), emissive: 0xffffff, emissiveIntensity: 0.85, roughness: 0.7, side: THREE.DoubleSide });
        this.scene.add(new THREE.Mesh(this.#band(F.d, 0, F.d, F.h, { segs: 300, u: 95 }), this.facadeMat));

        // kolom penopang atap: meruncing ke atas, berdiri di luar fasad, mengikuti oval
        const cols = 96;
        const colGeo = new THREE.CylinderGeometry(0.65, 1.25, 1, 8); colGeo.translate(0, 0.5, 0);
        const white = new THREE.MeshStandardMaterial({ color: 0xf0f2f6, roughness: 0.5 });
        const colMesh = new THREE.InstancedMesh(colGeo, white, cols);
        const m = new THREE.Matrix4(), q = new THREE.Quaternion(), yAxis = new THREE.Vector3(0, 1, 0);
        const hAt = d => R.hIn + (R.hOut - R.hIn) * (d - R.dIn) / (R.dOut - R.dIn);
        const colD = F.d + 1.8;
        for (let i = 0; i < cols; i++) {
            const p = ellipsePoint(360 * i / cols, colD);
            m.makeScale(1, hAt(colD) + 0.3, 1).setPosition(p.x, 0, p.z);
            colMesh.setMatrixAt(i, m);
        }
        this.scene.add(colMesh);

        // batang miring (strut) dari puncak kolom ke tengah rangka atap kantilever, + balok cincin di puncak kolom
        const strutGeo = new THREE.CylinderGeometry(0.35, 0.35, 1, 6); strutGeo.translate(0, 0.5, 0);
        const struts = new THREE.InstancedMesh(strutGeo, white, cols);
        const from = new THREE.Vector3(), to = new THREE.Vector3(), dir = new THREE.Vector3();
        const strutD = R.dIn + (R.dOut - R.dIn) * 0.45;
        for (let i = 0; i < cols; i++) {
            const a = 360 * i / cols, p0 = ellipsePoint(a, colD), p1 = ellipsePoint(a, strutD);
            from.set(p0.x, hAt(colD) - 9, p0.z);
            to.set(p1.x, hAt(strutD) - 3.2, p1.z);
            dir.subVectors(to, from);
            q.setFromUnitVectors(yAxis, dir.clone().normalize());
            m.compose(from, q, new THREE.Vector3(1, dir.length(), 1));
            struts.setMatrixAt(i, m);
        }
        this.scene.add(struts);
        this.scene.add(new THREE.Mesh(this.#band(colD, hAt(colD) - 1.2, colD, hAt(colD) + 0.3, { segs: 300 }),
            new THREE.MeshStandardMaterial({ color: 0xe6e9ef, side: THREE.DoubleSide })));
        // lis atap luar
        this.scene.add(new THREE.Mesh(this.#band(R.dOut, R.hOut - 2, R.dOut, R.hOut + 0.4, { segs: 300 }),
            new THREE.MeshStandardMaterial({ color: 0xf0f2f6, side: THREE.DoubleSide })));
    }

    /** Layar video raksasa di ujung utara & selatan (di bawah atap). */
    #buildScreens() {
        const U = GEO.upper;
        const tex = canvasTexture(1024, 300, (g, w, h) => {
            const grd = g.createLinearGradient(0, 0, w, h);
            grd.addColorStop(0, '#08163a'); grd.addColorStop(1, '#173f9c');
            g.fillStyle = grd; g.fillRect(0, 0, w, h);
            g.fillStyle = '#fff'; g.textAlign = 'center';
            g.font = 'bold 92px Arial'; g.fillText('GBK ARENA', w / 2, 130);
            g.font = '38px Arial'; g.fillStyle = '#9fd0ff';
            g.fillText(this.eventType === 'CONCERT' ? 'LIVE CONCERT · STADION UTAMA GBK' : 'MATCH DAY · STADION UTAMA GBK', w / 2, 210);
            g.fillStyle = '#d0102e'; g.fillRect(0, h - 18, w / 2, 18); g.fillStyle = '#fff'; g.fillRect(w / 2, h - 18, w / 2, 18);
        });
        tex.wrapS = THREE.ClampToEdgeWrapping; tex.repeat.set(1, 1);
        const screenMat = new THREE.MeshBasicMaterial({ map: tex, toneMapped: false });
        const frameMat = new THREE.MeshStandardMaterial({ color: 0x9aa1ae, roughness: 0.6 });
        [90, 270].forEach(a => {
            const p = ellipsePoint(a, U.d1 - 4);
            const grp = new THREE.Group();
            const frame = new THREE.Mesh(new THREE.BoxGeometry(34, 9.5, 1.2), frameMat);
            const screen = new THREE.Mesh(new THREE.PlaneGeometry(24, 8), screenMat);
            screen.position.z = 0.65;
            grp.add(frame, screen);
            grp.position.set(p.x, U.h1 + 4.8, p.z);
            grp.rotation.y = Math.atan2(-p.x, -p.z);
            this.scene.add(grp);
        });
    }

    #buildLights() {
        this.scene.add(new THREE.HemisphereLight(0x8aa6d8, 0x1a1c24, 1.25));
        const moon = new THREE.DirectionalLight(0xa8c2ff, 0.5);
        moon.position.set(-200, 300, 120);
        this.scene.add(moon);
        // lampu sorot dari tepi atap ke lapangan
        [0, 45, 90, 135, 180, 225, 270, 315].forEach(a => {
            const p = ellipsePoint(a, GEO.roof.dIn);
            const spot = new THREE.SpotLight(0xfff6e6, 2.6, 0, Math.PI / 4, 0.5, 0);
            spot.position.set(p.x, GEO.roof.hIn - 3, p.z);
            spot.target.position.set(p.x * -0.15, 0, p.z * -0.15);
            this.scene.add(spot, spot.target);
        });
        const fill = new THREE.PointLight(0xfff2df, 1.1, 0, 0);
        fill.position.set(0, 70, 0);
        this.scene.add(fill);
    }

    #buildStage(position) {
        const g = new THREE.Group();
        const deck = new THREE.MeshStandardMaterial({ color: 0x111111, roughness: 0.5, metalness: 0.4 });
        const screenMat = new THREE.MeshBasicMaterial({ color: 0x8e44ff, toneMapped: false });
        this.screenMat = screenMat;
        if (position === 'CENTER') {
            const platform = new THREE.Mesh(new THREE.BoxGeometry(22, 2.2, 22), deck);
            platform.position.y = 1.1; g.add(platform);
            [[-12, -12], [12, -12], [-12, 12], [12, 12]].forEach(([x, z]) => {
                const tower = new THREE.Mesh(new THREE.BoxGeometry(2, 22, 2), new THREE.MeshStandardMaterial({ color: 0x333a4a, metalness: 0.7 }));
                tower.position.set(x, 11, z); g.add(tower);
            });
            const cube = new THREE.Mesh(new THREE.BoxGeometry(12, 6, 12), screenMat);
            cube.position.y = 19; g.add(cube);
            const truss = new THREE.Mesh(new THREE.BoxGeometry(26, 0.8, 26), new THREE.MeshBasicMaterial({ color: 0x999999, wireframe: true }));
            truss.position.y = 22; g.add(truss);
        } else {
            const dir = position === 'SOUTH' ? 1 : -1;
            const zBase = dir * (GEO.pitch.l / 2 + 9);
            const platform = new THREE.Mesh(new THREE.BoxGeometry(46, 2.4, 16), deck);
            platform.position.set(0, 1.2, zBase); g.add(platform);
            const screen = new THREE.Mesh(new THREE.PlaneGeometry(40, 17), screenMat);
            screen.position.set(0, 12, zBase + dir * 8);
            screen.rotation.y = dir > 0 ? Math.PI : 0;
            g.add(screen);
            [-24, 24].forEach(x => {
                const side = new THREE.Mesh(new THREE.PlaneGeometry(8, 14), screenMat);
                side.position.set(x, 11, zBase + dir * 6); side.rotation.y = dir > 0 ? Math.PI : 0; g.add(side);
            });
            const roofTruss = new THREE.Mesh(new THREE.BoxGeometry(50, 1, 18), new THREE.MeshBasicMaterial({ color: 0x9aa0b0, wireframe: true }));
            roofTruss.position.set(0, 22, zBase); g.add(roofTruss);
            const catwalk = new THREE.Mesh(new THREE.BoxGeometry(5, 1.6, 34), deck);
            catwalk.position.set(0, 0.8, zBase - dir * 25); g.add(catwalk);
            const bStage = new THREE.Mesh(new THREE.CylinderGeometry(6, 6, 1.6, 32), deck);
            bStage.position.set(0, 0.8, zBase - dir * 43); g.add(bStage);
        }
        const floor = new THREE.Mesh(new THREE.PlaneGeometry(GEO.pitch.w, GEO.pitch.l), new THREE.MeshStandardMaterial({ color: 0x20232e, roughness: 1, transparent: true, opacity: 0.85 }));
        floor.rotation.x = -Math.PI / 2; floor.position.y = 0.15;
        this.scene.add(floor);
        this.stageLights = [];
        [0xff3fa4, 0x3d9bff, 0x8e44ff].forEach((c, i) => {
            const l = new THREE.SpotLight(c, 3, 0, Math.PI / 7, 0.4, 0);
            l.position.set(-18 + i * 18, 24, position === 'SOUTH' ? 60 : position === 'CENTER' ? 0 : -60);
            this.scene.add(l, l.target);
            this.stageLights.push(l);
        });
        this.scene.add(g);
    }

    /* ========================================================= interaksi */
    #bindEvents() {
        this.raycaster = new THREE.Raycaster();
        this.pointer = new THREE.Vector2();
        const el = this.renderer.domElement;
        let down = null;
        const pick = e => {
            const r = el.getBoundingClientRect();
            this.pointer.set(((e.clientX - r.left) / r.width) * 2 - 1, -((e.clientY - r.top) / r.height) * 2 + 1);
            this.raycaster.setFromCamera(this.pointer, this.camera);
            const hit = this.raycaster.intersectObjects(this.pickables, false)[0];
            if (!hit) return null;
            // klasifikasi geografis dari titik yang benar-benar diklik
            const code = classifyPoint(hit.point.x, hit.point.y, hit.point.z);
            this.lastPick = { code, x: +hit.point.x.toFixed(2), y: +hit.point.y.toFixed(2), z: +hit.point.z.toFixed(2) };
            return code;
        };
        el.addEventListener('pointermove', e => {
            if (e.pointerType !== 'mouse') return;
            const code = pick(e);
            if (code !== this.hovered) {
                this.hovered = code;
                el.style.cursor = code ? 'pointer' : '';
                this.#refreshMaterials();
                this.onHover(code, e);
            }
        });
        el.addEventListener('pointerleave', () => { this.hovered = null; this.#refreshMaterials(); this.onHover(null); });
        el.addEventListener('pointerdown', e => { down = { x: e.clientX, y: e.clientY, t: performance.now() }; });
        el.addEventListener('pointerup', e => {
            if (!down) return;
            const moved = Math.hypot(e.clientX - down.x, e.clientY - down.y);
            const quick = performance.now() - down.t < 600;
            down = null;
            if (moved < 8 && quick) { const code = pick(e); if (code) this.onSelect(code, this.lastPick); }
        });
        this.resizeObserver = new ResizeObserver(() => this.resize());
        this.resizeObserver.observe(this.container);
    }

    #refreshMaterials() {
        const grey = new THREE.Color(0x4a5060);
        this.materials.forEach((mat, code) => {
            const isSel = code === this.selected, isHover = code === this.hovered;
            mat.emissiveIntensity = isSel ? 0.25 : isHover ? 0.12 : 0;
        });
        this.seatMeshes.forEach((entry, code) => {
            const isSel = code === this.selected, isHover = code === this.hovered;
            const mode = this.categoryColors || isSel || isHover ? 'cat' : 'real';
            if (entry.mode !== mode) {
                entry.mesh.instanceColor.array.set(mode === 'cat' ? entry.cat : entry.real);
                entry.mesh.instanceColor.needsUpdate = true;
                entry.mode = mode;
            }
            const mat = entry.mesh.material;
            const dim = this.selected && !isSel && !isHover;
            mat.color.copy(dim ? grey : new THREE.Color(0xffffff));
            const base = new THREE.Color(this.sections.get(code)?.color || '#888888');
            if (isSel || isHover) { mat.emissive.copy(base); mat.emissiveIntensity = isSel ? 0.55 : 0.3; }
            else { mat.emissive.set(0xffffff); mat.emissiveIntensity = 0; }
        });
    }

    resize() {
        const w = this.container.clientWidth, h = this.container.clientHeight;
        if (!w || !h) return;
        this.camera.aspect = w / h;
        this.camera.updateProjectionMatrix();
        this.renderer.setSize(w, h);
    }

    /* ============================================================ kamera */
    #animateTo(pos, target, duration = 1300) {
        this.tween = {
            fromPos: this.camera.position.clone(), toPos: new THREE.Vector3(...pos),
            fromTarget: this.controls.target.clone(), toTarget: new THREE.Vector3(...target),
            start: performance.now(), duration
        };
    }

    setView(name, animate = true) {
        const v = VIEWS[name] || VIEWS.isometric;
        if (!animate) {
            this.tween = null;
            this.camera.position.set(...v.pos);
            this.controls.target.set(...v.target);
            this.controls.update();
            return;
        }
        this.#animateTo(v.pos, v.target);
    }

    /** Kamera memandang tribun terpilih dari seberang lapangan. */
    focusSection(code) {
        const a = sectionCenterAngle(code);
        const cam = ellipsePoint(a + 180, 10);
        const look = ellipsePoint(a, 16);
        this.#animateTo([cam.x * 0.9, 58, cam.z * 0.9], [look.x, 13, look.z]);
    }

    zoom(factor) {
        const dir = this.camera.position.clone().sub(this.controls.target);
        const len = THREE.MathUtils.clamp(dir.length() * factor, this.controls.minDistance, this.controls.maxDistance);
        const pos = this.controls.target.clone().add(dir.setLength(len));
        this.#animateTo(pos.toArray(), this.controls.target.toArray(), 450);
    }

    /**
     * Scene "lihat dari kursi": kamera dipindah ke posisi mata di kursi pilihan (perkiraan posisi 3D
     * berdasarkan kategori, blok, baris & nomor kursi), memandang ke titik tengah lapangan.
     * @returns {{x:number,y:number,z:number}} posisi kursi di dunia 3D
     */
    viewFromSeat({ code, blockIndex, blockCount, rowIndex, rowCount, seatIndex, seatCount }) {
        const upperTier = !['VVIP', 'VIP'].includes(code) && (code === 'WEST' || rowIndex >= rowCount / 2);
        const tier = upperTier ? GEO.upper : GEO.lower;
        const localRow = upperTier && code !== 'WEST' ? rowIndex - Math.ceil(rowCount / 2) : rowIndex;
        const localRows = upperTier && code !== 'WEST' ? Math.floor(rowCount / 2) : (upperTier ? rowCount : (code === 'VVIP' || code === 'VIP' ? rowCount : Math.ceil(rowCount / 2)));
        const fr = (Math.max(0, localRow) + 0.5) / Math.max(1, localRows);
        const d = tier.d0 + (tier.d1 - tier.d0) * fr;
        const h = tier.h0 + (tier.h1 - tier.h0) * fr;
        const b = cornerBoundaryAngle(d), vv = zLimitAngle(ZONE_RULES.vvipMaxZ, d), vp = zLimitAngle(ZONE_RULES.vipMaxZ, d);
        let a0, a1, blocks = blockCount, bi = blockIndex;
        switch (code) {
            case 'EAST': a0 = -b + 2; a1 = b - 2; break;
            case 'SOUTH': a0 = b + 2; a1 = 180 - b - 2; break;
            case 'NORTH': a0 = 180 + b + 2; a1 = 360 - b - 2; break;
            case 'WEST': a0 = 180 - b + 2; a1 = 180 + b - 2; break;
            case 'VVIP': a0 = 180 - vv + 0.5; a1 = 180 + vv - 0.5; break;
            default: {                      // VIP mengapit VVIP: blok genap di utara, ganjil di selatan
                const south = blockIndex % 2 === 1;
                a0 = south ? 180 + vv + 0.5 : 180 - vp + 0.5;
                a1 = south ? 180 + vp - 0.5 : 180 - vv - 0.5;
                blocks = Math.ceil(blockCount / 2); bi = Math.floor(blockIndex / 2);
            }
        }
        // sisi Barat/Timur: blok berurutan dari utara ke selatan
        const f = (bi + (seatIndex + 0.5) / Math.max(1, seatCount)) / Math.max(1, blocks);
        const deg = ['WEST', 'VVIP', 'VIP'].includes(code) ? a1 - (a1 - a0) * f : a0 + (a1 - a0) * f;
        const p = ellipsePoint(deg, d), n = ovalNormal(deg, d);

        // penanda kursi
        if (!this.seatMarker) {
            this.seatMarker = new THREE.Mesh(new THREE.ConeGeometry(0.9, 2.4, 16),
                new THREE.MeshBasicMaterial({ color: 0x4da3ff, toneMapped: false }));
            this.seatMarker.rotation.x = Math.PI;
            this.scene.add(this.seatMarker);
        }
        this.seatMarker.position.set(p.x, h + 3.2, p.z);
        this.seatMarker.visible = true;

        const eye = [p.x - n.x * 0.4, h + 1.25, p.z - n.z * 0.4];
        this.controls.autoRotate = false;
        this.#animateTo(eye, [p.x * 0.05, 0, p.z * 0.05], 1600);
        this.seatViewActive = true;
        return { x: p.x, y: h, z: p.z, code: classifyPoint(p.x, h, p.z) };
    }

    exitSeatView() {
        this.seatViewActive = false;
        if (this.seatMarker) this.seatMarker.visible = false;
        this.setView('isometric');
    }

    toggleAutoRotate() { this.controls.autoRotate = !this.controls.autoRotate; return this.controls.autoRotate; }

    /** Tampilkan kursi dengan warna kategori tiket (bukan warna asli merah-putih). */
    toggleCategoryColors() { this.categoryColors = !this.categoryColors; this.#refreshMaterials(); return this.categoryColors; }

    toggleRoof() { this.roofGroup.visible = !this.roofGroup.visible; return this.roofGroup.visible; }

    setSelected(code) { this.selected = code; this.#refreshMaterials(); }

    #tick() {
        const t = this.clock.getElapsedTime();
        if (this.tween) {
            const k = Math.min(1, (performance.now() - this.tween.start) / this.tween.duration);
            const e = easeInOutCubic(k);
            this.camera.position.lerpVectors(this.tween.fromPos, this.tween.toPos, e);
            this.controls.target.lerpVectors(this.tween.fromTarget, this.tween.toTarget, e);
            if (k >= 1) this.tween = null;
        }
        if (this.adTex) this.adTex.offset.x = (t * 0.03) % 1;
        if (this.ledMat) this.ledMat.color.setRGB(1, 0.15 + 0.85 * (0.5 + 0.5 * Math.sin(t * 1.2)), 0.2 + 0.8 * (0.5 + 0.5 * Math.sin(t * 1.2)));
        if (this.screenMat) this.screenMat.color.setHSL((t * 0.05) % 1, 0.8, 0.55);
        if (this.stageLights) this.stageLights.forEach((l, i) => l.target.position.set(Math.sin(t * 0.8 + i * 2) * 25, 0, Math.cos(t * 0.6 + i) * 25));
        this.controls.update();
        this.renderer.render(this.scene, this.camera);
    }
}
