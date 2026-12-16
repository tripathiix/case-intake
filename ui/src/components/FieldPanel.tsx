import { useEffect, useRef } from 'react';
import type { CaseResult, Catalog, Review } from '../types';
import type { ReviewAction } from '../api';
import { groupBySection, needsAttention, riskOf, type Risk } from '../review';
import { FieldRow } from './FieldRow';

interface Props {
  catalog: Catalog;
  caseResult: CaseResult;
  reviews: Record<string, Review>;
  errors: Record<string, string>;
  selectedFieldId: string | null;
  attentionOnly: boolean;
  onToggleAttention: () => void;
  onSelect: (fieldId: string) => void;
  onDecide: (fieldId: string, action: ReviewAction) => void;
}

const SUMMARY: { risk: Risk; label: string }[] = [
  { risk: 'conflict', label: 'conflict' },
  { risk: 'unknown', label: 'not stated' },
  { risk: 'low', label: 'low' },
  { risk: 'medium', label: 'medium' },
];

/**
 * The fields of one case, grouped by catalog section: review progress, a risk summary, and a "needs attention"
 * filter that shows the risky fields not yet reviewed, so the list shrinks as the reviewer works.
 */
export function FieldPanel({ catalog, caseResult, reviews, errors, selectedFieldId, attentionOnly, onToggleAttention, onSelect, onDecide }: Props) {
  const rows = useRef<Record<string, HTMLDivElement | null>>({});
  const counts: Record<Risk, number> = { conflict: 0, unknown: 0, low: 0, medium: 0, high: 0 };
  let open = 0;
  for (const f of catalog.fields) {
    const risk = riskOf(caseResult.fields[f.id], catalog);
    counts[risk]++;
    if (needsAttention(risk) && !reviews[f.id]) open++;
  }
  const total = catalog.fields.length;
  const reviewed = catalog.fields.filter((f) => reviews[f.id]).length;

  useEffect(() => {
    if (selectedFieldId) rows.current[selectedFieldId]?.scrollIntoView?.({ block: 'nearest' });
  }, [selectedFieldId]);

  return (
    <section className="fields" aria-label="Extracted fields">
      <div className="summary">
        <div className="progress" aria-label={`${reviewed} of ${total} fields reviewed`}>
          <div className="progress-text"><b>{reviewed}</b> of {total} reviewed</div>
          <div className="progress-track"><div className="progress-fill" style={{ width: `${(100 * reviewed) / total}%` }} /></div>
        </div>
        <div className="summary-row">
          <div className="summary-counts">
            {SUMMARY.filter((s) => counts[s.risk] > 0).map((s) => (
              <span key={s.risk} className={`count count-${s.risk}`}><b>{counts[s.risk]}</b> {s.label}</span>
            ))}
            <span className="count count-high"><b>{counts.high}</b> confident</span>
          </div>
          <button type="button" className="toggle" aria-pressed={attentionOnly} onClick={onToggleAttention}>
            Needs attention · {open}
          </button>
        </div>
      </div>

      {groupBySection(catalog).map((section) => {
        const visible = section.fields.filter((f) =>
          !attentionOnly || (needsAttention(riskOf(caseResult.fields[f.id], catalog)) && !reviews[f.id]));
        if (visible.length === 0) return null;
        return (
          <div key={section.id} className="section">
            <h3 className="section-title">{section.label}</h3>
            {visible.map((f) => {
              const result = caseResult.fields[f.id];
              return (
                <FieldRow key={f.id} ref={(el) => { rows.current[f.id] = el; }}
                          field={f} result={result} risk={riskOf(result, catalog)} review={reviews[f.id]}
                          selected={f.id === selectedFieldId} error={errors[f.id]}
                          onSelect={() => onSelect(f.id)} onDecide={(action) => onDecide(f.id, action)} />
              );
            })}
          </div>
        );
      })}
      {attentionOnly && open === 0 && <p className="all-clear">Nothing left that needs attention in this case.</p>}

      <footer className="shortcuts" aria-label="Keyboard shortcuts">
        <kbd>j</kbd><kbd>k</kbd> move <kbd>a</kbd> accept <kbd>r</kbd> reject <kbd>u</kbd> undo
      </footer>
    </section>
  );
}
