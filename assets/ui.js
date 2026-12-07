'use strict';

const native = window.CardPassNative;
const main = document.getElementById('main');
const statusLine = document.getElementById('status');
const saved = native.load();
let state;
let loadFailed = false;
try {
  state = saved ? JSON.parse(saved) : { active: null, batches: [] };
  if (!state || !Array.isArray(state.batches)) throw new Error('Invalid saved batch data');
} catch (error) {
  loadFailed = true;
}
let view = state?.active ? 'front' : 'list';
let capturing = false;
let waitingCamera = false;
let exporting = false;
let cancelSave = false;
let retryCapture = null;
let observer;

window.nativeMessage = (message) => { statusLine.textContent = message; statusLine.dataset.tone = /failed|could not|unavailable|interrupted/i.test(message) ? 'error' : 'info'; };

function element(tag, label, className) {
  const node = document.createElement(tag);
  if (label) node.textContent = label;
  if (className) node.className = className;
  return node;
}

function icon(name) {
  const paths = {
    cards: '<path d="M6 7V4a1 1 0 0 1 1-1h12a1 1 0 0 1 1 1v14"/><rect x="3" y="7" width="13" height="14" rx="2"/><path d="m7 16 2-3 3 4"/>',
    camera: '<path d="M8 5 10 3h4l2 2h4a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V6a1 1 0 0 1 1-1z"/><circle cx="12" cy="12" r="4"/>',
    back: '<path d="m14 5-7 7 7 7M7 12h14"/>',
    retake: '<path d="M4 10a8 8 0 1 1 1 7M4 4v6h6"/>',
    insert: '<path d="M12 5v14M5 12h14"/>',
    remove: '<path d="M5 7h14M9 7V4h6v3M7 7l1 14h8l1-14M10 10v7M14 10v7"/>',
    check: '<path d="m5 12 4 4L19 6"/>',
    save: '<path d="M12 3v12m-5-5 5 5 5-5M4 16v5h16v-5"/>',
    share: '<path d="M12 16V3m-5 5 5-5 5 5M5 13v8h14v-8"/>',
    info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v6M12 7v1"/>'
  };
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  svg.setAttribute('viewBox', '0 0 24 24'); svg.setAttribute('class', 'icon'); svg.setAttribute('aria-hidden', 'true');
  svg.innerHTML = paths[name] || paths.cards;
  return svg;
}

function button(parent, label, act, { disabled = false, pressed, primary = false } = {}) {
  const node = element('button', label, primary ? 'primary' : '');
  node.type = 'button';
  node.setAttribute('aria-label', label);
  node.disabled = disabled;
  if (pressed !== undefined) node.setAttribute('aria-pressed', String(pressed));
  node.addEventListener('click', act);
  parent.append(node);
  return node;
}

function persist(next) {
  if (!native.save(JSON.stringify(next))) {
    window.nativeMessage('Could not save batch progress. Free some storage and try again.');
    return false;
  }
  state = next;
  window.nativeMessage('');
  return true;
}

function update(batch) {
  return persist({ ...state, batches: state.batches.map((item) => item.id === batch.id ? batch : item) });
}

function select(active, nextView) {
  if (!persist({ ...state, active })) return;
  show(nextView);
}

function show(nextView) {
  view = nextView;
  render();
  window.scrollTo(0, 0);
}

function startCapture(batch, side, index, operation, continuous = false) {
  capturing = true;
  waitingCamera = true;
  window.nativeMessage(continuous ? 'Opening your camera pass…' : 'Take the photo in the camera, then confirm it to return to CardPass.');
  render();
  native.capture(JSON.stringify({ batch: batch.id, side, index, operation, continuous }));
}

window.receiveCapture = (payload) => {
  if (loadFailed) return;
  const capture = JSON.parse(payload);
  waitingCamera = false;
  const batch = state.batches.find((item) => item.id === capture.batch);
  if (!batch) {
    window.nativeMessage('The photo was retained, but its batch could not be found.');
    return;
  }
  capturing = true;
  retryCapture = payload;
  if (!batch[capture.side].some((photo) => photo.file === capture.file)) {
    if (!update(CardPass.change(batch, capture.side, capture.index, capture.operation, capture.file))) {
      render();
      return;
    }
  }
  retryCapture = null;
  if (state.active === batch.id) view = capture.side;
  native.acknowledge(capture.file);
};

window.captureIdle = () => { capturing = false; waitingCamera = false; render(); };
window.captureFinishing = () => {
  capturing = true;
  waitingCamera = false;
  window.nativeMessage('Saving photo…');
  render();
};
window.capturePending = () => {
  capturing = true;
  waitingCamera = true;
  window.nativeMessage('A photo is still pending. Finish it in your camera, or cancel the pending capture here to retry.');
  render();
};
window.exportBusy = (canCancel = false) => { exporting = true; cancelSave = canCancel; render(); };
window.exportIdle = () => { exporting = false; cancelSave = false; render(); };

function photo(file, label) {
  const figure = element('figure');
  const image = element('img');
  image.alt = label;
  image.dataset.file = file;
  observer.observe(image);
  figure.append(image, element('figcaption', label));
  return figure;
}

function renderCapture(batch, blocked) {
  const side = view;
  const photos = batch[side];
  const heading = element('div', '', 'side-heading');
  heading.append(element('h3', side === 'front' ? 'Front pass' : 'Back pass'), element('span', `${photos.length} captured`, 'count-note'));
  main.append(heading, element('p', side === 'front' ? 'Photograph every front before turning the stack over.' : 'Keep the order of the backs as you feed the stack.', 'muted'));
  const capture = element('div', '', 'capture');
  const inner = element('div', '', 'capture-inner');
  const shutter = button(inner, `Capture next ${side}`, () => startCapture(batch, side, photos.length, 'insert', true), { disabled: blocked });
  shutter.prepend(icon('camera'));
  inner.append(element('p', `Next: ${side} ${String(photos.length + 1).padStart(2, '0')} · Stay in camera until you tap Done`, 'capture-note'));
  capture.append(inner); main.append(capture);
  if (!photos.length) {
    const empty = element('div', '', 'empty'); empty.append(icon('cards'), element('h3', `Your ${side} pass starts here`), element('p', 'Place the first card under your camera. Every capture keeps its place in the sequence.')); main.append(empty);
  }
  for (const [index, item] of photos.entries()) {
    const row = element('article', '', 'slot capture-slot');
    row.append(photo(item.file, `${side === 'front' ? 'Front' : 'Back'} ${index + 1}`));
    const info = element('div', '', 'slot-info');
    info.append(element('h3', `${side === 'front' ? 'Front' : 'Back'} ${String(index + 1).padStart(2, '0')}`));
    info.append(element('p', side === 'front' ? `ID ${item.id.slice(0, 8)}` : 'Back-pass position', 'id-small'));
    const retake = button(info, 'Retake', () => startCapture(batch, side, index, 'retake'), { disabled: blocked }); retake.classList.add('retake'); retake.prepend(icon('retake'));
    row.append(info);
    const actions = element('div', '', 'corrections');
    button(actions, 'Insert before', () => startCapture(batch, side, index, 'insert'), { disabled: blocked }).prepend(icon('insert'));
    const remove = button(actions, 'Remove extra', () => {
      const dialog = element('dialog');
      dialog.setAttribute('aria-label', `Remove ${side} ${index + 1}`);
      dialog.append(element('p', `Remove ${side} ${index + 1} from this batch? The original stays on this phone.`));
      const choices = element('div', '', 'actions');
      button(choices, 'Cancel', () => dialog.close()).autofocus = true;
      button(choices, 'Remove photo', () => {
        if (update(CardPass.change(batch, side, index, 'remove'))) { dialog.close(); render(); }
        else dialog.close();
      });
      dialog.append(choices);
      dialog.addEventListener('close', () => { dialog.remove(); if (remove.isConnected) remove.focus(); }, { once: true });
      row.append(dialog); dialog.showModal();
    }, { disabled: blocked });
    remove.prepend(icon('remove')); row.append(actions); main.append(row);
  }
}

function renderReview(batch, blocked) {
  main.append(element('h3', 'Match the two passes'), element('p', 'Use three distinguishable cards to check your stack order. Equal counts alone do not confirm a match.', 'review-intro'));
  const orders = element('div', '', 'order-control');
  for (const [order, label] of [['same', 'Same order'], ['reverse', 'Reversed order']]) {
    button(orders, label, () => { if (update(CardPass.choose(batch, order))) render(); }, { pressed: batch.order === order, disabled: blocked });
  }
  main.append(orders);
  if (batch.front.length !== batch.back.length) main.append(element('p', 'Counts differ. Insert missing photos or remove extras before exporting.', 'warning'));
  else if (!batch.front.length || !batch.order) main.append(element('p', 'Capture both sides and choose the pairing order.', 'muted'));
  const pairs = CardPass.pairs(batch);
  for (const [index, pair] of pairs.entries()) {
    const row = element('article', '', 'slot pair-slot');
    const head = element('div', '', 'pair-head'); head.append(element('h3', `Card ${String(index + 1).padStart(2, '0')}`));
    const details = element('details', '', 'id-details');
    const summary = element('summary', `ID ${pair.id.slice(0, 8)}`); summary.append(icon('info')); details.append(summary, element('code', pair.id)); head.append(details);
    const images = element('div', '', 'photos'); images.append(photo(pair.front, 'Front'), photo(pair.back, 'Back')); row.append(head, images); main.append(row);
  }
  const actions = element('div', '', 'review-actions');
  button(actions, batch.reviewed ? 'Pairs confirmed' : 'Confirm all pairs match', () => { if (update(CardPass.confirm(batch))) render(); }, { disabled: blocked || !pairs.length || batch.reviewed, primary: !batch.reviewed }).prepend(icon('check'));
  const exports = element('div', '', 'export-actions');
  for (const [save, label] of [[true, 'Save ZIP'], [false, 'Share ZIP']]) {
    button(exports, label, () => { const items = CardPass.exportPairs(batch); exporting = true; window.nativeMessage('Preparing ZIP…'); render(); native.export(JSON.stringify(items), save); }, { disabled: blocked || !pairs.length || !batch.reviewed, primary: save }).prepend(icon(save ? 'save' : 'share'));
  }
  actions.append(exports, element('p', batch.reviewed ? 'Separate front and back JPEGs. Originals stay on this phone.' : 'Check every pair before confirming. Any change requires a fresh review.', 'review-note')); main.append(actions);
}

function render() {
  observer?.disconnect();
  observer = new IntersectionObserver((entries) => {
    for (const { target, isIntersecting } of entries) {
      if (isIntersecting && !target.hasAttribute('src')) {
        const source = native.thumbnail(target.dataset.file);
        if (source) target.src = source;
        else { target.alt += ' — preview unavailable'; target.classList.add('unavailable'); }
      } else if (!isIntersecting) {
        target.removeAttribute('src');
      }
    }
  }, { rootMargin: '240px' });
  main.replaceChildren();
  if (loadFailed) {
    main.append(element('p', 'Saved batches could not be opened. Existing files were retained.', 'warning'));
    return;
  }
  const batch = state.batches.find((item) => item.id === state.active);
  const blocked = capturing || exporting;
  if (exporting && cancelSave) button(main, 'Cancel save', () => native.cancelExport());
  if (waitingCamera) button(main, 'Cancel pending capture', () => native.cancelCapture());
  if (retryCapture) button(main, 'Retry saving captured photo', () => window.receiveCapture(retryCapture));
  if (view === 'list' || !batch) {
    main.append(element('h2', 'Your batches'), element('p', 'One stack. Two passes. Every card paired.', 'muted'));
    const add = button(main, 'New batch', () => {
      const bytes = crypto.getRandomValues(new Uint8Array(16));
      const id = Array.from(bytes, (value) => value.toString(16).padStart(2, '0')).join('');
      const created = CardPass.batch(id, `Batch ${state.batches.length + 1}`);
      if (persist({ active: id, batches: [...state.batches, created] })) show('front');
    }, { disabled: blocked, primary: true }); add.classList.add('new-batch'); add.prepend(icon('insert'));
    if (!state.batches.length) { const empty = element('div', '', 'empty'); empty.append(icon('cards'), element('h3', 'Ready for your first stack'), element('p', 'Photograph all fronts, then all backs. Review the pairs and share the photos when you’re ready.')); main.append(empty); }
    for (const item of state.batches.slice().reverse()) {
      const row = button(main, `${item.name} · ${item.front.length} fronts · ${item.back.length} backs`, () => select(item.id, 'front'), { disabled: blocked });
      row.classList.add('batch-row'); row.replaceChildren(icon('cards'));
      const copy = element('span'); copy.append(element('span', item.name, 'batch-name'), element('span', `${item.front.length} fronts · ${item.back.length} backs`, 'batch-counts')); row.append(copy);
    }
    return;
  }
  const back = button(main, 'Batches', () => select(null, 'list'), { disabled: blocked }); back.classList.add('back-control'); back.prepend(icon('back'));
  main.append(element('h2', batch.name, 'batch-title'));
  const nav = element('nav', '', 'pass-nav'); nav.setAttribute('aria-label', 'Batch steps');
  button(nav, `Fronts (${batch.front.length})`, () => show('front'), { disabled: blocked, pressed: view === 'front' });
  button(nav, `Backs (${batch.back.length})`, () => show('back'), { disabled: blocked, pressed: view === 'back' });
  button(nav, 'Review', () => show('review'), { disabled: blocked, pressed: view === 'review' });
  main.append(nav);
  if (view === 'review') renderReview(batch, blocked);
  else renderCapture(batch, blocked);
}

render();
