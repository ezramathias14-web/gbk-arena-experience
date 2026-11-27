/**
 * Tata letak tribun bersama untuk model 3D (Three.js) dan denah 2D (SVG).
 *
 * Koordinat (tampak atas, bidang XZ): +X = Timur, -X = Barat, -Z = Utara, +Z = Selatan.
 * Lapangan memanjang Utara-Selatan, gawang berada di z = +-52,5 m.
 *
 * Kategori tribun ditentukan secara GEOGRAFIS dari posisi titik (bukan dari rentang sudut tetap):
 *  - Garis batas ditarik diagonal (45 derajat) dari setiap sudut lapangan.
 *  - Titik yang lebih jauh melewati garis gawang daripada melewati garis samping -> NORTH / SOUTH
 *    (jadi area di belakang gawang selalu North/South).
 *  - Selainnya -> sisi panjang EAST / WEST.
 *  - Tribun bawah sisi Barat dekat garis tengah -> VVIP (|z| <= 16) atau VIP (|z| <= 45).
 * Aturan yang sama diimplementasikan di Java: StadiumZoneService (GET /api/stadium/zone).
 *
 * Proporsi mengikuti lintasan 400 m & lapangan 105 x 68 m GBK; detail arsitektur tetap pendekatan.
 */
/**
 * Bentuk dasar mengikuti lintasan atletik 400 m standar IAAF di GBK (bukan elips):
 * dua sisi lurus sejajar sumbu Z (panjang 84,39 m) + dua ujung setengah lingkaran.
 *   - radius dalam lintasan (lajur 1)   : 36,5 m
 *   - 8 lajur x 1,22 m                  : tepi luar lintasan radius 46,26 m
 *   - area aman ~3 m                    : tepi dalam tribun radius 49,3 m  (d = 0)
 * Semua offset "d" diukur dari tepi dalam tribun, sejajar bentuk oval ini.
 */
export const GEO = {
    S: 42.195,         // setengah panjang sisi lurus lintasan (84,39 / 2)
    R: 49.3,           // radius ujung pada tepi dalam tribun (d = 0)
    track: { innerD: 36.5 - 49.3, outerD: 46.26 - 49.3, lanes: 8, laneWidth: 1.22 },
    lower: { d0: 1, d1: 26, h0: 1.2, h1: 12.5, rows: 14 },
    upper: { d0: 30, d1: 58, h0: 17, h1: 41, rows: 16 },
    facade: { d: 66, h: 47 },
    roof: { dIn: 28, dOut: 72, hIn: 53, hOut: 50 },
    pitch: { w: 68, l: 105 }
};

/** Konstanta aturan zona - harus sama dengan StadiumZoneService.java. */
export const ZONE_RULES = {
    halfWidth: 34,        // setengah lebar lapangan (garis samping)
    halfLength: 52.5,     // setengah panjang lapangan (garis gawang)
    lowerTierMaxY: 14,    // titik dengan tinggi <= ini dianggap tribun bawah
    vvipMaxZ: 16,
    vipMaxZ: 45
};

/**
 * Titik pada oval (bentuk lintasan) yang di-offset sejauh d dari tepi dalam tribun.
 * Parameter deg 0..360 berjalan proporsional panjang busur di tiap kuadran:
 *   0 = tengah sisi Timur (+X), 90 = ujung Selatan (+Z), 180 = tengah sisi Barat, 270 = ujung Utara.
 * Nama fungsi dipertahankan agar kode lain tidak berubah.
 */
export function ellipsePoint(deg, d) {
    const p = ovalFrame(deg, d);
    return { x: p.x, z: p.z };
}

/** Arah normal keluar (unit) oval pada parameter deg - untuk orientasi kursi. */
export function ovalNormal(deg, d) {
    const p = ovalFrame(deg, d);
    return { x: p.nx, z: p.nz };
}

function ovalFrame(deg, d) {
    const r = GEO.R + d, S = GEO.S;
    let a = ((deg % 360) + 360) % 360;
    const q = Math.floor(a / 90);                 // kuadran 0..3
    let f = (a - q * 90) / 90;                     // 0..1 di dalam kuadran
    if (q === 1 || q === 3) f = 1 - f;             // cerminkan agar simetris
    const quarter = S + Math.PI / 2 * r;           // panjang busur seperempat oval
    const s = f * quarter;
    let x, z, nx, nz;
    if (s <= S) { x = r; z = s; nx = 1; nz = 0; }
    else { const phi = (s - S) / r; x = r * Math.cos(phi); z = S + r * Math.sin(phi); nx = Math.cos(phi); nz = Math.sin(phi); }
    const sx = (q === 0 || q === 3) ? 1 : -1, sz = (q === 0 || q === 1) ? 1 : -1;
    return { x: sx * x, z: sz * z, nx: sx * nx, nz: sz * nz };
}

/** Cari parameter deg (0..90) yang memenuhi pred(titik) pertama kali bernilai true (bisection, monoton). */
function solveQuadrant(d, pred) {
    let lo = 0, hi = 90;
    for (let i = 0; i < 40; i++) { const mid = (lo + hi) / 2; if (pred(ellipsePoint(mid, d))) hi = mid; else lo = mid; }
    return (lo + hi) / 2;
}

/** Klasifikasi geografis sebuah titik (x, y, z) menjadi kode kategori tribun. */
export function classifyPoint(x, y, z) {
    const R = ZONE_RULES;
    const endExcess = Math.abs(z) - R.halfLength;   // seberapa jauh melewati garis gawang
    const sideExcess = Math.abs(x) - R.halfWidth;   // seberapa jauh melewati garis samping
    if (endExcess > sideExcess) return z < 0 ? 'NORTH' : 'SOUTH';
    if (x > 0) return 'EAST';
    if (y <= R.lowerTierMaxY) {
        if (Math.abs(z) <= R.vvipMaxZ) return 'VVIP';
        if (Math.abs(z) <= R.vipMaxZ) return 'VIP';
    }
    return 'WEST';
}

/**
 * Sudut parametrik (0-90 derajat, kuadran pertama) tempat garis diagonal sudut lapangan
 * memotong elips berjarak d. Dipakai denah 2D agar batas zonanya sama dengan klasifikasi.
 */
export function cornerBoundaryAngle(d) {
    const R = ZONE_RULES;
    return solveQuadrant(d, p => (Math.abs(p.z) - R.halfLength) > (Math.abs(p.x) - R.halfWidth));
}

/** Sudut parametrik tempat |z| = zMax pada jarak d (untuk batas VVIP/VIP). */
export function zLimitAngle(zMax, d) {
    return solveQuadrant(d, p => Math.abs(p.z) > zMax);
}

/** Celah antar blok tribun (tangga/vomitory), derajat. */
export const AISLE_GAP = 0.7;

/** Segmen visual tribun: blok seragam +-9 derajat per tingkat (kategori ditentukan per titik, bukan per segmen). */
export const SEGMENTS = ['lower', 'upper'].flatMap(tier => {
    const n = 40;
    return Array.from({ length: n }, (_, i) => ({
        tier,
        a0: -90 + i * 360 / n + AISLE_GAP / 2,
        a1: -90 + (i + 1) * 360 / n - AISLE_GAP / 2
    }));
});

/** Sudut parametrik representatif tiap kategori - untuk animasi kamera. */
const CENTER_ANGLE = { EAST: 0, SOUTH: 90, WEST: 180, VVIP: 180, VIP: 160, NORTH: 270 };
export function sectionCenterAngle(code) { return CENTER_ANGLE[code] ?? 0; }

export const SIDE_LABEL = {
    VVIP: 'Barat - tengah', VIP: 'Barat - tengah', WEST: 'Barat', EAST: 'Timur', NORTH: 'Utara', SOUTH: 'Selatan'
};
