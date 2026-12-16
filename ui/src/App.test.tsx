import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from './App';
import type { Catalog, DocumentDetail, DocumentSummary, DuplicatePair, Reviews } from './types';

/** A catalog made up for the test: the UI must render whatever the catalog says. */
const catalog: Catalog = {
  catalog_version: '9.9',
  statuses: {},
  confidence_levels: ['high', 'medium', 'low'],
  sections: [{ id: 'who', label: 'Who' }, { id: 'what', label: 'What' }],
  fields: [
    { id: 'colour', label: 'Favourite colour', section: 'who', type: 'coded', options: [{ code: 'r', label: 'Red' }, { code: 'b', label: 'Blue' }] },
    { id: 'seen_on', label: 'Seen on', section: 'what', type: 'date' },
    { id: 'tags', label: 'Tags', section: 'what', type: 'coded_multi', options: [{ code: 't1', label: 'Tag one' }, { code: 't2', label: 'Tag two' }] },
    { id: 'size', label: 'Size', section: 'who', type: 'integer' },
  ],
};

const text = 'She likes blue. Seen on 2 May 2026.';
const summary = (id: string, title: string, caseCount: number, flags: string[], counts: Partial<DocumentSummary> = {}): DocumentSummary => ({
  id, title, caseCount, flags, processed: true, fieldCount: caseCount * 4, reviewedCount: 0,
  conflictCount: 0, unknownCount: 0, uncertainCount: 0, ...counts,
});
const documents: DocumentSummary[] = [
  summary('A1', 'With a case', 1, [], { conflictCount: 1, unknownCount: 1, uncertainCount: 1 }),
  summary('A2', 'Complaint only', 0, ['no_adverse_event']),
];
const details: Record<string, DocumentDetail> = {
  A1: {
    id: 'A1', title: 'With a case', text, reviews: {},
    extraction: {
      document_id: 'A1', catalog_version: '9.9', model: 'test/model', flags: [],
      cases: [{
        case_index: 0, label: 'Patient',
        fields: {
          colour: { status: 'extracted', value: 'b', confidence: 'high', provenance: [{ quote: 'likes blue', start: 4, end: 14 }] },
          seen_on: { status: 'extracted', value: '2026-05-02', confidence: 'low', provenance: [{ quote: '2 May 2026', start: 24, end: 34 }] },
          tags: { status: 'conflict', note: 'Two values seen' },
          size: { status: 'unknown' },
        },
      }],
    },
  },
  A2: { id: 'A2', title: 'Complaint only', text: 'A damaged bottle.', reviews: {}, extraction: { document_id: 'A2', catalog_version: '9.9', flags: ['no_adverse_event'], cases: [] } },
};

const duplicates: DuplicatePair[] = [{
  leftDocument: 'A1', leftCase: 0, rightDocument: 'A2', rightCase: 0, compared: 2, agreed: 1,
  fields: [
    { fieldId: 'colour', label: 'Favourite colour', left: { status: 'extracted', value: 'b' }, right: { status: 'extracted', value: 'b' }, match: 'SAME' },
    { fieldId: 'seen_on', label: 'Seen on', left: { status: 'extracted', value: '2026-05-02' }, right: { status: 'extracted', value: '2026-06-01' }, match: 'DIFFERENT' },
  ],
}];

/** A fake backend, including PATCH for reviews. A "edited" value of 'r' is refused, to test the error path. */
function mockApi(fail = false, dups: DuplicatePair[] = []) {
  const reviews: Reviews = {};
  const calls: { url: string; body: unknown }[] = [];
  vi.stubGlobal('fetch', vi.fn(async (url: string, init?: RequestInit) => {
    if (fail) return new Response(JSON.stringify({ error: 'Backend is down' }), { status: 503 });
    if (init?.method === 'PATCH') {
      const body = JSON.parse(String(init.body)) as { decision: string; value?: unknown };
      calls.push({ url, body });
      const [, , , , , caseIndex, , fieldId] = url.split('/');
      if (body.decision === 'edited' && body.value === 'r') {
        return new Response(JSON.stringify({ error: 'Favourite colour: not allowed in this test' }), { status: 400 });
      }
      reviews[caseIndex] ??= {};
      if (body.decision === 'pending') delete reviews[caseIndex][fieldId];
      else reviews[caseIndex][fieldId] = { decision: body.decision as 'accepted', value: body.value, reviewed_at: 'now' };
      return new Response(JSON.stringify(reviews), { status: 200 });
    }
    const body = url === '/api/catalog' ? catalog
      : url === '/api/duplicates' ? dups
      : url === '/api/documents' ? documents
      : details[url.split('/').pop()!];
    return new Response(JSON.stringify(body), { status: 200 });
  }));
  return calls;
}

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

const row = (label: string) => screen.getByText(label, { selector: 'label' }).closest('.field') as HTMLElement;

describe('review screen', () => {
  it('renders fields from the catalog, grouped by section, with typed controls', async () => {
    mockApi();
    render(<App />);
    expect(await screen.findByText('Favourite colour')).toBeInTheDocument();
    expect(screen.getByText('Who')).toBeInTheDocument();
    expect(screen.getByText('What')).toBeInTheDocument();
    expect(screen.getByRole('combobox', { name: 'Favourite colour' })).toHaveValue('b');
    expect(screen.getByLabelText('Seen on')).toHaveAttribute('type', 'date');
    expect(within(screen.getByRole('group', { name: 'Tags' })).getAllByRole('button')).toHaveLength(2);
  });

  it('shows status, confidence and document risk at a glance, and filters to risky fields', async () => {
    mockApi();
    render(<App />);
    await screen.findByText('Favourite colour');
    expect(within(row('Tags')).getByText('Conflict')).toBeInTheDocument();
    expect(within(row('Tags')).getByText('Two values seen')).toBeInTheDocument();
    expect(within(row('Size')).getByText('The document does not state this.')).toBeInTheDocument();
    expect(screen.getByText('1 conflict', { selector: '.risk-pill' })).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: /needs attention/i }));
    expect(screen.queryByText('Favourite colour')).not.toBeInTheDocument();
    expect(screen.getByText('Seen on')).toBeInTheDocument();
  });

  it('highlights the quote of the selected field, and a quote selects its field', async () => {
    mockApi();
    render(<App />);
    await screen.findByText('Favourite colour');
    await userEvent.click(screen.getByText('Favourite colour'));
    expect(screen.getByText('likes blue')).toHaveClass('active');

    await userEvent.click(screen.getByText('2 May 2026'));
    expect(screen.getByText('2 May 2026')).toHaveClass('active');
    expect(screen.getByText('likes blue')).not.toHaveClass('active');
  });

  it('accepts and rejects over PATCH, shows progress, and undoes', async () => {
    const calls = mockApi();
    render(<App />);
    await screen.findByText('Favourite colour');
    expect(screen.getByText('of 4 reviewed')).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Accept Favourite colour' }));
    expect(await within(row('Favourite colour')).findByText('Accepted')).toBeInTheDocument();
    expect(calls[0]).toEqual({ url: '/api/documents/A1/cases/0/fields/colour', body: { decision: 'accepted' } });
    expect(screen.getByLabelText('1 of 4 fields reviewed')).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Reject Seen on' }));
    expect(await within(row('Seen on')).findByText('Rejected')).toBeInTheDocument();

    await userEvent.click(within(row('Favourite colour')).getByRole('button', { name: 'Undo' }));
    expect(within(row('Favourite colour')).queryByText('Accepted')).not.toBeInTheDocument();
  });

  it('keeps the model value visible next to an edit, and shows a refused edit', async () => {
    mockApi();
    render(<App />);
    const date = await screen.findByLabelText('Seen on');
    fireEvent.change(date, { target: { value: '2026-05-03' } }); // jsdom cannot type into a date picker
    expect(await within(row('Seen on')).findByText('Edited')).toBeInTheDocument();
    expect(within(row('Seen on')).getByText('2026-05-02')).toBeInTheDocument();

    await userEvent.selectOptions(screen.getByRole('combobox', { name: 'Favourite colour' }), 'r');
    expect(await within(row('Favourite colour')).findByRole('alert')).toHaveTextContent('not allowed in this test');
  });

  it('works from the keyboard: j moves, a accepts and moves on, u undoes', async () => {
    const calls = mockApi();
    render(<App />);
    await screen.findByText('Favourite colour');
    await userEvent.keyboard('j');
    expect(row('Favourite colour')).toHaveClass('selected');
    await userEvent.keyboard('a');
    expect(await within(row('Favourite colour')).findByText('Accepted')).toBeInTheDocument();
    expect(row('Size')).toHaveClass('selected');
    await userEvent.keyboard('u');
    expect(calls.at(-1)).toEqual({ url: '/api/documents/A1/cases/0/fields/size', body: { decision: 'pending' } });
  });

  it('flags a duplicate and compares the two documents side by side', async () => {
    mockApi(false, duplicates);
    render(<App />);
    await userEvent.click(await screen.findByRole('button', { name: /possible duplicate of A2/i }));
    const table = await screen.findByRole('table');
    expect(within(table).getByText('Match')).toBeInTheDocument();
    expect(within(table).getByText('Differs')).toBeInTheDocument();
    expect(await screen.findByText('A damaged bottle.')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Close comparison' }));
    expect(screen.queryByRole('table')).not.toBeInTheDocument();
  });

  it('shows a deliberate empty state for a document with no case', async () => {
    mockApi();
    render(<App />);
    await screen.findByText('Favourite colour');
    await userEvent.click(screen.getByRole('button', { name: /A2/ }));
    expect(await screen.findByText('No reportable case')).toBeInTheDocument();
  });

  it('shows an error with a retry when the backend fails', async () => {
    mockApi(true);
    render(<App />);
    expect(await screen.findByText('Backend is down')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Try again' })).toBeInTheDocument();
  });
});
