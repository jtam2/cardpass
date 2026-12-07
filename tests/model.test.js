'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const model = require('../assets/model');

function capture(batch, side, label) {
  return model.change(batch, side, batch[side].length, 'insert', `${label}.jpg`);
}

function fixture(backs = ['a', 'b', 'c']) {
  let batch = model.batch('batch', 'Batch 1');
  for (const label of ['a', 'b', 'c']) batch = capture(batch, 'front', `${label}-front`);
  for (const label of backs) batch = capture(batch, 'back', `${label}-back`);
  return batch;
}

test('same and reversed order pair by position and require explicit review', () => {
  const batch = fixture(['c', 'b', 'a']);
  assert.deepEqual(model.pairs(batch), []);
  const same = model.choose(batch, 'same');
  assert.equal(model.pairs(same)[0].back, 'c-back.jpg');
  const reversed = model.choose(same, 'reverse');
  assert.deepEqual(model.pairs(reversed).map((pair) => pair.back), ['a-back.jpg', 'b-back.jpg', 'c-back.jpg']);
  assert.throws(() => model.exportPairs(reversed), /confirm/);
  const reviewed = model.confirm(reversed);
  assert.equal(model.exportPairs(reviewed).length, 3);
  assert.throws(() => model.exportPairs(model.choose(reviewed, 'same')), /confirm/);
  assert.equal(model.pairs(model.choose(fixture(), 'same'))[0].back, 'a-back.jpg');
});

test('retakes preserve positions and IDs, and missing and extra captures require correction', () => {
  const batch = model.confirm(model.choose(fixture(), 'same'));
  const retake = model.change(batch, 'front', 1, 'retake', 'replacement.jpg');
  assert.deepEqual(retake.front.map((photo) => photo.id), batch.front.map((photo) => photo.id));
  assert.deepEqual(retake.front.map((photo) => photo.file), ['a-front.jpg', 'replacement.jpg', 'c-front.jpg']);
  assert.throws(() => model.exportPairs(retake), /confirm/);
  const missing = model.change(retake, 'back', 1, 'remove');
  assert.throws(() => model.confirm(missing), /equal/);
  assert.throws(() => model.exportPairs(missing), /confirm/);
  const restored = model.change(missing, 'back', 1, 'insert', 'b-new-back.jpg');
  const extra = capture(model.confirm(restored), 'back', 'extra-back');
  assert.throws(() => model.exportPairs(extra), /confirm/);
  const corrected = model.change(extra, 'back', 3, 'remove');
  assert.deepEqual(model.pairs(corrected).map((pair) => pair.back), ['a-back.jpg', 'b-new-back.jpg', 'c-back.jpg']);
  assert.throws(() => model.exportPairs(corrected), /confirm/);
  assert.equal(model.exportPairs(model.confirm(corrected)).length, 3);
});

test('duplicate card identities depend on capture slots and survive serialization and repeated export', () => {
  let batch = model.batch('batch', 'Batch 1');
  batch = capture(batch, 'front', 'same-pokemon-copy-one');
  batch = capture(batch, 'front', 'same-pokemon-copy-two');
  batch = capture(batch, 'back', 'back-one');
  batch = JSON.parse(JSON.stringify(batch));
  assert.equal(batch.back.length, 1);
  batch = capture(batch, 'back', 'back-two');
  batch = model.confirm(model.choose(batch, 'same'));
  const first = model.exportPairs(batch);
  assert.notEqual(first[0].id, first[1].id);
  assert.deepEqual(model.exportPairs(JSON.parse(JSON.stringify(batch))), first);
  const retake = model.change(batch, 'front', 0, 'retake', 'new-front-one.jpg');
  assert.equal(model.exportPairs(model.confirm(retake))[0].id, first[0].id);
});
