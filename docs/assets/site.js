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

// Installer: open the tab of the visitor's system
const system = (navigator.userAgentData?.platform || navigator.platform || '') + navigator.userAgent;
const os = /android|iphone|ipad/i.test(system) ? 'macOS' : /win/i.test(system) ? 'Windows' : /linux|x11/i.test(system) ? 'Linux' : 'macOS';
document.querySelectorAll(`[data-os="${os}"]`).forEach(tab => tab.click());
document.querySelectorAll('.take').forEach(b => {
  const text = b.textContent;
  b.onclick = () => navigator.clipboard.writeText(b.closest('.command').querySelector('code').textContent).then(() => {
    b.textContent = b.dataset.done;
    setTimeout(() => { b.textContent = text; }, 1600);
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
  new IntersectionObserver((seen, watcher) => {
    if (!seen[0].isIntersecting) return;
    watcher.disconnect();
    Promise.all(frames.map(f => f.decode().catch(() => {}))).then(play);
  }, { threshold: .35 }).observe(stage);
}

// A link to a component opens it
const unfold = () => {
  const part = location.hash && document.getElementById(decodeURIComponent(location.hash.slice(1)))?.closest('details');
  if (part) part.open = true;
};
addEventListener('hashchange', unfold);
unfold();

// Guide: search and highlight the visible section
const search = document.querySelector('.toc input');
if (document.querySelector('.toc')) {
  const links = [...document.querySelectorAll('.toc a[href^="#"]')];
  const sections = links.map(a => document.getElementById(a.hash.slice(1)));
  const plain = s => s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
  const text = sections.map(s => plain(s.textContent));
  const parts = [...document.querySelectorAll('.shelf details')].map(d => [d, plain(d.textContent)]);
  if (search) search.oninput = () => {
    const words = plain(search.value).split(/\s+/).filter(Boolean);
    sections.forEach((s, i) => { s.hidden = links[i].hidden = !words.every(w => text[i].includes(w)); });
    // Open the components that match, unless there are too many.
    const found = parts.filter(([, own]) => words.length && words.every(w => own.includes(w))).map(([d]) => d);
    parts.forEach(([d]) => { d.open = found.length < 6 && found.includes(d); });
    document.querySelectorAll('.toc b, .part').forEach(e => { e.hidden = words.length > 0; });
  };
  const mark = () => {
    // A page that begins before its first section has none.
    let current = search ? 0 : -1;
    sections.forEach((s, i) => { if (!s.hidden && s.getBoundingClientRect().top < 140) current = i; });
    links.forEach((a, i) => a.classList.toggle('on', i === current));
    document.querySelector('.contents i').textContent = links[current]?.textContent ?? '';
    if (current < 0) return;
    // The list is longer than the window: keep the current section in view.
    const toc = document.querySelector('.toc'), a = links[current].getBoundingClientRect(), box = toc.getBoundingClientRect();
    if (toc.scrollHeight > toc.clientHeight && (a.top < box.top || a.bottom > box.bottom)) toc.scrollTop += a.top - box.top - box.height / 2;
  };
  addEventListener('scroll', mark, { passive: true });

  // On a phone, the contents are a panel that comes from the left
  const root = document.documentElement, opener = document.querySelector('.contents'), panel = document.querySelector('.toc');
  root.classList.add('js');
  const show = open => {
    if (open === root.classList.contains('panel')) return;
    root.classList.toggle('panel', open);
    opener.setAttribute('aria-expanded', open);
    // Closing it gives the focus back, except when it goes to a section.
    if (open) panel.querySelector('.on')?.scrollIntoView({ block: 'center' });
    (open ? panel.querySelector('.shut') : opener).focus({ preventScroll: true });
  };
  opener.onclick = () => show(true);
  // A result was chosen: bring back the rest of the guide around it.
  panel.querySelector('nav').addEventListener('click', e => { if (search?.value && root.classList.contains('panel') && e.target.closest('a')) { search.value = ''; search.oninput(); } });
  document.addEventListener('click', e => { if (root.classList.contains('panel') && (e.target.closest('.shut, .toc a') || !e.target.closest('.toc, .contents'))) show(false); });
  addEventListener('keydown', e => { if (e.key === 'Escape') show(false); });
  matchMedia('(max-width: 1100px)').addEventListener('change', () => show(false));
  let touch = 0;
  panel.addEventListener('touchstart', e => { touch = e.touches[0].clientX; }, { passive: true });
  panel.addEventListener('touchend', e => { if (e.changedTouches[0].clientX < touch - 60) show(false); }, { passive: true });
  mark();
}
