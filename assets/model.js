'use strict';

const CardPass = (() => {
  function batch(id, name) {
    return { id, name, front: [], back: [], order: null, reviewed: false };
  }

  function change(batch, side, index, operation, file) {
    if (side !== 'front' && side !== 'back') throw new Error('Choose a capture side.');
    const photos = batch[side].slice();
    if (!Number.isInteger(index) || index < 0 || index > photos.length) throw new Error('Invalid position.');
    if (operation === 'insert') {
      photos.splice(index, 0, { id: file.slice(0, -4), file });
    } else {
      if (!photos[index]) throw new Error('That position is empty.');
      if (operation === 'retake') photos[index] = { ...photos[index], file };
      else if (operation === 'remove') photos.splice(index, 1);
      else throw new Error('Invalid capture operation.');
    }
    return { ...batch, [side]: photos, reviewed: false };
  }

  function choose(batch, order) {
    if (order !== 'same' && order !== 'reverse') throw new Error('Choose a pairing order.');
    return order === batch.order ? batch : { ...batch, order, reviewed: false };
  }

  function pairs(batch) {
    if (!batch.order || !batch.front.length || batch.front.length !== batch.back.length) return [];
    return batch.front.map((front, index) => {
      const backIndex = batch.order === 'reverse' ? batch.back.length - index - 1 : index;
      return { id: front.id, front: front.file, back: batch.back[backIndex].file };
    });
  }

  function confirm(batch) {
    if (!pairs(batch).length) throw new Error('Both sides need equal, nonzero counts and a pairing order.');
    return { ...batch, reviewed: true };
  }

  function exportPairs(batch) {
    const result = pairs(batch);
    if (!batch.reviewed || !result.length) throw new Error('Review and confirm the pairs before exporting.');
    return result;
  }

  return { batch, change, choose, pairs, confirm, exportPairs };
})();

if (typeof module !== 'undefined') module.exports = CardPass;
