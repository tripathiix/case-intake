import { useState } from 'react';
import type { FieldDefinition } from '../types';

interface Props {
  field: FieldDefinition;
  value: unknown;
  onChange: (value: unknown) => void;
}

/** The input that matches a field's catalog type. Options, limits and labels all come from the catalog. */
export function FieldControl({ field, value, onChange }: Props) {
  const id = `control-${field.id}`;
  switch (field.type) {
    case 'coded':
      return (
        <select id={id} className="control" aria-label={field.label} value={typeof value === 'string' ? value : ''}
                onChange={(e) => onChange(e.target.value || undefined)}>
          <option value="">Not stated</option>
          {field.options?.map((o) => (
            <option key={o.code} value={o.code}>{o.label}</option>
          ))}
        </select>
      );
    case 'coded_multi': {
      const selected = Array.isArray(value) ? (value as string[]) : [];
      const toggle = (code: string) =>
        onChange(selected.includes(code) ? selected.filter((c) => c !== code) : [...selected, code]);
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
               value={typeof value === 'string' ? value : ''} onChange={(e) => onChange(e.target.value || undefined)} />
      );
    case 'integer':
    case 'number':
      return (
        <input id={id} className="control control-number" type="number" aria-label={field.label}
               step={field.type === 'integer' ? 1 : 'any'} min={field.validation?.min} max={field.validation?.max}
               value={typeof value === 'number' ? value : ''}
               onChange={(e) => onChange(e.target.value === '' ? undefined : Number(e.target.value))} />
      );
    case 'string':
      return (
        <input id={id} className="control" type="text" aria-label={field.label} pattern={field.validation?.pattern}
               value={typeof value === 'string' ? value : ''} onChange={(e) => onChange(e.target.value || undefined)} />
      );
    case 'string_list':
      return <ListControl field={field} items={Array.isArray(value) ? (value as string[]) : []} onChange={onChange} />;
    default: {
      const unsupported: never = field.type;
      return <span className="muted">Unsupported type {String(unsupported)}</span>;
    }
  }
}

function ListControl({ field, items, onChange }: { field: FieldDefinition; items: string[]; onChange: (v: unknown) => void }) {
  const [draft, setDraft] = useState('');
  const add = () => {
    const item = draft.trim();
    if (item && !items.includes(item)) onChange([...items, item]);
    setDraft('');
  };
  return (
    <div className="tags" aria-label={field.label}>
      {items.length === 0 && <span className="muted">None listed</span>}
      {items.map((item) => (
        <span key={item} className="tag">
          {item}
          <button type="button" aria-label={`Remove ${item}`} onClick={(e) => { e.stopPropagation(); onChange(items.filter((i) => i !== item)); }}>×</button>
        </span>
      ))}
      <input className="tag-input" value={draft} placeholder="Add…" aria-label={`Add to ${field.label}`}
             onChange={(e) => setDraft(e.target.value)}
             onKeyDown={(e) => { if (e.key === 'Enter') { e.preventDefault(); add(); } }} />
    </div>
  );
}
