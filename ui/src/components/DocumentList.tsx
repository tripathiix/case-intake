import type { DocumentSummary } from '../types';

interface Props {
  documents: DocumentSummary[];
  selectedId: string | null;
  onSelect: (id: string) => void;
}

export function DocumentList({ documents, selectedId, onSelect }: Props) {
  if (documents.length === 0) {
    return <p className="rail-empty">No documents found.</p>;
  }
  return (
    <nav aria-label="Documents">
      <ul className="doc-list">
        {documents.map((d) => (
          <li key={d.id}>
            <button type="button" className={`doc${d.id === selectedId ? ' selected' : ''}`}
                    aria-current={d.id === selectedId} onClick={() => onSelect(d.id)}>
              <span className="doc-top">
                <span className="doc-id">{d.id}</span>
                <span className={`doc-cases${d.caseCount === 0 ? ' none' : ''}`}>
                  {!d.processed ? 'not processed' : d.caseCount === 1 ? '1 case' : `${d.caseCount} cases`}
                </span>
              </span>
              <span className="doc-title">{d.title}</span>
              {d.flags.length > 0 && (
                <span className="doc-flags">
                  {d.flags.map((f) => <span key={f} className="flag">{f.replaceAll('_', ' ')}</span>)}
                </span>
              )}
            </button>
          </li>
        ))}
      </ul>
    </nav>
  );
}
