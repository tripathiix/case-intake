import { forwardRef } from 'react';
import type { FieldDefinition, FieldResult } from '../types';
import type { Risk } from '../review';
import { FieldControl } from './FieldControl';

interface Props {
  field: FieldDefinition;
  result: FieldResult | undefined;
  risk: Risk;
  selected: boolean;
  edited: boolean;
  value: unknown;
  onSelect: () => void;
  onEdit: (value: unknown) => void;
}

const BADGE: Record<Risk, string> = {
  conflict: 'Conflict',
  unknown: 'Not stated',
  low: 'Low',
  medium: 'Medium',
  high: 'High',
};

/** One field: label, status and confidence at a glance, a catalog-typed control, the note and quote count. */
export const FieldRow = forwardRef<HTMLDivElement, Props>(function FieldRow(
  { field, result, risk, selected, edited, value, onSelect, onEdit }, ref) {
  const quotes = result?.provenance?.length ?? 0;
  return (
    <div ref={ref} className={`field risk-${risk}${selected ? ' selected' : ''}${edited ? ' edited' : ''}`}
         onClick={onSelect} onFocusCapture={onSelect} data-risk={risk} aria-current={selected}>
      <div className="field-head">
        <label className="field-label" htmlFor={`control-${field.id}`}>{field.label}</label>
        <span className="badges">
          {edited && <span className="badge badge-edited">Edited</span>}
          <span className={`badge badge-${risk}`} title={result?.status}>{BADGE[risk]}</span>
        </span>
      </div>
      <FieldControl field={field} value={value} onChange={onEdit} />
      {(result?.note || quotes > 0) && (
        <div className="field-foot">
          {result?.note && <p className="note">{result.note}</p>}
          {quotes > 0 && <span className="quote-count">{quotes === 1 ? '1 quote' : `${quotes} quotes`}</span>}
        </div>
      )}
    </div>
  );
});
