import { describe, expect, it } from 'vitest';
import { codePointToUtf16, groupBySection, riskOf, segment, spansOf } from './review';
import type { Catalog } from './types';

const catalog: Catalog = {
  catalog_version: 't',
  statuses: {},
  confidence_levels: ['high', 'medium', 'low'],
  sections: [{ id: 'b', label: 'Second' }, { id: 'a', label: 'First' }, { id: 'empty', label: 'Empty' }],
  fields: [
    { id: 'x', label: 'X', section: 'a', type: 'string' },
    { id: 'y', label: 'Y', section: 'b', type: 'coded', options: [{ code: 'p', label: 'P' }] },
  ],
};

describe('riskOf', () => {
  it('ranks by status first, then by the catalog order of confidence levels', () => {
    expect(riskOf(undefined, catalog)).toBe('unknown');
    expect(riskOf({ status: 'unknown' }, catalog)).toBe('unknown');
    expect(riskOf({ status: 'conflict' }, catalog)).toBe('conflict');
    expect(riskOf({ status: 'extracted', confidence: 'high' }, catalog)).toBe('high');
    expect(riskOf({ status: 'extracted', confidence: 'medium' }, catalog)).toBe('medium');
    expect(riskOf({ status: 'extracted', confidence: 'low' }, catalog)).toBe('low');
  });
});

describe('groupBySection', () => {
  it('follows catalog section order and drops empty sections', () => {
    expect(groupBySection(catalog).map((g) => g.label)).toEqual(['Second', 'First']);
  });
});

describe('offsets', () => {
  it('maps code-point offsets to UTF-16 indices', () => {
    const text = '😀 rash';
    const toUtf16 = codePointToUtf16(text);
    expect(text.slice(toUtf16(2), toUtf16(6))).toBe('rash');
  });

  it('cuts text into segments that know which fields cover them', () => {
    const text = 'Mrs M.K., a 54-year-old woman';
    const spans = spansOf(text, {
      x: { status: 'extracted', provenance: [{ quote: '54-year-old', start: 12, end: 23 }] },
      y: { status: 'extracted', provenance: [{ quote: '54-year-old woman', start: 12, end: 29 }] },
      z: { status: 'unknown' },
    });
    const segments = segment(text.length, spans);
    const covered = segments.filter((s) => s.fieldIds.length > 0).map((s) => [text.slice(s.start, s.end), s.fieldIds.sort()]);
    expect(covered).toEqual([['54-year-old', ['x', 'y']], [' woman', ['y']]]);
    expect(segments.map((s) => text.slice(s.start, s.end)).join('')).toBe(text);
  });
});
