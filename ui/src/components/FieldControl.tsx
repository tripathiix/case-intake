import { useEffect, useState } from 'react';
import type { FieldDefinition } from '../types';

interface Props {
  field: FieldDefinition;
  value: unknown;
  /** Called when the reviewer settles on a value: at once for pickers, on Enter or leaving the field for typed input. */
  onCommit: (value: unknown) => void;
}

/** The input that matches a field's catalog type. Options, limits and labels all come from the catalog. */
export function FieldControl({ field, value, onCommit }: Props) {
  const id = `control-${field.id}`;
  switch (field.type) {
    case 'coded':
      return (
        <select id={id} className="control" aria-label={field.label} value={typeof value === 'string' ? value : ''}
                onChange={(e) => e.target.value && onCommit(e.target.value)}>
          <option value="" disabled>Not stated</option>
          {field.options?.map((o) => (
            <option key={o.code} value={o.code}>{o.label}</option>
          ))}
        </select>
      );
    case 'coded_multi': {
      const selected = Array.isArray(value) ? (value as string[]) : [];
      const toggle = (code: string) => {
        const next = selected.includes(code) ? selected.filter((c) => c !== code) : [...selected, code];
        if (next.length > 0) onCommit(next);
      };
      return (
        <div className="chips" role="group" aria-label={field.label}>
          {field.options?.map((o) => (
            <button key={o.code} type="button" className="chip" aria-pressed={selected.includes(o.code)}
                    onClick={(e) => { e.stopPropagation(); toggle(o.code); }}>
              {o.label}
            </button>
          ))}
        </div>
      );
    }
    case 'date':
      return (
        <input id={id} className="control" type="date" aria-label={field.label}
               value={typeof value === 'string' ? value : ''} onChange={(e) => e.target.value && onCommit(e.target.value)} />
      );
    case 'integer':
    case 'number':
      return (
        <TypedInput id={id} field={field} value={typeof value === 'number' ? String(value) : ''} numeric
                    onCommit={(text) => onCommit(Number(text))} />
      );
    case 'string':
      return <TypedInput id={id} field={field} value={typeof value === 'string' ? value : ''} onCommit={onCommit} />;
    case 'string_list':
      return <ListControl field={field} items={Array.isArray(value) ? (value as string[]) : []} onCommit={onCommit} />;
    default: {
      const unsupported: never = field.type;
      return <span className="muted">Unsupported type {String(unsupported)}</span>;
    }
  }
}

/** Text or number input that keeps a draft while typing and commits on Enter or blur, only when it changed. */
function TypedInput({ id, field, value, numeric, onCommit }: {
  id: string; field: FieldDefinition; value: string; numeric?: boolean; onCommit: (text: string) => void;
}) {
  const [draft, setDraft] = useState(value);
  useEffect(() => setDraft(value), [value]);
  const commit = () => {
    const text = draft.trim();
    if (text !== '' && text !== value) onCommit(text);
    else setDraft(value);
  };
  return (
    <input id={id} className={numeric ? 'control control-number' : 'control'} aria-label={field.label}
           type={numeric ? 'number' : 'text'} step={field.type === 'integer' ? 1 : 'any'}
           min={field.validation?.min} max={field.validation?.max}
           value={draft} placeholder="Not stated"
           onChange={(e) => setDraft(e.target.value)} onBlur={commit}
           onKeyDown={(e) => {
             if (e.key === 'Enter') { e.preventDefault(); commit(); }
             if (e.key === 'Escape') { setDraft(value); (e.target as HTMLInputElement).blur(); }
           }} />
  );
}

function ListControl({ field, items, onCommit }: { field: FieldDefinition; items: string[]; onCommit: (v: unknown) => void }) {
  const [draft, setDraft] = useState('');
  const add = () => {
    const item = draft.trim();
    if (item && !items.includes(item)) onCommit([...items, item]);
    setDraft('');
  };
  return (
    <div className="tags" aria-label={field.label}>
      {items.length === 0 && <span className="muted">None listed</span>}
      {items.map((item) => (
        <span key={item} className="tag">
          {item}
          <button type="button" aria-label={`Remove ${item}`} onClick={(e) => { e.stopPropagation(); onCommit(items.filter((i) => i !== item)); }}>×</button>
        </span>
      ))}
      <input className="tag-input" value={draft} placeholder="Add…" aria-label={`Add to ${field.label}`}
             onChange={(e) => setDraft(e.target.value)}
             onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); add(); } }} />
    </div>
  );
}
