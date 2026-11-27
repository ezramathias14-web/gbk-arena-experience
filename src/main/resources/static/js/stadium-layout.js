/**
 * Tata letak tribun bersama untuk tampilan 3D (Three.js) dan denah 2D (SVG).
 *
 * Konvensi sudut (derajat, bidang XZ / tampak atas):
 *   0   = Timur  (+X)      90  = Selatan (+Z)
 *   180 = Barat  (-X)      270 = Utara   (-Z)
 * Lapangan memanjang Utara-Selatan (sumbu Z), sehingga tribun Barat & Timur adalah sisi panjang.
 *
 * Proporsi mendekati Stadion Utama GBK (oval, dua tingkat tribun, atap cincin), namun bukan replika arsitektur resmi.
 */
export const GEO = {
    AX: 54,            // jari-jari elips tepi dalam tribun pada sumbu X
    AZ: 78,            // jari-jari elips tepi dalam tribun pada sumbu Z
    lower: { d0: 1, d1: 26, h0: 1.2, h1: 12.5, rows: 14 },
    upper: { d0: 30, d1: 58, h0: 17, h1: 41, rows: 16 },
    facade: { d: 66, h: 47 },
    roof: { dIn: 28, dOut: 72, hIn: 53, hOut: 50 },
    pitch: { w: 68, l: 105 }
};

/** Titik pada elips yang di-offset sejauh d dari tepi dalam tribun. */
export function ellipsePoint(deg, d) {
    const t = deg * Math.PI / 180;
    return { x: (GEO.AX + d) * Math.cos(t), z: (GEO.AZ + d) * Math.sin(t) };
}

/** Rentang sudut per kategori dan tingkat tribun. */
const RANGES = [
    // tribun bawah
    { code: 'EAST',  tier: 'lower', a0: -50, a1: 50 },
    { code: 'SOUTH', tier: 'lower', a0: 50,  a1: 130 },
    { code: 'WEST',  tier: 'lower', a0: 130, a1: 150 },
    { code: 'VIP',   tier: 'lower', a0: 150, a1: 170 },
    { code: 'VVIP',  tier: 'lower', a0: 170, a1: 190 },
    { code: 'VIP',   tier: 'lower', a0: 190, a1: 210 },
    { code: 'WEST',  tier: 'lower', a0: 210, a1: 230 },
    { code: 'NORTH', tier: 'lower', a0: 230, a1: 310 },
    // tribun atas
    { code: 'EAST',  tier: 'upper', a0: -50, a1: 50 },
    { code: 'SOUTH', tier: 'upper', a0: 50,  a1: 130 },
    { code: 'WEST',  tier: 'upper', a0: 130, a1: 230 },
    { code: 'NORTH', tier: 'upper', a0: 230, a1: 310 }
];

/** Celah antar segmen (tangga/vomitory), derajat. */
export const AISLE_GAP = 0.7;

/** Pecah setiap rentang menjadi segmen kecil +-10 derajat agar terlihat seperti blok tribun. */
export const SEGMENTS = RANGES.flatMap(r => {
    const span = r.a1 - r.a0;
    const n = Math.max(1, Math.round(span / 10));
    const step = span / n;
    return Array.from({ length: n }, (_, i) => ({
        code: r.code,
        tier: r.tier,
        a0: r.a0 + i * step + AISLE_GAP / 2,
        a1: r.a0 + (i + 1) * step - AISLE_GAP / 2
    }));
});

/** Titik tengah (sudut rata-rata) suatu kategori - untuk animasi kamera & label. */
export function sectionCenterAngle(code) {
    const segs = RANGES.filter(r => r.code === code && r.tier === 'lower');
    const list = segs.length ? segs : RANGES.filter(r => r.code === code);
    // rata-rata vektor agar aman untuk rentang yang melewati 0 derajat
    let x = 0, z = 0;
    list.forEach(r => {
        const m = ((r.a0 + r.a1) / 2) * Math.PI / 180;
        x += Math.cos(m); z += Math.sin(m);
    });
    return Math.atan2(z, x) * 180 / Math.PI;
}

export const SIDE_LABEL = {
    VVIP: 'Barat - tengah', VIP: 'Barat - tengah', WEST: 'Barat', EAST: 'Timur', NORTH: 'Utara', SOUTH: 'Selatan'
};
