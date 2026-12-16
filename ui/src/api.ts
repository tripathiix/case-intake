import type { Catalog, Decision, DocumentDetail, DocumentSummary, DuplicatePair, Reviews } from './types';

/** The UI talks to the backend only through these calls. */

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(path, { ...init, headers: { Accept: 'application/json', ...init?.headers } });
  if (!response.ok) {
    let message = `${response.status} ${response.statusText}`;
    try {
      const body = (await response.json()) as { error?: string };
      if (body.error) message = body.error;
    } catch {
      // Not a JSON error body: keep the HTTP status text.
    }
    throw new Error(message);
  }
  return (await response.json()) as T;
}

/** "pending" clears an earlier decision. */
export type ReviewAction = { decision: Decision | 'pending'; value?: unknown };

export const api = {
  catalog: () => request<Catalog>('/api/catalog'),
  documents: () => request<DocumentSummary[]>('/api/documents'),
  document: (id: string) => request<DocumentDetail>(`/api/documents/${encodeURIComponent(id)}`),
  duplicates: () => request<DuplicatePair[]>('/api/duplicates'),
  review: (id: string, caseIndex: number, fieldId: string, action: ReviewAction) =>
    request<Reviews>(
      `/api/documents/${encodeURIComponent(id)}/cases/${caseIndex}/fields/${encodeURIComponent(fieldId)}`,
      { method: 'PATCH', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(action) },
    ),
};
