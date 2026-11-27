/** Halaman Explore Stadium (tanpa event). */
import { setupStage, sectionDetailHtml } from './stage-ui.js';

const { sections } = window.GBK;
const byCode = Object.fromEntries(sections.map(s => [s.code, s]));
const detail = document.getElementById('sectionDetail');
const picker = document.getElementById('eventPicker');

const stage = setupStage({
    sections, eventType: 'FOOTBALL', stagePosition: null,
    onSelect(code) {
        const s = byCode[code];
        stage.highlight(code);
        detail.innerHTML = sectionDetailHtml(s);
        picker.hidden = false;
        picker.querySelectorAll('.mini-event').forEach(a => {
            a.href = `/events/${a.dataset.slug}/book?section=${code}`;
        });
        picker.querySelector('h4').textContent = `Pesan tiket ${s.name} untuk:`;
    }
});
