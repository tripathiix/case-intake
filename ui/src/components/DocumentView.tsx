import { useEffect, useMemo, useRef } from 'react';
import { segment, type Span } from '../review';

interface Props {
  text: string;
  spans: Span[];
  selectedFieldId: string | null;
  fieldLabel: (fieldId: string) => string;
  onSelectField: (fieldId: string) => void;
}

/**
 * The source document with every quote of the current case marked. The selected field's quotes are
 * highlighted and the first one is scrolled into view. Clicking a mark selects its field.
 */
export function DocumentView({ text, spans, selectedFieldId, fieldLabel, onSelectField }: Props) {
  const segments = useMemo(() => segment(text.length, spans), [text, spans]);
  const firstActive = useRef<HTMLElement | null>(null);

  useEffect(() => {
    firstActive.current?.scrollIntoView?.({ block: 'center', behavior: 'smooth' });
  }, [selectedFieldId, text]);

  firstActive.current = null;
  return (
    <article className="document" aria-label="Source document">
      {segments.map((s) => {
        const piece = text.slice(s.start, s.end);
        if (s.fieldIds.length === 0) return <span key={s.start}>{piece}</span>;
        const active = selectedFieldId !== null && s.fieldIds.includes(selectedFieldId);
        const target = active ? selectedFieldId! : s.fieldIds[0];
        return (
          <mark key={s.start}
                ref={(el) => { if (active && el && !firstActive.current) firstActive.current = el; }}
                className={active ? 'quote active' : 'quote'}
                title={s.fieldIds.map(fieldLabel).join(', ')}
                onClick={() => onSelectField(target)}>
            {piece}
          </mark>
        );
      })}
    </article>
  );
}
