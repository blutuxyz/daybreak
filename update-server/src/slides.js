import PptxGenJS from 'pptxgenjs';

/**
 * PowerPoint slides for the assistant's `create_slides` tool. The app keeps the deck as JSON in the chat
 * and posts it to `POST /v1/slides` only when the student taps Open or Share; the file is built in memory,
 * sent back and never stored. Nothing here fetches a URL or embeds an image.
 */

export const PPTX_MIME = 'application/vnd.openxmlformats-officedocument.presentationml.presentation';

export const SLIDE_LIMITS = Object.freeze({
  maxSlides: 30,
  maxTitleChars: 120,
  maxSubtitleChars: 160,
  maxBullets: 8,
  maxBulletChars: 240,
  maxNotesChars: 1500,
});

export const SLIDE_LAYOUTS = Object.freeze(['bullets', 'section']);

/** Colour themes (hex without #). The first one is the default and matches the app's accent. */
export const SLIDE_THEMES = Object.freeze({
  daybreak: { background: 'FFFFFF', surface: 'EEF3FF', accent: '3B6FE0', text: '1B1F2A', muted: '5B6475', onAccent: 'FFFFFF' },
  forest: { background: 'FFFFFF', surface: 'EAF5EC', accent: '2E7D4F', text: '17211A', muted: '56655B', onAccent: 'FFFFFF' },
  sunset: { background: 'FFFFFF', surface: 'FFF0E5', accent: 'D9552B', text: '2A1D17', muted: '6E5A50', onAccent: 'FFFFFF' },
  night: { background: '12151C', surface: '1D222C', accent: '7FA6FF', text: 'F1F3F8', muted: 'A3ACBD', onAccent: '12151C' },
});

const FONT = 'Calibri';

/** Text safe for XML 1.0 and PowerPoint: no control characters except tab and line breaks, no lone surrogates. */
export function cleanText(value) {
  return String(value)
    .replace(/\r\n?/g, '\n')
    .replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F￾￿]/g, '')
    .replace(/[\uD800-\uDBFF](?![\uDC00-\uDFFF])|(?<![\uD800-\uDBFF])[\uDC00-\uDFFF]/g, '')
    .trim();
}

function text(value, max) {
  if (typeof value !== 'string') return undefined;
  const cleaned = cleanText(value);
  return cleaned.length <= max ? cleaned : undefined;
}

/**
 * Checks and normalises a request body: `{ title, subtitle?, theme?, slides: [{ title, bullets?, notes?, layout? }] }`.
 * Returns `{ value }` or `{ error }` (a short code the route sends as `{ error }`).
 */
export function parseSlidesRequest(body) {
  if (!body || typeof body !== 'object') return { error: 'bad_request' };
  const title = text(body.title, SLIDE_LIMITS.maxTitleChars);
  if (!title) return { error: 'bad_title' };

  let subtitle;
  if (body.subtitle !== undefined && body.subtitle !== null && body.subtitle !== '') {
    subtitle = text(body.subtitle, SLIDE_LIMITS.maxSubtitleChars);
    if (subtitle === undefined) return { error: 'bad_title' };
  }

  const theme = body.theme === undefined || body.theme === null || body.theme === '' ? 'daybreak' : String(body.theme);
  if (!Object.hasOwn(SLIDE_THEMES, theme)) return { error: 'bad_theme' };

  if (!Array.isArray(body.slides) || body.slides.length === 0) return { error: 'no_slides' };
  if (body.slides.length > SLIDE_LIMITS.maxSlides) return { error: 'too_many_slides' };

  const slides = [];
  for (const raw of body.slides) {
    if (!raw || typeof raw !== 'object') return { error: 'bad_slide' };
    const slideTitle = text(raw.title, SLIDE_LIMITS.maxTitleChars);
    if (!slideTitle) return { error: 'bad_slide' };

    const layout = raw.layout === undefined || raw.layout === null || raw.layout === '' ? 'bullets' : String(raw.layout);
    if (!SLIDE_LAYOUTS.includes(layout)) return { error: 'bad_slide' };

    const bullets = [];
    if (raw.bullets !== undefined && raw.bullets !== null) {
      if (!Array.isArray(raw.bullets) || raw.bullets.length > SLIDE_LIMITS.maxBullets) return { error: 'bad_slide' };
      for (const item of raw.bullets) {
        const line = text(item, SLIDE_LIMITS.maxBulletChars);
        if (line === undefined) return { error: 'bad_slide' };
        if (line) bullets.push(line);
      }
    }

    let notes;
    if (raw.notes !== undefined && raw.notes !== null && raw.notes !== '') {
      notes = text(raw.notes, SLIDE_LIMITS.maxNotesChars);
      if (notes === undefined) return { error: 'bad_slide' };
    }
    slides.push({ title: slideTitle, bullets, notes, layout });
  }
  return { value: { title, subtitle, theme, slides } };
}

/** A file name for the download: letters, digits, dash and underscore only, never empty. */
export function slidesFileName(title) {
  const base = cleanText(title)
    .normalize('NFKD')
    .replace(/[̀-ͯ]/g, '')
    .replace(/[^A-Za-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 60);
  return `${base || 'Daybreak-slides'}.pptx`;
}

/** Bullet runs for one text box. pptxgenjs ends a paragraph at `breakLine`. */
function bulletRuns(bullets, color) {
  return bullets.map((line, index) => ({
    text: line,
    options: { bullet: { indent: 22 }, breakLine: index < bullets.length - 1, color, paraSpaceAfter: 8 },
  }));
}

/** Builds the .pptx in memory (16:9). Resolves to a Buffer. */
export async function buildPptx(deck) {
  const colors = SLIDE_THEMES[deck.theme] ?? SLIDE_THEMES.daybreak;
  const pres = new PptxGenJS();
  pres.layout = 'LAYOUT_16x9'; // 10 x 5.625 in
  pres.title = deck.title;
  pres.author = 'Daybreak';
  pres.company = 'Daybreak';

  const cover = pres.addSlide();
  cover.background = { color: colors.accent };
  cover.addText(deck.title, {
    x: 0.8, y: 1.6, w: 8.4, h: 1.6, fontFace: FONT, fontSize: 40, bold: true, color: colors.onAccent, valign: 'bottom', fit: 'shrink',
  });
  if (deck.subtitle) {
    cover.addText(deck.subtitle, {
      x: 0.8, y: 3.3, w: 8.4, h: 0.9, fontFace: FONT, fontSize: 20, color: colors.onAccent, valign: 'top', fit: 'shrink',
    });
  }

  deck.slides.forEach((slide, index) => {
    const page = pres.addSlide();
    page.background = { color: slide.layout === 'section' ? colors.surface : colors.background };
    if (slide.layout === 'section') {
      page.addShape(pres.ShapeType.rect, { x: 0.8, y: 2.0, w: 0.12, h: 1.4, fill: { color: colors.accent }, line: { color: colors.accent, width: 0 } });
      page.addText(slide.title, {
        x: 1.1, y: 1.9, w: 8.1, h: 1.6, fontFace: FONT, fontSize: 36, bold: true, color: colors.text, valign: 'middle', fit: 'shrink',
      });
      if (slide.bullets.length > 0) {
        page.addText(slide.bullets.join('\n'), {
          x: 1.1, y: 3.6, w: 8.1, h: 1.2, fontFace: FONT, fontSize: 18, color: colors.muted, valign: 'top', fit: 'shrink',
        });
      }
    } else {
      page.addShape(pres.ShapeType.rect, { x: 0, y: 0, w: 10, h: 0.12, fill: { color: colors.accent }, line: { color: colors.accent, width: 0 } });
      page.addText(slide.title, {
        x: 0.6, y: 0.4, w: 8.8, h: 1.0, fontFace: FONT, fontSize: 30, bold: true, color: colors.text, valign: 'middle', fit: 'shrink',
      });
      if (slide.bullets.length > 0) {
        page.addText(bulletRuns(slide.bullets, colors.text), {
          x: 0.6, y: 1.55, w: 8.8, h: 3.5, fontFace: FONT, fontSize: slide.bullets.length > 5 ? 18 : 22, valign: 'top', fit: 'shrink',
        });
      }
    }
    page.addText(String(index + 2), {
      x: 9.0, y: 5.15, w: 0.7, h: 0.3, fontFace: FONT, fontSize: 11, color: colors.muted, align: 'right',
    });
    if (slide.notes) page.addNotes(slide.notes);
  });

  const data = await pres.write({ outputType: 'nodebuffer' });
  return Buffer.from(data);
}
