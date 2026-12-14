/** Loading, error and empty states, designed rather than left blank. */

export function Loading({ label }: { label: string }) {
  return (
    <div className="state" role="status" aria-live="polite">
      <div className="skeleton" />
      <div className="skeleton short" />
      <div className="skeleton" />
      <span className="sr-only">{label}</span>
    </div>
  );
}

export function ErrorState({ message, onRetry }: { message: string; onRetry: () => void }) {
  return (
    <div className="state state-error" role="alert">
      <h2>Could not load</h2>
      <p>{message}</p>
      <button type="button" className="button" onClick={onRetry}>Try again</button>
    </div>
  );
}

export function NoCase({ flags, unsupported }: { flags: string[]; unsupported: boolean }) {
  return (
    <div className="state state-empty">
      <div className="state-icon" aria-hidden>∅</div>
      <h2>{unsupported ? 'Document could not be read' : 'No reportable case'}</h2>
      <p>
        {unsupported
          ? 'The pipeline has no text for this document, so nothing was extracted.'
          : 'A case needs an identifiable patient, a reporter, a suspect drug and an adverse event. This document does not have all four, so no fields were extracted.'}
      </p>
      {flags.length > 0 && (
        <ul className="state-flags">
          {flags.map((f) => <li key={f} className="flag">{f.replaceAll('_', ' ')}</li>)}
        </ul>
      )}
    </div>
  );
}

export function NotProcessed() {
  return (
    <div className="state state-empty">
      <h2>Not processed yet</h2>
      <p>Run the pipeline for this document to see its fields.</p>
    </div>
  );
}
