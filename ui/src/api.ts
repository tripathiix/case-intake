import type { Catalog, DocumentDetail, DocumentSummary } from './types';

/** The UI talks to the backend only through these three calls. */

async function getJson<T>(path: string): Promise<T> {
  const response = await fetch(path, { headers: { Accept: 'application/json' } });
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

export const api = {
  catalog: () => getJson<Catalog>('/api/catalog'),
  documents: () => getJson<DocumentSummary[]>('/api/documents'),
  document: (id: string) => getJson<DocumentDetail>(`/api/documents/${encodeURIComponent(id)}`),
};
