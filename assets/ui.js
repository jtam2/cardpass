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
let exporting = false;
let retryCapture = null;
let observer;

window.nativeMessage = (message) => { statusLine.textContent = message; };

function element(tag, label, className) {
  const node = document.createElement(tag);
  if (label) node.textContent = label;
  if (className) node.className = className;
  return node;
}

function button(parent, label, act, { disabled = false, pressed, primary = false } = {}) {
  const node = element('button', label, primary ? 'primary' : '');
  node.type = 'button';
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

function startCapture(batch, side, index, operation) {
  capturing = true;
  window.nativeMessage('Take the photo in the camera, then confirm it to return to CardPass.');
  render();
  native.capture(JSON.stringify({ batch: batch.id, side, index, operation }));
}

window.receiveCapture = (payload) => {
  if (loadFailed) return;
  const capture = JSON.parse(payload);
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

window.captureIdle = () => { capturing = false; render(); };
window.exportBusy = () => { exporting = true; render(); };
window.exportIdle = () => { exporting = false; render(); };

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
  const capture = element('div', '', 'capture');
  button(capture, `Capture next ${side}`, () => startCapture(batch, side, photos.length, 'insert'), { disabled: blocked, primary: true });
  main.append(capture);
  for (const [index, item] of photos.entries()) {
    const row = element('article', '', 'slot');
    row.append(photo(item.file, `${side === 'front' ? 'Front' : 'Back'} ${index + 1}`));
    const actions = element('div', '', 'actions');
    button(actions, 'Retake', () => startCapture(batch, side, index, 'retake'), { disabled: blocked });
    button(actions, 'Insert before', () => startCapture(batch, side, index, 'insert'), { disabled: blocked });
    const remove = button(actions, 'Remove extra', () => {
      const dialog = element('dialog');
      dialog.setAttribute('aria-label', `Remove ${side} ${index + 1}`);
      dialog.append(element('p', `Remove ${side} ${index + 1} from this batch? The original stays on this phone.`));
      const choices = element('div', '', 'actions');
      button(choices, 'Cancel', () => dialog.close()).autofocus = true;
      button(choices, 'Remove photo', () => {
        if (update(CardPass.change(batch, side, index, 'remove'))) {
          dialog.close();
          render();
        } else {
          dialog.close();
        }
      });
      dialog.append(choices);
      dialog.addEventListener('close', () => {
        dialog.remove();
        if (remove.isConnected) remove.focus();
      }, { once: true });
      row.append(dialog);
      dialog.showModal();
    }, { disabled: blocked });
    row.append(actions);
    main.append(row);
  }
}

function renderReview(batch, blocked) {
  main.append(element('p', 'Use three distinguishable cards to check your setup. Choose the order that puts each card’s own front and back together.'));
  const orders = element('div', '', 'actions');
  for (const [order, label] of [['same', 'Same order'], ['reverse', 'Reversed order']]) {
    button(orders, label, () => {
      if (update(CardPass.choose(batch, order))) render();
    }, { pressed: batch.order === order, disabled: blocked });
  }
  main.append(orders);
  if (batch.front.length !== batch.back.length) {
    main.append(element('p', 'Counts differ. Insert missing photos or remove extras before exporting.', 'warning'));
  } else if (!batch.front.length || !batch.order) {
    main.append(element('p', 'Capture both sides and choose the pairing order.'));
  }
  const pairs = CardPass.pairs(batch);
  for (const [index, pair] of pairs.entries()) {
    const row = element('article', '', 'slot');
    const images = element('div', '', 'photos');
    images.append(photo(pair.front, 'Front'), photo(pair.back, 'Back'));
    row.append(element('p', `Card ${index + 1} · ${pair.id}`), images);
    main.append(row);
  }
  const actions = element('div', '', 'actions');
  button(actions, batch.reviewed ? 'Pairs confirmed' : 'Confirm all pairs match', () => {
    if (update(CardPass.confirm(batch))) render();
  }, { disabled: blocked || !pairs.length || batch.reviewed, primary: true });
  for (const [save, label] of [[true, 'Save ZIP'], [false, 'Share ZIP']]) {
    button(actions, label, () => {
      const items = CardPass.exportPairs(batch);
      exporting = true;
      window.nativeMessage('Preparing ZIP…');
      render();
      native.export(JSON.stringify(items), save);
    }, { disabled: blocked || !pairs.length || !batch.reviewed });
  }
  main.append(actions);
}

function render() {
  observer?.disconnect();
  observer = new IntersectionObserver((entries) => {
    for (const { target, isIntersecting } of entries) {
      if (isIntersecting && !target.hasAttribute('src')) {
        const source = native.thumbnail(target.dataset.file);
        if (source) target.src = source;
        else target.alt += ' — preview unavailable';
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
  if (retryCapture) button(main, 'Retry saving captured photo', () => window.receiveCapture(retryCapture));
  if (view === 'list' || !batch) {
    main.append(element('h2', 'Batches'));
    button(main, 'New batch', () => {
      const bytes = crypto.getRandomValues(new Uint8Array(16));
      const id = Array.from(bytes, (value) => value.toString(16).padStart(2, '0')).join('');
      const created = CardPass.batch(id, `Batch ${state.batches.length + 1}`);
      if (persist({ active: id, batches: [...state.batches, created] })) show('front');
    }, { disabled: blocked, primary: true });
    for (const item of state.batches.slice().reverse()) {
      const row = element('div', '', 'slot');
      button(row, `${item.name} · ${item.front.length} fronts · ${item.back.length} backs`, () => select(item.id, 'front'), { disabled: blocked });
      main.append(row);
    }
    return;
  }
  const nav = element('nav');
  button(nav, 'Batches', () => select(null, 'list'), { disabled: blocked });
  button(nav, `Fronts (${batch.front.length})`, () => show('front'), { disabled: blocked, pressed: view === 'front' });
  button(nav, `Backs (${batch.back.length})`, () => show('back'), { disabled: blocked, pressed: view === 'back' });
  button(nav, 'Review', () => show('review'), { disabled: blocked, pressed: view === 'review' });
  main.append(element('h2', batch.name), nav);
  if (view === 'review') renderReview(batch, blocked);
  else renderCapture(batch, blocked);
}

render();
