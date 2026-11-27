/* Lokasi & Panduan Akses GBK: filter titik, peta/satelit, pencarian (API Java), lokasi saya. */
(function () {
    const root = document.getElementById('lokasi');
    if (!root) return;
    const frame = document.getElementById('venueMap');
    const results = document.getElementById('routeResults');
    const cards = [...root.querySelectorAll('.place-card')];
    let mapType = 'm';
    const esc = s => String(s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
    const withType = url => url.replace(/([?&])t=[a-z]/, `$1t=${mapType}`);
    const show = url => { frame.dataset.base = url; frame.src = withType(url); };
    frame.dataset.base = frame.src;

    // filter kategori
    root.querySelectorAll('.vf').forEach(btn => btn.addEventListener('click', () => {
        root.querySelectorAll('.vf').forEach(b => b.classList.toggle('active', b === btn));
        const f = btn.dataset.filter;
        cards.forEach(c => { c.hidden = f !== 'ALL' && c.dataset.category !== f; });
        show(btn.dataset.embed);
    }));

    // peta / satelit
    root.querySelectorAll('[data-map-type]').forEach(btn => btn.addEventListener('click', () => {
        root.querySelectorAll('[data-map-type]').forEach(b => b.classList.toggle('active', b === btn));
        mapType = btn.dataset.mapType;
        frame.src = withType(frame.dataset.base);
    }));

    // arahkan kursor ke kartu -> tampilkan titik di peta (klik tetap membuka Google Maps)
    cards.forEach(c => c.addEventListener('mouseenter', () => show(c.dataset.embed)));

    // pencarian lewat API Java
    async function search(q) {
        results.innerHTML = '<p class="muted small"><span class="spinner"></span> Mencari...</p>';
        try {
            const res = await fetch('/api/venue/search?q=' + encodeURIComponent(q));
            if (!res.ok) throw new Error('Pencarian gagal (' + res.status + ')');
            const data = await res.json();
            show(data.embedUrl);
            const list = data.places.map(p => `
                <li><button type="button" class="rr-item" data-embed="${esc(p.embedUrl)}">
                    <span class="place-icon c-${esc(p.category.toLowerCase())}">${esc(p.icon)}</span>
                    <span><strong>${esc(p.name)}</strong><small>${esc(p.description)}</small></span></button>
                    <span class="rr-links"><a href="${esc(p.directionsUrl)}" target="_blank" rel="noopener">Rute</a>
                    <a href="${esc(p.mapsUrl)}" target="_blank" rel="noopener">Maps</a></span></li>`).join('');
            results.innerHTML = `
                <p class="small"><strong>${data.places.length}</strong> titik terkait &ldquo;${esc(data.query)}&rdquo;</p>
                ${list ? `<ul class="rr-list">${list}</ul>` : '<p class="muted small">Tidak ada titik kurasi yang cocok. Hasil lengkap ada di peta.</p>'}
                <a class="small" href="${esc(data.mapsSearchUrl)}" target="_blank" rel="noopener">Lihat semua hasil di Google Maps &#x2197;</a>`;
            results.querySelectorAll('.rr-item').forEach(b => b.addEventListener('click', () => show(b.dataset.embed)));
        } catch (e) {
            results.innerHTML = `<div class="alert alert-error small">${esc(e.message)}. Coba lagi atau gunakan peta di samping.</div>`;
        }
    }
    const input = document.getElementById('routeQuery');
    document.getElementById('routeSearch').addEventListener('submit', e => {
        e.preventDefault();
        if (input.value.trim()) search(input.value.trim());
    });
    root.querySelectorAll('.suggest').forEach(b => b.addEventListener('click', () => { input.value = b.textContent; search(b.textContent); }));

    // lokasi saya -> rute dari posisi pengguna (koordinat hanya dipakai di browser untuk tautan Google Maps)
    document.getElementById('myLocation').addEventListener('click', () => {
        if (!navigator.geolocation) { results.innerHTML = '<div class="alert alert-error small">Browser tidak mendukung lokasi.</div>'; return; }
        results.innerHTML = '<p class="muted small"><span class="spinner"></span> Mengambil lokasi Anda...</p>';
        navigator.geolocation.getCurrentPosition(pos => {
            const origin = pos.coords.latitude.toFixed(5) + ',' + pos.coords.longitude.toFixed(5);
            const dest = 'Stadion Utama Gelora Bung Karno, Jakarta';
            const dirUrl = 'https://www.google.com/maps/dir/?api=1&origin=' + origin + '&destination=' + encodeURIComponent(dest) + '&travelmode=transit';
            frame.dataset.base = 'https://maps.google.com/maps?saddr=' + origin + '&daddr=' + encodeURIComponent(dest) + '&t=m&output=embed';
            frame.src = withType(frame.dataset.base);
            document.getElementById('routeDirections').href = dirUrl;
            results.innerHTML = `<p class="small">Rute dari lokasi Anda ke Stadion Utama GBK ditampilkan di peta.</p>
                <a class="btn btn-ghost btn-sm" href="${dirUrl}" target="_blank" rel="noopener">Buka rute transit di Google Maps &#x2197;</a>`;
        }, err => {
            results.innerHTML = `<div class="alert alert-error small">Lokasi tidak dapat diakses (${esc(err.message)}). Izinkan akses lokasi lalu coba lagi.</div>`;
        }, { enableHighAccuracy: false, timeout: 10000 });
    });
})();
