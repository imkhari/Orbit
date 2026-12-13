const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const ts = require('typescript');

function load(file, modules) {
  const scope = { exports: {} };
  vm.runInNewContext(ts.transpileModule(fs.readFileSync(file, 'utf8'), {
    compilerOptions: { module: ts.ModuleKind.CommonJS, target: ts.ScriptTarget.ES2022, esModuleInterop: true },
  }).outputText, {
    exports: scope.exports, console,
    require: (name) => { if (name in modules) return modules[name]; throw Error(`Unexpected module: ${name}`); },
  });
  return scope.exports;
}

function setup() {
  const players = [];
  const { SoundscapeService: audio } = load('src/services/soundscape.ts', {
    'react-native': { Platform: { OS: 'android' } },
    'expo-audio': { createAudioPlayer: ({ uri }) => {
      const player = { uri, playing: false,
        play() { this.playing = true; }, pause() { this.playing = false; }, remove() { this.playing = false; } };
      players.push(player);
      return player;
    } },
  });
  const { useSettingsStore: store } = load('src/store/useSettingsStore.ts', {
    zustand: require('zustand'),
    'zustand/middleware': { persist: (init) => init, createJSONStorage: () => ({}) },
    '@react-native-async-storage/async-storage': {},
    '../services/soundscape': { SoundscapeService: audio },
  });
  return { store, audio, players, playing: () => players.filter((p) => p.playing) };
}

function delayFirstPlay(audio) {
  const play = audio.play;
  let release, entered;
  const started = new Promise((resolve) => { entered = resolve; });
  const gate = new Promise((resolve) => { release = resolve; });
  audio.play = async (...args) => {
    audio.play = play;
    entered();
    await gate;
    return play(...args);
  };
  return { started, release };
}

test('rapid double preview then stop never leaves an orphan audio player', async () => {
  const s = setup();
  await Promise.all([s.store.getState().toggleSoundscapePlaying(), s.store.getState().toggleSoundscapePlaying()]);
  assert.equal(s.playing().length, 0);
  assert.equal(s.store.getState().isSoundscapePlaying, false);
  await s.store.getState().toggleSoundscapePlaying();
  assert.equal(s.playing().length, 1);
  await s.store.getState().stopSoundscape();
  assert.equal(s.playing().length, 0);
});

test('stop requested during startup wins over the late play result', async () => {
  const s = setup(), gate = delayFirstPlay(s.audio);
  const start = s.store.getState().toggleSoundscapePlaying();
  await gate.started;
  const stop = s.store.getState().stopSoundscape();
  gate.release();
  await Promise.all([start, stop]);
  assert.equal(s.playing().length, 0);
  assert.equal(s.store.getState().isSoundscapePlaying, false);
});

test('changing sound during startup keeps only the latest selected sound', async () => {
  const s = setup(), gate = delayFirstPlay(s.audio);
  const start = s.store.getState().toggleSoundscapePlaying();
  await gate.started;
  const change = s.store.getState().setSoundscape('FOREST');
  gate.release();
  await Promise.all([start, change]);
  assert.equal(s.playing().length, 1);
  assert.match(s.playing()[0].uri, /forest_birds/);
  assert.equal(s.store.getState().soundscape, 'FOREST');
  assert.equal(s.store.getState().isSoundscapePlaying, true);
  await s.store.getState().setSoundscape('NONE');
  assert.equal(s.playing().length, 0);
  assert.equal(s.store.getState().isSoundscapePlaying, false);
});

test('failed playback stays stopped and permits another preview', async () => {
  const s = setup(), play = s.audio.play;
  s.audio.play = async () => false;
  await s.store.getState().toggleSoundscapePlaying();
  assert.equal(s.store.getState().isSoundscapePlaying, false);
  s.audio.play = play;
  await s.store.getState().toggleSoundscapePlaying();
  assert.equal(s.playing().length, 1);
  assert.equal(s.store.getState().isSoundscapePlaying, true);
});

test('a rejected audio command does not block later commands', async () => {
  const s = setup(), play = s.audio.play;
  s.audio.play = async () => { throw Error('Audio unavailable'); };
  await assert.rejects(s.store.getState().toggleSoundscapePlaying(), /Audio unavailable/);
  s.audio.play = play;
  await s.store.getState().toggleSoundscapePlaying();
  assert.equal(s.playing().length, 1);
  await s.store.getState().stopSoundscape();
  assert.equal(s.playing().length, 0);
});
