/* Interaksi umum: navbar mobile, efek scroll, timer checkout. */
(function () {
    const nav = document.getElementById('navbar');
    const toggle = document.getElementById('navToggle');
    const menu = document.getElementById('navMenu');
    if (toggle && menu) {
        toggle.addEventListener('click', () => {
            const open = menu.classList.toggle('open');
            toggle.setAttribute('aria-expanded', open);
        });
        menu.querySelectorAll('a').forEach(a => a.addEventListener('click', () => {
            menu.classList.remove('open'); toggle.setAttribute('aria-expanded', 'false');
        }));
    }
    const onScroll = () => nav && nav.classList.toggle('scrolled', window.scrollY > 30);
    window.addEventListener('scroll', onScroll, { passive: true });
    onScroll();

    // foto hero: sembunyikan jika gagal dimuat (gradien CSS tetap tampil)
    document.querySelectorAll('.hero-photo').forEach(img => img.addEventListener('error', () => { img.style.opacity = 0; }));

    // timer penahanan kursi di halaman checkout
    const timer = document.getElementById('holdTimer');
    if (timer && timer.dataset.expires) {
        const end = new Date(timer.dataset.expires).getTime();
        const text = document.getElementById('timerText');
        const update = () => {
            const left = Math.max(0, Math.floor((end - Date.now()) / 1000));
            text.textContent = `${String(Math.floor(left / 60)).padStart(2, '0')}:${String(left % 60).padStart(2, '0')}`;
            if (left === 0) {
                timer.classList.add('expired');
                timer.innerHTML = 'Waktu penahanan kursi habis. Silakan pilih kursi kembali.';
                clearInterval(id);
            }
        };
        const id = setInterval(update, 1000);
        update();
    }
})();
