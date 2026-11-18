import assert from 'node:assert/strict';
import { test } from 'node:test';
import { inflateRawSync } from 'node:zlib';
import { AssistantService, SYSTEM_PROMPT, TOOLS, parseAssistantRequest, toolsFor } from '../src/assistant.js';
import { AssistantStore } from '../src/assistant-store.js';
import { AnnouncementStore } from '../src/announcements.js';
import { buildServer } from '../src/server.js';
import { SLIDE_LIMITS, buildPptx, cleanText, parseSlidesRequest, slidesFileName } from '../src/slides.js';
import { testConfig } from './helpers.js';

const INSTALL = 'a1b2c3d4-e5f6-4711-8888-123456789abc';

const deck = {
  title: 'Die Zelle',
  subtitle: 'Biologie 9b',
  theme: 'forest',
  slides: [
    { title: 'Aufbau', bullets: ['Zellkern', 'Zellmembran & Plasma'], notes: 'Langsam erklären' },
    { title: 'Teil 2', layout: 'section' },
  ],
};

/** The names and bodies of the entries of a zip (the .pptx is stored with deflate). */
function zipEntries(buffer) {
  const entries = new Map();
  let offset = 0;
  while (offset + 30 <= buffer.length && buffer.readUInt32LE(offset) === 0x04034b50) {
    const method = buffer.readUInt16LE(offset + 8);
    const compressed = buffer.readUInt32LE(offset + 18);
    const nameLength = buffer.readUInt16LE(offset + 26);
    const extraLength = buffer.readUInt16LE(offset + 28);
    const name = buffer.toString('utf8', offset + 30, offset + 30 + nameLength);
    const start = offset + 30 + nameLength + extraLength;
    const raw = buffer.subarray(start, start + compressed);
    entries.set(name, method === 8 ? inflateRawSync(raw).toString('utf8') : raw.toString('utf8'));
    offset = start + compressed;
  }
  return entries;
}

test('a valid deck is accepted and normalised', () => {
  const parsed = parseSlidesRequest({ ...deck, slides: [{ title: '  Aufbau  ', bullets: ['a', '', 'b'] }] });
  assert.deepEqual(parsed.value.slides[0], { title: 'Aufbau', bullets: ['a', 'b'], notes: undefined, layout: 'bullets' });
  assert.equal(parseSlidesRequest({ title: 'T', slides: [{ title: 'S' }] }).value.theme, 'daybreak');
});

test('bad decks are refused with a code', () => {
  const code = (body) => parseSlidesRequest(body).error;
  assert.equal(code(null), 'bad_request');
  assert.equal(code({ slides: [{ title: 'S' }] }), 'bad_title');
  assert.equal(code({ title: 'T' }), 'no_slides');
  assert.equal(code({ title: 'T', slides: [] }), 'no_slides');
  assert.equal(code({ title: 'T', theme: 'neon', slides: [{ title: 'S' }] }), 'bad_theme');
  assert.equal(code({ title: 'T', slides: Array.from({ length: SLIDE_LIMITS.maxSlides + 1 }, () => ({ title: 'S' })) }), 'too_many_slides');
  assert.equal(code({ title: 'T', slides: [{ title: '' }] }), 'bad_slide');
  assert.equal(code({ title: 'T', slides: [{ title: 'S', layout: 'image' }] }), 'bad_slide');
  assert.equal(code({ title: 'T', slides: [{ title: 'S', bullets: 'x' }] }), 'bad_slide');
  assert.equal(code({ title: 'T', slides: [{ title: 'S', bullets: Array(SLIDE_LIMITS.maxBullets + 1).fill('x') }] }), 'bad_slide');
  assert.equal(code({ title: 'T', slides: [{ title: 'S', bullets: ['x'.repeat(SLIDE_LIMITS.maxBulletChars + 1)] }] }), 'bad_slide');
});

test('characters XML cannot carry are removed', () => {
  assert.equal(cleanText('a\u0000b\u0008c\u000bd\u001fe\ud800f'), 'abcdef');
  assert.equal(cleanText('Tab\tand\r\nline'), 'Tab\tand\nline');
  assert.equal(parseSlidesRequest({ title: 'T\u0001', slides: [{ title: 'S\u0002' }] }).value.title, 'T');
});

test('the file name is safe', () => {
  assert.equal(slidesFileName('Die Zelle: Aufbau & Funktion'), 'Die-Zelle-Aufbau-Funktion.pptx');
  assert.equal(slidesFileName('Übung "x"\n'), 'Ubung-x.pptx');
  assert.equal(slidesFileName('???'), 'Daybreak-slides.pptx');
});

test('the pptx is a zip with a title slide, every slide and escaped text', async () => {
  const file = await buildPptx(parseSlidesRequest({ ...deck, title: 'Zelle <&> Co' }).value);
  assert.equal(file.subarray(0, 2).toString(), 'PK');
  const entries = zipEntries(file);
  assert.ok(entries.has('[Content_Types].xml'));
  assert.ok(entries.has('ppt/presentation.xml'));
  const slides = [...entries.keys()].filter((name) => /^ppt\/slides\/slide\d+\.xml$/.test(name));
  assert.equal(slides.length, 3, 'title slide plus two');
  const all = slides.map((name) => entries.get(name)).join('');
  assert.ok(all.includes('Zelle &lt;&amp;&gt; Co'));
  assert.ok(all.includes('Zellmembran &amp; Plasma'));
  assert.ok([...entries.keys()].some((name) => name.startsWith('ppt/notesSlides/notesSlide')), 'speaker notes');
});

async function setup({ withAssistant = true } = {}) {
  const config = await testConfig({ openRouterApiKey: withAssistant ? 'sk-or-test' : '', openRouterUrl: 'https://openrouter.test/api/v1' });
  const store = new AssistantStore({ config });
  const notices = new AnnouncementStore({ config });
  const assistant = new AssistantService({ config, store, support: { isPaid: async () => false }, notices, fetchImpl: async () => new Response('{}') });
  const { app } = buildServer({ config: { ...config, adminToken: 'admin-secret' }, releases: {}, apks: {}, announcements: notices, assistant, assistantStore: store });
  return app;
}

const slidesPost = (app, payload, headers = { 'x-daybreak-install': INSTALL }) =>
  app.inject({ method: 'POST', url: '/v1/slides', payload, headers });

test('POST /v1/slides answers the pptx with its headers', async () => {
  const app = await setup();
  const response = await slidesPost(app, deck);
  assert.equal(response.statusCode, 200);
  assert.equal(response.headers['content-type'], 'application/vnd.openxmlformats-officedocument.presentationml.presentation');
  assert.equal(response.headers['content-disposition'], 'attachment; filename="Die-Zelle.pptx"');
  assert.equal(response.headers['cache-control'], 'no-store');
  assert.equal(response.rawPayload.subarray(0, 2).toString(), 'PK');
});

test('POST /v1/slides refuses what it must', async () => {
  const app = await setup();
  assert.equal((await slidesPost(app, deck, {})).statusCode, 400);
  assert.equal((await slidesPost(app, deck, {})).json().error, 'no_install_id');
  const bad = await slidesPost(app, { title: 'T', slides: [] });
  assert.equal(bad.statusCode, 400);
  assert.equal(bad.json().error, 'no_slides');
  const off = await setup({ withAssistant: false });
  assert.equal((await slidesPost(off, deck)).statusCode, 404);
});

test('POST /v1/slides is rate limited per IP', async () => {
  const app = await setup();
  let last;
  for (let index = 0; index < 21; index += 1) last = await slidesPost(app, { title: 'T', slides: [] });
  assert.equal(last.statusCode, 429);
  assert.equal(last.headers['retry-after'], '60');
});

test('the assistant offers create_slides and accepts it in a replayed chat', () => {
  const tool = TOOLS.find((entry) => entry.name === 'create_slides');
  assert.deepEqual(tool.parameters.required, ['title', 'slides']);
  assert.ok(toolsFor(false).some((entry) => entry.name === 'create_slides'), 'not tied to live previews');
  assert.ok(SYSTEM_PROMPT.includes('create_slides'));
  const parsed = parseAssistantRequest({
    language: 'de',
    today: '2026-11-09',
    context: 'x',
    messages: [
      { role: 'user', text: 'Mach Folien' },
      { role: 'assistant', text: '', toolCalls: [{ id: 'c1', name: 'create_slides', arguments: JSON.stringify(deck) }] },
      { role: 'tool', toolCallId: 'c1', content: 'Shown.' },
    ],
  });
  assert.equal(parsed.error, undefined);
});
