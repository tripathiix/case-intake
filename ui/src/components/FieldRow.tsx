import { forwardRef } from 'react';
import type { FieldDefinition, FieldResult, Review } from '../types';
import type { ReviewAction } from '../api';
import { displayValue, type Risk } from '../review';
import { FieldControl } from './FieldControl';

interface Props {
  field: FieldDefinition;
  result: FieldResult | undefined;
  risk: Risk;
  review: Review | undefined;
  selected: boolean;
  error: string | undefined;
  onSelect: () => void;
  onDecide: (action: ReviewAction) => void;
}

const RISK_BADGE: Record<Risk, string> = {
  conflict: 'Conflict',
  unknown: 'Not stated',
  low: 'Low',
  medium: 'Medium',
  high: 'High',
};

const DECISION_LABEL = { accepted: 'Accepted', rejected: 'Rejected', edited: 'Edited' } as const;

/**
 * One field: label, model status and confidence at a glance, a catalog-typed control, the note and quote count,
 * and the reviewer's decision. An edited value shows the model's value underneath for comparison.
 */
export const FieldRow = forwardRef<HTMLDivElement, Props>(function FieldRow(
  { field, result, risk, review, selected, error, onSelect, onDecide }, ref) {
  const quotes = result?.provenance?.length ?? 0;
  const edited = review?.decision === 'edited';
  const value = edited ? review.value : result?.value;
  const decision = review?.decision;
  const hint = !result?.note && risk === 'unknown' ? 'The document does not state this.' : null;

  return (
    <div ref={ref} className={`field risk-${risk}${selected ? ' selected' : ''}${decision ? ` decided decided-${decision}` : ''}`}
         onClick={onSelect} onFocusCapture={onSelect} data-risk={risk} aria-current={selected}>
      <div className="field-head">
        <label className="field-label" htmlFor={`control-${field.id}`}>{field.label}</label>
        <span className="badges">
          {decision && <span className={`badge badge-${decision}`}>{DECISION_LABEL[decision]}</span>}
          <span className={`badge badge-${risk}`} title={`Model: ${result?.status ?? 'unknown'}`}>{RISK_BADGE[risk]}</span>
        </span>
      </div>

      <FieldControl field={field} value={value} onCommit={(v) => onDecide({ decision: 'edited', value: v })} />

      {edited && result?.status === 'extracted' && (
        <p className="model-value">Model said: <s>{displayValue(field, result.value)}</s></p>
      )}
      {risk === 'conflict' && result?.note && <p className="conflict-box">{result.note}</p>}
      {error && <p className="field-error" role="alert">{error}</p>}

      <div className="field-foot">
        {risk !== 'conflict' && (result?.note || hint) && <p className="note">{result?.note ?? hint}</p>}
        {quotes > 0 && <span className="quote-count">{quotes === 1 ? '1 quote' : `${quotes} quotes`}</span>}
        <span className="actions" onClick={(e) => e.stopPropagation()}>
          {decision ? (
            <button type="button" className="action action-undo" onClick={() => onDecide({ decision: 'pending' })}
                    title="Undo (u)">Undo</button>
          ) : (
            <>
              <button type="button" className="action action-accept" onClick={() => onDecide({ decision: 'accepted' })}
                      title="Accept (a)" aria-label={`Accept ${field.label}`}>✓ Accept</button>
              <button type="button" className="action action-reject" onClick={() => onDecide({ decision: 'rejected' })}
                      title="Reject (r)" aria-label={`Reject ${field.label}`}>✕ Reject</button>
            </>
          )}
        </span>
      </div>
    </div>
  );
});
