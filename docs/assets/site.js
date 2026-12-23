// Pestañas de la portada
document.querySelectorAll('[role=tablist]').forEach(list => {
  const tabs = [...list.querySelectorAll('[role=tab]')];
  const show = tab => tabs.forEach(t => {
    const on = t === tab;
    t.setAttribute('aria-selected', on);
    t.tabIndex = on ? 0 : -1;
    document.getElementById(t.getAttribute('aria-controls')).hidden = !on;
  });
  tabs.forEach((t, i) => {
    t.onclick = () => show(t);
    t.onkeydown = e => {
      const step = { ArrowDown: 1, ArrowRight: 1, ArrowUp: -1, ArrowLeft: -1 }[e.key];
      if (!step) return;
      e.preventDefault();
      const next = tabs[(i + step + tabs.length) % tabs.length];
      show(next);
      next.focus();
    };
  });
});

// Botón de copiar
document.querySelectorAll('.block').forEach(block => {
  const b = document.createElement('button');
  b.className = 'copy';
  b.textContent = document.body.dataset.copy;
  b.onclick = () => navigator.clipboard.writeText(block.querySelector('code').textContent).then(() => {
    b.textContent = '✓';
    setTimeout(() => { b.textContent = document.body.dataset.copy; }, 1200);
  });
  block.append(b);
});

// Guía: buscar y resaltar la sección visible
const search = document.querySelector('.toc input');
if (search) {
  const links = [...document.querySelectorAll('.toc a')];
  const sections = links.map(a => document.getElementById(a.hash.slice(1)));
  const plain = s => s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
  const text = sections.map(s => plain(s.textContent));
  search.oninput = () => {
    const words = plain(search.value).split(/\s+/).filter(Boolean);
    sections.forEach((s, i) => { s.hidden = links[i].hidden = !words.every(w => text[i].includes(w)); });
  };
  const mark = () => {
    let current = 0;
    sections.forEach((s, i) => { if (!s.hidden && s.getBoundingClientRect().top < 140) current = i; });
    links.forEach((a, i) => a.classList.toggle('on', i === current));
  };
  addEventListener('scroll', mark, { passive: true });
  mark();
}
