/**
 * Halaman pemesanan: pilih tribun (3D / 2D / daftar) -> seat map -> ringkasan harga dari server -> checkout.
 * Harga TIDAK dihitung di browser: setiap perubahan pilihan dikirim ke POST /api/pricing/quote (Java).
 */
import { setupStage, sectionDetailHtml, rupiah } from './stage-ui.js';

const cfg = window.GBK;
const byCode = Object.fromEntries(cfg.sections.map(s => [s.code, s]));
const $ = id => document.getElementById(id);

const state = {
    section: null,       // kode kategori aktif
    map: null,           // data seat map dari server
    block: null,         // blok aktif
    selected: new Map(), // id -> seat
    quoteSeq: 0
};

const stage = setupStage({
    sections: cfg.sections,
    eventType: cfg.eventType,
    stagePosition: cfg.stagePosition,
    eventId: cfg.eventId,
    onSelect: code => selectSection(code)
});

/* -------------------------------------------------------- pilih kategori */
async function selectSection(code, { scroll = true } = {}) {
    if (!byCode[code]) return;
    if (state.section && state.section !== code && state.selected.size > 0) {
        const ok = window.confirm('Satu transaksi hanya untuk satu kategori tribun. Kosongkan kursi yang sudah dipilih dan pindah ke ' + byCode[code].name + '?');
        if (!ok) return;
        state.selected.clear();
        updateCart();
    }
    state.section = code;
    stage.highlight(code);
    const s = byCode[code];
    $('sectionDetail').innerHTML = sectionDetailHtml(s,
        `<button type="button" class="btn btn-primary btn-block" id="goSeats">Pilih kursi ${s.name}</button>`);
    $('goSeats').addEventListener('click', () => $('seatSection').scrollIntoView({ behavior: 'smooth' }));
    history.replaceState(null, '', `?section=${code}`);

    $('seatSection').hidden = false;
    $('seatSectionName').textContent = s.name;
    $('seatMap').innerHTML = '<p class="muted"><span class="spinner"></span> Memuat kursi...</p>';
    $('blockTabs').innerHTML = '';
    await loadSeatMap(code);
    if (scroll && window.matchMedia('(max-width: 1080px)').matches) {
        $('seatSection').scrollIntoView({ behavior: 'smooth' });
    }
}

async function loadSeatMap(code, keepBlock = false) {
    try {
        const res = await fetch(`/api/events/${cfg.eventId}/sections/${code}/seats`);
        if (!res.ok) throw new Error((await res.json()).error || 'Gagal memuat kursi');
        state.map = await res.json();
        // perbarui ketersediaan di daftar & cache
        byCode[code].available = state.map.section.available;
        const blocks = state.map.blocks.map(b => b.code);
        if (!keepBlock || !blocks.includes(state.block)) state.block = blocks[0];
        renderBlockTabs();
        renderSeats();
    } catch (e) {
        $('seatMap').innerHTML = `<p class="alert alert-error">${e.message}</p>`;
    }
}

/* ------------------------------------------------------------- seat map */
function renderBlockTabs() {
    const wrap = $('blockTabs');
    wrap.innerHTML = '';
    state.map.blocks.forEach(b => {
        const free = b.rows.reduce((n, r) => n + r.seats.filter(s => s.status === 'AVAILABLE').length, 0);
        const btn = document.createElement('button');
        btn.type = 'button';
        btn.className = 'chip' + (b.code === state.block ? ' active' : '');
        btn.setAttribute('role', 'tab');
        btn.innerHTML = `Blok ${b.code} <small>(${free})</small>`;
        btn.addEventListener('click', () => { state.block = b.code; renderBlockTabs(); renderSeats(); });
        wrap.append(btn);
    });
}

function renderSeats() {
    const block = state.map.blocks.find(b => b.code === state.block);
    const map = $('seatMap');
    map.innerHTML = '';
    if (!block) return;
    const premium = state.map.section.premium;
    block.rows.forEach(row => {
        const r = document.createElement('div');
        r.className = 'seat-row';
        const lbl = () => { const l = document.createElement('span'); l.className = 'row-label'; l.textContent = row.label; return l; };
        r.append(lbl());
        const mid = Math.ceil(row.seats.length / 2);
        row.seats.forEach((seat, i) => {
            const b = document.createElement('button');
            b.type = 'button';
            b.className = 'seat ' + seatClass(seat, premium) + (i === mid ? ' aisle' : '');
            b.textContent = seat.number;
            b.dataset.id = seat.id;
            b.disabled = seat.status !== 'AVAILABLE';
            b.setAttribute('aria-label', `Kursi ${seat.label}, ${seat.status === 'AVAILABLE' ? 'tersedia' : 'tidak tersedia'}`);
            b.setAttribute('aria-pressed', state.selected.has(seat.id));
            b.title = `${seat.label}`;
            b.addEventListener('click', () => toggleSeat(seat, b));
            r.append(b);
        });
        r.append(lbl());
        map.append(r);
    });
}

function seatClass(seat, premium) {
    if (state.selected.has(seat.id)) return 'selected';
    if (seat.status !== 'AVAILABLE') return 'unavailable';
    return premium ? 'vip' : 'available';
}

function toggleSeat(seat, btn) {
    if (state.selected.has(seat.id)) {
        state.selected.delete(seat.id);
    } else {
        if (state.selected.size >= cfg.maxTickets) {
            showNote(`Maksimal ${cfg.maxTickets} kursi per transaksi.`, true);
            return;
        }
        state.selected.set(seat.id, seat);
    }
    btn.className = 'seat ' + seatClass(seat, state.map.section.premium) + (btn.classList.contains('aisle') ? ' aisle' : '');
    btn.setAttribute('aria-pressed', state.selected.has(seat.id));
    btn.classList.add('focus-pulse');
    showSeatInfo(seat);
    updateCart();
}

function showSeatInfo(seat) {
    const s = byCode[state.section];
    const chosen = state.selected.has(seat.id);
    $('seatInfo').innerHTML = `
        <div class="si-title"><span>${s.name} &middot; ${seat.label}</span><span>${s.priceLabel}</span></div>
        <dl><div><dt>Blok</dt><dd>${seat.block}</dd></div><div><dt>Baris</dt><dd>${seat.row}</dd></div><div><dt>Kursi</dt><dd>${seat.number}</dd></div></dl>
        <p class="small muted" style="margin:.4rem 0 .5rem">${chosen ? 'Kursi ditambahkan ke pesanan.' : 'Kursi dihapus dari pesanan.'}</p>
        ${stage.stadium ? '<button type="button" class="btn btn-ghost btn-sm btn-block" id="seatViewBtn">&#128065; Lihat dari kursi ini (3D)</button>' : ''}`;
    $('seatViewBtn')?.addEventListener('click', () => viewFromSeat(seat));
}

/** Scene 3D: pandangan dari kursi yang dipilih. */
function viewFromSeat(seat) {
    const blocks = state.map.blocks;
    const blockIndex = blocks.findIndex(b => b.code === seat.block);
    const rows = blocks[blockIndex].rows;
    const rowIndex = rows.findIndex(r => r.label === seat.row);
    const seats = rows[rowIndex].seats;
    document.querySelector('.stage-tabs .tab[data-tab="3d"]').click();
    stage.stadium.viewFromSeat({
        code: state.section, blockIndex, blockCount: blocks.length, rowIndex, rowCount: rows.length,
        seatIndex: seats.findIndex(x => x.id === seat.id), seatCount: seats.length
    });
    $('seatViewLabel').textContent = `${byCode[state.section].name} · ${seat.label}`;
    $('seatViewBadge').hidden = false;
    $('view3d').scrollIntoView({ behavior: 'smooth', block: 'center' });
}
$('seatViewExit').addEventListener('click', () => { stage.stadium?.exitSeatView(); $('seatViewBadge').hidden = true; });

/* ------------------------------------------------------------- ringkasan */
function updateCart() {
    const list = $('cartList');
    list.innerHTML = '';
    $('seatInputs').innerHTML = '';
    state.selected.forEach(seat => {
        const li = document.createElement('li');
        li.innerHTML = `${seat.label} <button type="button" aria-label="Hapus ${seat.label}">&times;</button>`;
        li.querySelector('button').addEventListener('click', () => {
            state.selected.delete(seat.id);
            const b = document.querySelector(`.seat[data-id="${seat.id}"]`);
            if (b) { b.className = 'seat ' + seatClass(seat, state.map.section.premium) + (b.classList.contains('aisle') ? ' aisle' : ''); }
            updateCart();
        });
        list.append(li);
        const inp = document.createElement('input');
        inp.type = 'hidden'; inp.name = 'seatIds'; inp.value = seat.id;
        $('seatInputs').append(inp);
    });
    const n = state.selected.size;
    $('clearBtn').disabled = n === 0;
    $('mobileBar').hidden = n === 0;
    $('mbQty').textContent = `${n} kursi`;
    if (n === 0) {
        setTotals(null);
        $('checkoutBtn').disabled = true;
        showNote('Harga dihitung oleh server (Java).');
        return;
    }
    requestQuote();
}

let quoteTimer = null;
function requestQuote() {
    $('checkoutBtn').disabled = true;
    showNote('Menghitung harga di server...');
    clearTimeout(quoteTimer);
    quoteTimer = setTimeout(async () => {
        const seq = ++state.quoteSeq;
        try {
            const res = await fetch('/api/pricing/quote', {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({ eventId: cfg.eventId, seatIds: [...state.selected.keys()] })
            });
            const data = await res.json();
            if (seq !== state.quoteSeq) return; // respons lama
            if (!res.ok) throw new Error(data.error || 'Gagal menghitung harga');
            setTotals(data);
            $('checkoutBtn').disabled = false;
            showNote(`Dihitung server: ${data.quantity} x ${data.pricePerTicketLabel} + biaya layanan.`);
        } catch (e) {
            if (seq !== state.quoteSeq) return;
            showNote(e.message, true);
            // kursi mungkin baru diambil orang lain -> muat ulang & buang pilihan yang tidak valid
            await loadSeatMap(state.section, true);
            const valid = new Set(state.map.blocks.flatMap(b => b.rows.flatMap(r => r.seats)).filter(s => s.status === 'AVAILABLE').map(s => s.id));
            let changed = false;
            [...state.selected.keys()].forEach(id => { if (!valid.has(id)) { state.selected.delete(id); changed = true; } });
            if (changed) { renderSeats(); updateCart(); }
        }
    }, 220);
}

function setTotals(q) {
    $('qPrice').textContent = q ? q.pricePerTicketLabel : '-';
    $('qQty').textContent = q ? q.quantity : 0;
    $('qSubtotal').textContent = q ? q.subtotalLabel : '-';
    $('qFee').textContent = q ? q.serviceFeeLabel : '-';
    $('qTotal').textContent = q ? q.totalLabel : rupiah(0);
    $('mbTotal').textContent = q ? q.totalLabel : rupiah(0);
}

function showNote(msg, isError = false) {
    const n = $('quoteNote');
    n.textContent = msg;
    n.classList.toggle('error', isError);
}

$('clearBtn').addEventListener('click', () => {
    state.selected.clear();
    if (state.map) renderSeats();
    updateCart();
    $('seatInfo').innerHTML = '<p class="muted small">Klik kursi untuk melihat informasi kursi dan harga.</p>';
});
$('mbCheckout').addEventListener('click', () => {
    if (!$('checkoutBtn').disabled) $('checkoutForm').requestSubmit();
    else $('cart').scrollIntoView({ behavior: 'smooth' });
});
$('checkoutForm').addEventListener('submit', e => {
    if (state.selected.size === 0) { e.preventDefault(); return; }
    $('checkoutBtn').disabled = true;
    $('checkoutBtn').textContent = 'Menahan kursi...';
});

if (cfg.initialSection && byCode[cfg.initialSection]) selectSection(cfg.initialSection, { scroll: false });
