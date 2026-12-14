import type { Catalog, FieldDefinition, FieldResult, Provenance } from './types';

/**
 * Pure helpers for the review screen. Everything is derived from the catalog and the output;
 * nothing here knows a field id.
 */

export type Risk = 'conflict' | 'unknown' | 'low' | 'medium' | 'high';

/**
 * How much a field needs the reviewer. Confidence levels are read from the catalog: its first level is
 * the confident one, any other level needs a look.
 */
export function riskOf(field: FieldResult | undefined, catalog: Catalog): Risk {
  if (!field || field.status === 'unknown') return 'unknown';
  if (field.status === 'conflict') return 'conflict';
  const levels = catalog.confidence_levels;
  const level = field.confidence ?? levels[0];
  if (level === levels[0]) return 'high';
  return level === levels[levels.length - 1] ? 'low' : 'medium';
}

export function needsAttention(risk: Risk): boolean {
  return risk !== 'high';
}

export interface SectionGroup {
  id: string;
  label: string;
  fields: FieldDefinition[];
}

/** Fields grouped by catalog section, both in catalog order. Sections without fields are left out. */
export function groupBySection(catalog: Catalog): SectionGroup[] {
  return catalog.sections
    .map((s) => ({ id: s.id, label: s.label, fields: catalog.fields.filter((f) => f.section === s.id) }))
    .filter((g) => g.fields.length > 0);
}

/** Field order as the reviewer walks it: section by section. */
export function orderedFields(catalog: Catalog): FieldDefinition[] {
  return groupBySection(catalog).flatMap((g) => g.fields);
}

/**
 * Offsets in the output count Unicode code points; JavaScript strings index UTF-16 units.
 * Returns a function that maps a code-point offset to a UTF-16 index in `text`.
 */
export function codePointToUtf16(text: string): (offset: number) => number {
  const map: number[] = [];
  let utf16 = 0;
  for (const ch of text) {
    map.push(utf16);
    utf16 += ch.length;
  }
  map.push(utf16);
  return (offset) => map[Math.max(0, Math.min(offset, map.length - 1))];
}

export interface Span {
  start: number;
  end: number;
  fieldId: string;
}

export interface Segment {
  start: number;
  end: number;
  fieldIds: string[];
}

/** Spans of every extracted field of a case, in UTF-16 indices. */
export function spansOf(text: string, fields: Record<string, FieldResult>): Span[] {
  const toUtf16 = codePointToUtf16(text);
  const spans: Span[] = [];
  for (const [fieldId, result] of Object.entries(fields)) {
    for (const p of result.provenance ?? ([] as Provenance[])) {
      const start = toUtf16(p.start);
      const end = toUtf16(p.end);
      if (end > start) spans.push({ start, end, fieldId });
    }
  }
  return spans;
}

/** Cuts the text at every span boundary; each piece lists the fields whose quotes cover it. */
export function segment(textLength: number, spans: Span[]): Segment[] {
  const cuts = new Set<number>([0, textLength]);
  for (const s of spans) {
    cuts.add(s.start);
    cuts.add(s.end);
  }
  const points = [...cuts].filter((p) => p >= 0 && p <= textLength).sort((a, b) => a - b);
  const segments: Segment[] = [];
  for (let i = 0; i < points.length - 1; i++) {
    const start = points[i];
    const end = points[i + 1];
    const fieldIds = spans.filter((s) => s.start <= start && s.end >= end).map((s) => s.fieldId);
    segments.push({ start, end, fieldIds: [...new Set(fieldIds)] });
  }
  return segments;
}

/** A value as plain text, for summaries and accessible labels. */
export function displayValue(field: FieldDefinition, value: unknown): string {
  if (value === undefined || value === null) return '';
  const label = (code: unknown) => field.options?.find((o) => o.code === code)?.label ?? String(code);
  if (Array.isArray(value)) {
    return field.options ? value.map(label).join(', ') : value.join(', ');
  }
  return field.options ? label(value) : String(value);
}
