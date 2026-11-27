/**
 * Denah 2D (SVG) dengan tata letak yang sama seperti model 3D.
 * Utara di atas, Barat di kiri. Klik/tap segmen untuk memilih kategori.
 */
import { GEO, SEGMENTS, ellipsePoint, sectionCenterAngle } from './stadium-layout.js';

const NS = 'http://www.w3.org/2000/svg';
const el = (name, attrs = {}) => {
    const n = document.createElementNS(NS, name);
    Object.entries(attrs).forEach(([k, v]) => n.setAttribute(k, v));
    return n;
};

function segmentPath(a0, a1, d0, d1) {
    const steps = Math.max(3, Math.ceil((a1 - a0) / 2));
    const pts = [];
    for (let i = 0; i <= steps; i++) { const p = ellipsePoint(a0 + (a1 - a0) * i / steps, d0); pts.push(p); }
    for (let i = steps; i >= 0; i--) { const p = ellipsePoint(a0 + (a1 - a0) * i / steps, d1); pts.push(p); }
    return 'M' + pts.map(p => `${p.x.toFixed(2)},${p.z.toFixed(2)}`).join('L') + 'Z';
}

export function renderPlan(container, { sections, eventType, stagePosition, onSelect }) {
    const colors = Object.fromEntries(sections.map(s => [s.code, s.color]));
    const names = Object.fromEntries(sections.map(s => [s.code, s.name]));
    const RX = GEO.AX + GEO.upper.d1 + 14, RZ = GEO.AZ + GEO.upper.d1 + 12;
    const svg = el('svg', { viewBox: `${-RX} ${-RZ} ${RX * 2} ${RZ * 2}`, role: 'img', 'aria-label': 'Denah 2D tribun stadion' });

    // lintasan & lapangan
    svg.append(el('ellipse', { cx: 0, cy: 0, rx: GEO.AX, ry: GEO.AZ, fill: '#a8402c' }));
    svg.append(el('ellipse', { cx: 0, cy: 0, rx: GEO.AX - 10, ry: GEO.AZ - 10, fill: '#23702f' }));
    const pw = GEO.pitch.w, pl = GEO.pitch.l;
    svg.append(el('rect', { x: -pw / 2, y: -pl / 2, width: pw, height: pl, fill: '#2f8f3e', stroke: '#fff', 'stroke-width': 0.6 }));
    svg.append(el('line', { x1: -pw / 2, y1: 0, x2: pw / 2, y2: 0, stroke: '#fff', 'stroke-width': 0.6 }));
    svg.append(el('circle', { cx: 0, cy: 0, r: 9.15, fill: 'none', stroke: '#fff', 'stroke-width': 0.6 }));
    [-1, 1].forEach(d => svg.append(el('rect', { x: -20.16, y: d < 0 ? -pl / 2 : pl / 2 - 16.5, width: 40.32, height: 16.5, fill: 'none', stroke: '#fff', 'stroke-width': 0.6 })));

    if (eventType === 'CONCERT') {
        const pos = stagePosition || 'NORTH';
        const g = el('g');
        if (pos === 'CENTER') g.append(el('rect', { x: -11, y: -11, width: 22, height: 22, fill: '#8e44ff', rx: 2 }));
        else {
            const dir = pos === 'SOUTH' ? 1 : -1, z = dir * (pl / 2 + 9);
            g.append(el('rect', { x: -23, y: z - 8, width: 46, height: 16, fill: '#8e44ff', rx: 2 }));
            g.append(el('rect', { x: -2.5, y: dir > 0 ? z - 42 : z + 8, width: 5, height: 34, fill: '#6b2fd0' }));
        }
        const t = el('text', { x: 0, y: pos === 'CENTER' ? 1.5 : (pos === 'SOUTH' ? 1 : -1) * (pl / 2 + 9) + 1.5, class: 'label-lg' });
        t.textContent = 'STAGE';
        g.append(t);
        svg.append(g);
    }

    const segEls = [];
    SEGMENTS.forEach(seg => {
        const t = seg.tier === 'lower' ? GEO.lower : GEO.upper;
        const p = el('path', { d: segmentPath(seg.a0, seg.a1, t.d0, t.d1), fill: colors[seg.code] || '#888', class: 'plan-seg', 'data-section': seg.code, tabindex: 0 });
        const title = el('title'); title.textContent = names[seg.code] || seg.code; p.append(title);
        p.addEventListener('click', () => onSelect(seg.code));
        p.addEventListener('keydown', e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); onSelect(seg.code); } });
        svg.append(p);
        segEls.push(p);
    });

    // label arah & kategori
    [['UTARA', 0, -RZ + 7], ['SELATAN', 0, RZ - 2], ['BARAT', -RX + 10, 0], ['TIMUR', RX - 10, 0]].forEach(([txt, x, y]) => {
        const t = el('text', { x, y, class: 'label-lg', opacity: 0.55 });
        if (txt === 'BARAT' || txt === 'TIMUR') t.setAttribute('transform', `rotate(${txt === 'BARAT' ? -90 : 90} ${x} ${y})`);
        t.textContent = txt; svg.append(t);
    });
    sections.forEach(s => {
        const a = sectionCenterAngle(s.code);
        const p = ellipsePoint(a, s.code === 'VVIP' || s.code === 'VIP' ? 12 : 40);
        const t = el('text', { x: p.x, y: p.z + 1.5 });
        t.textContent = s.code === 'VIP' ? '' : s.name.replace(' Stand', '');
        svg.append(t);
    });
    // label VIP di kedua sisi VVIP
    [160, 200].forEach(a => { const p = ellipsePoint(a, 12); const t = el('text', { x: p.x, y: p.z + 1.5 }); t.textContent = 'VIP'; svg.append(t); });

    container.innerHTML = '';
    container.append(svg);

    return {
        setSelected(code) {
            container.classList.toggle('has-selection', !!code);
            segEls.forEach(p => p.classList.toggle('selected', p.dataset.section === code));
        }
    };
}
