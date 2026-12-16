import { useCallback, useEffect, useMemo, useState } from 'react';
import { api, type ReviewAction } from './api';
import type { Catalog, DocumentDetail, DocumentSummary, DuplicatePair, Reviews } from './types';
import { orderedFields, spansOf } from './review';
import { CompareView } from './components/CompareView';
import { DocumentList } from './components/DocumentList';
import { DocumentView } from './components/DocumentView';
import { FieldPanel } from './components/FieldPanel';
import { ErrorState, Loading, NoCase, NotProcessed } from './components/States';

type Load<T> = { state: 'loading' } | { state: 'error'; message: string } | { state: 'ready'; data: T };

const errorMessage = (e: unknown) => (e instanceof Error ? e.message : String(e));

/** Reviewed fields over all cases, counting only fields the catalog knows. */
function reviewedCount(reviews: Reviews, catalog: Catalog): number {
  const ids = new Set(catalog.fields.map((f) => f.id));
  return Object.values(reviews).reduce((n, byField) => n + Object.keys(byField).filter((id) => ids.has(id)).length, 0);
}

export default function App() {
  const [boot, setBoot] = useState<Load<{ catalog: Catalog; documents: DocumentSummary[]; duplicates: DuplicatePair[] }>>({ state: 'loading' });
  const [comparing, setComparing] = useState<DuplicatePair | null>(null);
  const [docId, setDocId] = useState<string | null>(null);
  const [detail, setDetail] = useState<Load<DocumentDetail>>({ state: 'loading' });
  const [caseIndex, setCaseIndex] = useState(0);
  const [fieldId, setFieldId] = useState<string | null>(null);
  const [attentionOnly, setAttentionOnly] = useState(false);
  /** The last failed review per field, shown under that field until it succeeds. */
  const [errors, setErrors] = useState<Record<string, string>>({});

  const loadBoot = useCallback(() => {
    setBoot({ state: 'loading' });
    // Duplicates are optional: the screen works without them.
    Promise.all([api.catalog(), api.documents(), api.duplicates().catch(() => [] as DuplicatePair[])])
      .then(([catalog, documents, duplicates]) => {
        setBoot({ state: 'ready', data: { catalog, documents, duplicates } });
        setDocId((current) => current ?? documents[0]?.id ?? null);
      })
      .catch((e) => setBoot({ state: 'error', message: errorMessage(e) }));
  }, []);

  const loadDetail = useCallback((id: string) => {
    setDetail({ state: 'loading' });
    api.document(id)
      .then((data) => setDetail({ state: 'ready', data }))
      .catch((e) => setDetail({ state: 'error', message: errorMessage(e) }));
  }, []);

  useEffect(loadBoot, [loadBoot]);
  useEffect(() => {
    if (!docId) return;
    setCaseIndex(0);
    setFieldId(null);
    setErrors({});
    setComparing(null);
    loadDetail(docId);
  }, [docId, loadDetail]);

  const catalog = boot.state === 'ready' ? boot.data.catalog : null;
  const doc = detail.state === 'ready' ? detail.data : null;
  const cases = doc?.extraction?.cases ?? [];
  const current = cases[caseIndex];
  const caseReviews = doc?.reviews?.[String(caseIndex)] ?? {};
  const fields = useMemo(() => (catalog ? orderedFields(catalog) : []), [catalog]);
  const spans = useMemo(() => (doc?.text && current ? spansOf(doc.text, current.fields) : []), [doc, current]);

  const decide = useCallback(async (id: string, action: ReviewAction) => {
    if (!doc || !catalog) return;
    try {
      const reviews = await api.review(doc.id, caseIndex, id, action);
      setErrors(({ [id]: _cleared, ...rest }) => rest);
      setDetail((d) => (d.state === 'ready' && d.data.id === doc.id ? { state: 'ready', data: { ...d.data, reviews } } : d));
      setBoot((b) => b.state !== 'ready' ? b : {
        state: 'ready',
        data: { ...b.data, documents: b.data.documents.map((s) => s.id === doc.id ? { ...s, reviewedCount: reviewedCount(reviews, catalog) } : s) },
      });
    } catch (e) {
      setErrors((all) => ({ ...all, [id]: errorMessage(e) }));
    }
  }, [doc, catalog, caseIndex]);

  // Keyboard: j / ArrowDown next field, k / ArrowUp previous; a accept, r reject (then move on), u undo.
  // Ignored while typing in a control.
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      const target = e.target as HTMLElement;
      if (target.closest('input, select, textarea') || e.ctrlKey || e.metaKey || e.altKey || !current || fields.length === 0) return;
      const at = fields.findIndex((f) => f.id === fieldId);
      const move = (step: number) => {
        const next = at < 0 ? (step > 0 ? 0 : fields.length - 1) : Math.min(fields.length - 1, Math.max(0, at + step));
        setFieldId(fields[next].id);
      };
      if (e.key === 'j' || e.key === 'ArrowDown') { e.preventDefault(); move(1); return; }
      if (e.key === 'k' || e.key === 'ArrowUp') { e.preventDefault(); move(-1); return; }
      if (!fieldId) return;
      if (e.key === 'a' || e.key === 'r') {
        e.preventDefault();
        void decide(fieldId, { decision: e.key === 'a' ? 'accepted' : 'rejected' });
        move(1);
      } else if (e.key === 'u') {
        e.preventDefault();
        void decide(fieldId, { decision: 'pending' });
      }
    };
    window.addEventListener('keydown', onKey);
    return () => window.removeEventListener('keydown', onKey);
  }, [current, fields, fieldId, decide]);

  if (boot.state === 'loading') return <div className="app-state"><Loading label="Loading documents" /></div>;
  if (boot.state === 'error') return <div className="app-state"><ErrorState message={boot.message} onRetry={loadBoot} /></div>;

  const labelOf = (id: string) => catalog!.fields.find((f) => f.id === id)?.label ?? id;
  const duplicateOf = boot.data.duplicates.find((p) => p.leftDocument === docId || p.rightDocument === docId) ?? null;
  const duplicateIds = new Set(boot.data.duplicates.flatMap((p) => [p.leftDocument, p.rightDocument]));

  return (
    <div className="app">
      <aside className="rail">
        <header className="brand">
          <span className="brand-mark" aria-hidden>◆</span>
          <span>Case review</span>
          <span className="brand-meta">catalog {catalog!.catalog_version}</span>
        </header>
        <DocumentList documents={boot.data.documents} duplicateIds={duplicateIds} selectedId={docId} onSelect={setDocId} />
      </aside>

      <main className="workspace">
        {detail.state === 'loading' && <Loading label="Loading document" />}
        {detail.state === 'error' && <ErrorState message={detail.message} onRetry={() => docId && loadDetail(docId)} />}
        {doc && comparing && <CompareView catalog={catalog!} pair={comparing} onClose={() => setComparing(null)} />}
        {doc && !comparing && (
          <>
            <header className="doc-header">
              <div>
                <h1>{doc.title}</h1>
                <p className="doc-meta">
                  {doc.id}
                  {doc.extraction?.model && <> · extracted by {doc.extraction.model}</>}
                  {doc.extraction?.flags?.map((f) => <span key={f} className="flag">{f.replaceAll('_', ' ')}</span>)}
                </p>
                {duplicateOf && (
                  <button type="button" className="duplicate-banner" onClick={() => setComparing(duplicateOf)}>
                    Possible duplicate of <b>{duplicateOf.leftDocument === doc.id ? duplicateOf.rightDocument : duplicateOf.leftDocument}</b>
                    {' '}· {duplicateOf.agreed} of {duplicateOf.compared} fields match · Compare side by side →
                  </button>
                )}
              </div>
              {cases.length > 1 && (
                <div className="case-tabs" role="tablist" aria-label="Cases">
                  {cases.map((c, i) => (
                    <button key={c.case_index} type="button" role="tab" aria-selected={i === caseIndex}
                            className="case-tab" onClick={() => { setCaseIndex(i); setFieldId(null); setErrors({}); }}>
                      {c.label ?? `Case ${i + 1}`}
                    </button>
                  ))}
                </div>
              )}
            </header>

            <div className="panes">
              <div className="pane pane-doc">
                {doc.text !== null
                  ? <DocumentView text={doc.text} spans={spans} selectedFieldId={fieldId} fieldLabel={labelOf} onSelectField={setFieldId} />
                  : <p className="muted pad">This document has no text layer.</p>}
              </div>
              <div className="pane pane-fields">
                {!doc.extraction && <NotProcessed />}
                {doc.extraction && !current && <NoCase flags={doc.extraction.flags ?? []} unsupported={doc.text === null} />}
                {current && (
                  <FieldPanel catalog={catalog!} caseResult={current} reviews={caseReviews} errors={errors}
                              selectedFieldId={fieldId} attentionOnly={attentionOnly}
                              onToggleAttention={() => setAttentionOnly((v) => !v)}
                              onSelect={setFieldId} onDecide={decide} />
                )}
              </div>
            </div>
          </>
        )}
      </main>
    </div>
  );
}
