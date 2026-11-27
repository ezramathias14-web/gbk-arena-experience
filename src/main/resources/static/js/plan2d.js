/**
 * Denah 2D (SVG) kategori tribun - gaya ringkas: setiap zona diberi garis warna kategori,
 * nama, dan harga singkat. Utara di atas, Barat di kiri (sama dengan model 3D).
 * VVIP & VIP berada di bagian dalam tribun Barat. Klik/tap/Enter untuk memilih kategori.
 */
import { GEO, ZONE_RULES, ellipsePoint, cornerBoundaryAngle, zLimitAngle } from './stadium-layout.js';

const NS = 'http://www.w3.org/2000/svg';
const el = (name, attrs = {}) => {
    const n = document.createElementNS(NS, name);
    Object.entries(attrs).forEach(([k, v]) => n.setAttribute(k, v));
    return n;
};

/**
 * Zona denah. Batas tiap zona adalah fungsi jarak d (mengikuti garis diagonal dari sudut lapangan
 * dan batas |z| VVIP/VIP), sehingga identik dengan classifyPoint() di model 3D dan di Java.
 */
const D_IN = 2, D_OUT = GEO.upper.d1, GAP = 0.8;
const b = d => cornerBoundaryAngle(d);
const vv = d => zLimitAngle(ZONE_RULES.vvipMaxZ, d);
const vp = d => zLimitAngle(ZONE_RULES.vipMaxZ, d);
const ZONES = [
    { code: 'NORTH', a0: d => 180 + b(d) + GAP, a1: d => 360 - b(d) - GAP, d0: D_IN, d1: D_OUT, label: 'NORTH STAND', at: [270, 30] },
    { code: 'SOUTH', a0: d => b(d) + GAP, a1: d => 180 - b(d) - GAP, d0: D_IN, d1: D_OUT, label: 'SOUTH STAND', at: [90, 30] },
    { code: 'EAST', a0: d => -b(d) + GAP, a1: d => b(d) - GAP, d0: D_IN, d1: D_OUT, label: 'EAST', at: [0, 30] },
    { code: 'WEST', a0: d => 180 - b(d) + GAP, a1: d => 180 + b(d) - GAP, d0: D_IN, d1: D_OUT, label: 'WEST', at: [180, 43] },
    // tribun bawah barat (digambar di atas WEST)
    { code: 'VIP', a0: d => 180 - vp(d) + GAP, a1: d => 180 - vv(d) - GAP / 2, d0: 4, d1: 27, label: 'VIP', at: [160, 15], small: true },
    { code: 'VIP', a0: d => 180 + vv(d) + GAP / 2, a1: d => 180 + vp(d) - GAP, d0: 4, d1: 27, label: 'VIP', at: [200, 15], small: true },
    { code: 'VVIP', a0: d => 180 - vv(d), a1: d => 180 + vv(d), d0: 4, d1: 27, label: 'VVIP', at: [180, 15], small: true, solid: true }
];

/** Path zona: busur dalam, sisi batas, busur luar, sisi batas kembali. */
function zonePath(z) {
    const pts = [], N = 10, steps = 24;
    const arc = (d, forward) => {
        const a0 = z.a0(d), a1 = z.a1(d);
        for (let i = 0; i <= steps; i++) {
            const k = forward ? i : steps - i;
            pts.push(ellipsePoint(a0 + (a1 - a0) * k / steps, d));
        }
    };
    arc(z.d0, true);
    for (let i = 1; i < N; i++) { const d = z.d0 + (z.d1 - z.d0) * i / N; pts.push(ellipsePoint(z.a1(d), d)); }
    arc(z.d1, false);
    for (let i = N - 1; i > 0; i--) { const d = z.d0 + (z.d1 - z.d0) * i / N; pts.push(ellipsePoint(z.a0(d), d)); }
    return 'M' + pts.map(p => `${p.x.toFixed(2)},${p.z.toFixed(2)}`).join('L') + 'Z';
}

/** Rp350000 -> "Rp350K", Rp1500000 -> "Rp1,5JT". */
export function shortPrice(n) {
    if (n >= 1_000_000) return 'Rp' + (n / 1_000_000).toLocaleString('id-ID', { maximumFractionDigits: 1 }) + 'JT';
    return 'Rp' + Math.round(n / 1000) + 'K';
}

export function renderPlan(container, { sections, eventType, stagePosition, onSelect }) {
    const byCode = Object.fromEntries(sections.map(s => [s.code, s]));
    const R = D_OUT + 4;
    const ext = ellipsePoint(0, R), extZ = ellipsePoint(90, R);
    const RX = ext.x, RZ = extZ.z;
    const ovalPath = d => 'M' + Array.from({ length: 120 }, (_, i) => { const p = ellipsePoint(3 * i, d); return `${p.x.toFixed(2)},${p.z.toFixed(2)}`; }).join('L') + 'Z';
    const svg = el('svg', { viewBox: `${-RX} ${-RZ} ${RX * 2} ${RZ * 2}`, role: 'group', 'aria-label': 'Denah kategori tribun stadion' });

    // garis luar stadion
    svg.append(el('path', { d: ovalPath(R - 1), fill: '#081226', stroke: 'rgba(147,163,196,.35)', 'stroke-width': 0.8 }));

    // zona tribun
    const zoneEls = [];
    ZONES.forEach(z => {
        const s = byCode[z.code];
        if (!s) return;
        const g = el('g', { class: 'plan-zone' + (z.solid ? ' solid' : ''), 'data-section': z.code, tabindex: 0, role: 'button',
            'aria-label': `${s.name}, ${s.priceLabel}` });
        g.style.setProperty('--c', s.color);
        const path = el('path', { d: zonePath(z), class: 'zone-shape' });
        const title = el('title'); title.textContent = `${s.name} · ${s.priceLabel}`;
        g.append(title, path);

        const p = ellipsePoint(z.at[0], z.at[1]);
        const name = el('text', { x: p.x, y: p.z + (z.small ? 2 : -1), class: 'zone-name' + (z.small ? ' sm' : '') });
        name.textContent = z.label;
        g.append(name);
        if (!z.small) {
            const price = el('text', { x: p.x, y: p.z + 8, class: 'zone-price' });
            price.textContent = shortPrice(s.price);
            g.append(price);
        }
        g.addEventListener('click', () => onSelect(z.code));
        g.addEventListener('keydown', e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); onSelect(z.code); } });
        svg.append(g);
        zoneEls.push(g);
    });

    // lintasan merah + lapangan hijau
    svg.append(el('path', { d: ovalPath(-0.5), fill: '#a3302a', stroke: '#2a0e10', 'stroke-width': 0.6 }));   // lintasan 400 m
    const pw = GEO.pitch.w, pl = GEO.pitch.l;
    svg.append(el('path', { d: ovalPath(GEO.track.innerD), fill: '#1d7a3a' }));
    const line = { fill: 'none', stroke: 'rgba(255,255,255,.85)', 'stroke-width': 0.7 };
    svg.append(el('rect', { x: -pw / 2, y: -pl / 2, width: pw, height: pl, fill: '#22893f', ...line }));
    svg.append(el('line', { x1: -pw / 2, y1: 0, x2: pw / 2, y2: 0, ...line }));
    svg.append(el('circle', { cx: 0, cy: 0, r: 9.15, ...line }));
    [-1, 1].forEach(d => svg.append(el('rect', { x: -20.16, y: d < 0 ? -pl / 2 : pl / 2 - 16.5, width: 40.32, height: 16.5, ...line })));

    if (eventType === 'CONCERT') {
        const pos = stagePosition || 'NORTH';
        const g = el('g', { class: 'plan-stage' });
        let ty;
        if (pos === 'CENTER') { g.append(el('rect', { x: -12, y: -12, width: 24, height: 24, rx: 2 })); ty = 2; }
        else {
            const dir = pos === 'SOUTH' ? 1 : -1, z = dir * (pl / 2 + 8);
            g.append(el('rect', { x: -24, y: z - 7, width: 48, height: 14, rx: 2 }));
            g.append(el('rect', { x: -2.5, y: dir > 0 ? z - 40 : z + 7, width: 5, height: 33 }));
            ty = z + 2.5;
        }
        const t = el('text', { x: 0, y: ty, class: 'zone-name' }); t.textContent = 'STAGE';
        g.append(t);
        svg.append(g);
    }

    container.innerHTML = '';
    container.append(svg);

    return {
        setSelected(code) {
            container.classList.toggle('has-selection', !!code);
            zoneEls.forEach(g => g.classList.toggle('selected', g.dataset.section === code));
        }
    };
}
