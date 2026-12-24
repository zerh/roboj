// Tabs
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
      const step = { ArrowRight: 1, ArrowLeft: -1 }[e.key];
      if (!step) return;
      e.preventDefault();
      const next = tabs[(i + step + tabs.length) % tabs.length];
      show(next);
      next.focus();
    };
  });
});

// Copy buttons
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

// Light and dark screens
const tour = document.querySelector('.tour');
if (tour) {
  const buttons = [...tour.querySelectorAll('.mode button')];
  const mode = night => {
    tour.classList.toggle('night', night);
    buttons.forEach((b, i) => b.setAttribute('aria-pressed', night === (i === 1)));
  };
  buttons.forEach((b, i) => { b.onclick = () => mode(i === 1); });
  mode(matchMedia('(prefers-color-scheme: dark)').matches);
}

// Home: type each line, then show what the simulator drew with the code so far
const stage = document.querySelector('.stage');
if (stage && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
  const lines = [...stage.querySelectorAll('.typed')];
  const frames = [...stage.querySelectorAll('.live img')];
  const touch = stage.querySelector('.touch');
  const status = stage.querySelector('.status span');
  const replay = stage.querySelector('.status button');
  const wait = ms => new Promise(done => setTimeout(done, ms));
  const show = n => frames.forEach((f, i) => f.classList.toggle('on', i === n));
  const play = async () => {
    replay.hidden = true;
    lines.forEach(l => l.classList.remove('go', 'done', 'next'));
    stage.classList.add('playing');
    status.textContent = '';
    show(0);
    await wait(700);
    for (let i = 0; i < lines.length; i++) {
      if (i) lines[i - 1].classList.add('next');
      status.textContent = stage.dataset.typing;
      lines[i].classList.add('go');
      await wait(lines[i].style.getPropertyValue('--n') * 24 + 250);
      lines[i].classList.add('done');
      status.textContent = stage.dataset.saved;
      show(i + 1);
      await wait(900);
    }
    touch.classList.add('on');
    await wait(320);
    show(4);
    touch.classList.remove('on');
    stage.classList.remove('playing');
    replay.hidden = false;
  };
  replay.onclick = play;
  stage.classList.add('playing');
  show(0);
  Promise.all(frames.map(f => f.decode().catch(() => {}))).then(play);
}

// Guide: search and highlight the visible section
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
