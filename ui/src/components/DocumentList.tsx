import type { DocumentSummary } from '../types';

interface Props {
  documents: DocumentSummary[];
  /** Documents that are part of a duplicate pair. */
  duplicateIds?: Set<string>;
  selectedId: string | null;
  onSelect: (id: string) => void;
}

/** Documents with their risk at a glance (conflicts, uncertain values, gaps) and review progress. */
export function DocumentList({ documents, duplicateIds, selectedId, onSelect }: Props) {
  if (documents.length === 0) {
    return <p className="rail-empty">No documents found.</p>;
  }
  return (
    <nav aria-label="Documents">
      <ul className="doc-list">
        {documents.map((d) => {
          const done = d.fieldCount > 0 && d.reviewedCount === d.fieldCount;
          return (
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
                {(d.conflictCount + d.uncertainCount + d.unknownCount > 0 || d.flags.length > 0 || duplicateIds?.has(d.id)) && (
                  <span className="doc-flags">
                    {d.conflictCount > 0 && <span className="risk-pill risk-pill-conflict" title="Conflicts">{d.conflictCount} conflict</span>}
                    {d.uncertainCount > 0 && <span className="risk-pill risk-pill-uncertain" title="Values below high confidence">{d.uncertainCount} uncertain</span>}
                    {d.unknownCount > 0 && <span className="risk-pill risk-pill-unknown" title="Not stated in the document">{d.unknownCount} not stated</span>}
                    {duplicateIds?.has(d.id) && <span className="risk-pill risk-pill-duplicate">duplicate</span>}
                    {d.flags.map((f) => <span key={f} className="flag">{f.replaceAll('_', ' ')}</span>)}
                  </span>
                )}
                {d.fieldCount > 0 && (
                  <span className={`doc-progress${done ? ' done' : ''}`} aria-label={`${d.reviewedCount} of ${d.fieldCount} reviewed`}>
                    <span className="doc-progress-fill" style={{ width: `${(100 * d.reviewedCount) / d.fieldCount}%` }} />
                  </span>
                )}
              </button>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
