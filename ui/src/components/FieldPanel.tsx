import { useEffect, useRef } from 'react';
import type { CaseResult, Catalog } from '../types';
import { groupBySection, needsAttention, riskOf, type Risk } from '../review';
import { FieldRow } from './FieldRow';

interface Props {
  catalog: Catalog;
  caseResult: CaseResult;
  selectedFieldId: string | null;
  attentionOnly: boolean;
  edits: Record<string, unknown>;
  onToggleAttention: () => void;
  onSelect: (fieldId: string) => void;
  onEdit: (fieldId: string, value: unknown) => void;
}

const SUMMARY: { risk: Risk; label: string }[] = [
  { risk: 'conflict', label: 'conflict' },
  { risk: 'unknown', label: 'not stated' },
  { risk: 'low', label: 'low' },
  { risk: 'medium', label: 'medium' },
];

/** The fields of one case, grouped by catalog section, with a risk summary and a "needs attention" filter. */
export function FieldPanel({ catalog, caseResult, selectedFieldId, attentionOnly, edits, onToggleAttention, onSelect, onEdit }: Props) {
  const rows = useRef<Record<string, HTMLDivElement | null>>({});
  const counts: Record<Risk, number> = { conflict: 0, unknown: 0, low: 0, medium: 0, high: 0 };
  for (const f of catalog.fields) counts[riskOf(caseResult.fields[f.id], catalog)]++;
  const attention = counts.conflict + counts.unknown + counts.low + counts.medium;

  useEffect(() => {
    if (selectedFieldId) rows.current[selectedFieldId]?.scrollIntoView?.({ block: 'nearest' });
  }, [selectedFieldId]);

  return (
    <section className="fields" aria-label="Extracted fields">
      <div className="summary">
        <div className="summary-counts">
          {SUMMARY.filter((s) => counts[s.risk] > 0).map((s) => (
            <span key={s.risk} className={`count count-${s.risk}`}><b>{counts[s.risk]}</b> {s.label}</span>
          ))}
          <span className="count count-high"><b>{counts.high}</b> confident</span>
        </div>
        <button type="button" className="toggle" aria-pressed={attentionOnly} onClick={onToggleAttention}
                disabled={attention === 0}>
          Needs attention · {attention}
        </button>
      </div>

      {groupBySection(catalog).map((section) => {
        const visible = section.fields.filter((f) => !attentionOnly || needsAttention(riskOf(caseResult.fields[f.id], catalog)));
        if (visible.length === 0) return null;
        return (
          <div key={section.id} className="section">
            <h3 className="section-title">{section.label}</h3>
            {visible.map((f) => {
              const result = caseResult.fields[f.id];
              const edited = Object.prototype.hasOwnProperty.call(edits, f.id);
              return (
                <FieldRow key={f.id} ref={(el) => { rows.current[f.id] = el; }}
                          field={f} result={result} risk={riskOf(result, catalog)}
                          selected={f.id === selectedFieldId} edited={edited}
                          value={edited ? edits[f.id] : result?.value}
                          onSelect={() => onSelect(f.id)} onEdit={(v) => onEdit(f.id, v)} />
              );
            })}
          </div>
        );
      })}
      {attentionOnly && attention === 0 && <p className="muted pad">Nothing needs attention in this case.</p>}
    </section>
  );
}
