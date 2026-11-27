/**
 * Inisialisasi bersama untuk halaman yang menampilkan stadion:
 * tab 3D / 2D, kontrol kamera, daftar kategori, tooltip hover.
 */
import { GBKStadium } from './stadium3d.js';
import { renderPlan } from './plan2d.js';

export function setupStage({ sections, eventType, stagePosition, eventId = null, onSelect }) {
    const byCode = Object.fromEntries(sections.map(s => [s.code, s]));
    const loader = document.getElementById('canvasLoader');
    const tip = document.getElementById('hoverTip');
    let stadium = null;

    try {
        stadium = new GBKStadium(document.getElementById('stadium3d'), {
            sections, eventType, stagePosition,
            onSelect: (code, point) => confirmZone(code, point).then(c => onSelect(c, '3d')),
            onHover: code => {
                if (!code) { tip.hidden = true; return; }
                const s = byCode[code];
                tip.innerHTML = `<strong>${s.name}</strong> &middot; ${s.priceLabel} &middot; ${s.available} kursi tersedia`;
                tip.hidden = false;
            }
        });
        if (window.GBK) window.GBK.stadium = stadium;   // akses debug dari console browser
        loader.classList.add('done');
        setTimeout(() => loader.remove(), 600);
    } catch (e) {
        console.error(e);
        loader.classList.add('error');
        loader.textContent = 'WebGL tidak didukung di perangkat ini. Silakan gunakan Denah 2D.';
    }

    // denah 2D: tab besar + denah mini di panel kategori
    const plans = ['plan2d', 'planMini'].map(id => document.getElementById(id)).filter(Boolean)
        .map(elm => renderPlan(elm, { sections, eventType, stagePosition, onSelect: code => onSelect(code, '2d') }));

    // tab 3D / 2D
    const view3d = document.getElementById('view3d'), view2d = document.getElementById('view2d');
    document.querySelectorAll('.stage-tabs .tab').forEach(tab => tab.addEventListener('click', () => {
        document.querySelectorAll('.stage-tabs .tab').forEach(t => { t.classList.toggle('active', t === tab); t.setAttribute('aria-selected', t === tab); });
        const is3d = tab.dataset.tab === '3d';
        view3d.hidden = !is3d; view2d.hidden = is3d;
        if (is3d && stadium) stadium.resize();
    }));
    if (!stadium) document.querySelector('.stage-tabs .tab[data-tab="2d"]').click();

    // kontrol kamera
    document.querySelectorAll('.view-controls [data-view]').forEach(btn => btn.addEventListener('click', () => {
        document.querySelectorAll('.view-controls [data-view]').forEach(b => b.classList.toggle('active', b === btn));
        stadium?.setView(btn.dataset.view);
    }));
    document.querySelector('[data-action="zoom-in"]')?.addEventListener('click', () => stadium?.zoom(0.75));
    document.querySelector('[data-action="zoom-out"]')?.addEventListener('click', () => stadium?.zoom(1.33));
    const rot = document.querySelector('[data-action="rotate"]');
    rot?.addEventListener('click', () => rot.classList.toggle('active', stadium?.toggleAutoRotate()));
    const toggleChip = (sel, fn) => {
        const b = document.querySelector(sel);
        b?.addEventListener('click', () => { const on = !!fn(); b.classList.toggle('active', on); b.setAttribute('aria-pressed', on); });
    };
    toggleChip('[data-action="colors"]', () => stadium?.toggleCategoryColors());
    toggleChip('[data-action="roof"]', () => stadium?.toggleRoof());

    // daftar kategori
    document.querySelectorAll('#sectionList .section-item').forEach(btn =>
        btn.addEventListener('click', () => onSelect(btn.dataset.section, 'list')));

    return {
        stadium,
        highlight(code, { focus = true } = {}) {
            document.querySelectorAll('#sectionList .section-item').forEach(b => b.classList.toggle('active', b.dataset.section === code));
            stadium?.setSelected(code);
            if (focus) stadium?.focusSection(code);
            plans.forEach(p => p.setSelected(code));
            document.querySelectorAll('.view-controls [data-view]').forEach(b => b.classList.remove('active'));
        }
    };
}

export function sectionDetailHtml(s, extra = '') {
    return `
        <h4><span class="swatch" style="background:${s.color}"></span>${s.name}</h4>
        <p class="muted small">${s.positionInfo}</p>
        <dl class="detail-stats">
            <div><dt>Harga</dt><dd>${s.priceLabel}</dd></div>
            <div><dt>Kapasitas simulasi</dt><dd>${s.capacity.toLocaleString('id-ID')}</dd></div>
            <div><dt>Tersedia</dt><dd>${s.available.toLocaleString('id-ID')}</dd></div>
            <div><dt>Jumlah blok</dt><dd>${s.blockCount}</dd></div>
        </dl>
        ${s.gateInfo ? `<p class="small muted">Pintu masuk: <strong>${s.gateInfo}</strong></p>` : ''}${extra}`;
}

/**
 * Konfirmasi tribun hasil klik 3D ke backend Java (StadiumZoneService).
 * Jika server tidak bisa dihubungi, pakai hasil klasifikasi lokal (aturan yang sama).
 */
async function confirmZone(localCode, point) {
    if (!point) return localCode;
    try {
        const q = new URLSearchParams({ x: point.x, y: point.y, z: point.z });
        const res = await fetch(`/api/stadium/zone?${q}`);
        if (!res.ok) return localCode;
        const dto = await res.json();
        if (dto.code !== localCode) console.warn('Zona 3D dikoreksi server:', localCode, '->', dto.code);
        return dto.code;
    } catch {
        return localCode;
    }
}

export const rupiah = n => 'Rp' + Number(n).toLocaleString('id-ID');
