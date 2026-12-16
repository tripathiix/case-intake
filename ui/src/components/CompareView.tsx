import { useEffect, useState } from 'react';
import { api } from '../api';
import type { Catalog, DocumentDetail, DuplicatePair, FieldResult, MatchKind } from '../types';
import { displayValue } from '../review';
import { ErrorState, Loading } from './States';

interface Props {
  catalog: Catalog;
  pair: DuplicatePair;
  onClose: () => void;
}

const MATCH_LABEL: Record<MatchKind, string> = { SAME: 'Match', DIFFERENT: 'Differs', NOT_COMPARABLE: 'Not comparable' };

/**
 * Two documents that describe the same case, side by side: the fields that match and differ first, then both
 * documents' text, so the reviewer can confirm it is one case reported twice.
 */
export function CompareView({ catalog, pair, onClose }: Props) {
  const [docs, setDocs] = useState<{ state: 'loading' } | { state: 'error'; message: string } | { state: 'ready'; left: DocumentDetail; right: DocumentDetail }>({ state: 'loading' });

  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    setDocs({ state: 'loading' });
    Promise.all([api.document(pair.leftDocument), api.document(pair.rightDocument)])
      .then(([left, right]) => setDocs({ state: 'ready', left, right }))
      .catch((e) => setDocs({ state: 'error', message: e instanceof Error ? e.message : String(e) }));
  }, [pair.leftDocument, pair.rightDocument, attempt]);

  const value = (fieldId: string, result: FieldResult) => {
    const field = catalog.fields.find((f) => f.id === fieldId);
    if (result?.status !== 'extracted' || !field) return <span className="muted">{result?.status === 'conflict' ? 'conflict' : 'not stated'}</span>;
    return displayValue(field, result.value);
  };

  return (
    <section className="compare" aria-label="Duplicate comparison">
      <header className="compare-head">
        <div>
          <h1>Same case reported twice?</h1>
          <p className="doc-meta">
            <b>{pair.leftDocument}</b> and <b>{pair.rightDocument}</b> · {pair.agreed} of {pair.compared} comparable fields match
          </p>
        </div>
        <button type="button" className="toggle" onClick={onClose}>Close comparison</button>
      </header>

      <table className="compare-table">
        <thead>
          <tr><th>Field</th><th>{pair.leftDocument}</th><th>{pair.rightDocument}</th><th /></tr>
        </thead>
        <tbody>
          {pair.fields.map((f) => (
            <tr key={f.fieldId} className={`match-${f.match.toLowerCase()}`}>
              <th scope="row">{f.label}</th>
              <td>{value(f.fieldId, f.left)}</td>
              <td>{value(f.fieldId, f.right)}</td>
              <td><span className={`match-badge match-badge-${f.match.toLowerCase()}`}>{MATCH_LABEL[f.match]}</span></td>
            </tr>
          ))}
        </tbody>
      </table>

      {docs.state === 'loading' && <Loading label="Loading both documents" />}
      {docs.state === 'error' && <ErrorState message={docs.message} onRetry={() => setAttempt((n) => n + 1)} />}
      {docs.state === 'ready' && (
        <div className="compare-texts">
          {[docs.left, docs.right].map((d) => (
            <article key={d.id} className="compare-text">
              <h2>{d.id} · {d.title}</h2>
              <div className="document">{d.text ?? 'This document has no text layer.'}</div>
            </article>
          ))}
        </div>
      )}
    </section>
  );
}
