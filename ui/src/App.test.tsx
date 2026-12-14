import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from './App';
import type { Catalog, DocumentDetail, DocumentSummary } from './types';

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
const documents: DocumentSummary[] = [
  { id: 'A1', title: 'With a case', caseCount: 1, flags: [], processed: true },
  { id: 'A2', title: 'Complaint only', caseCount: 0, flags: ['no_adverse_event'], processed: true },
];
const details: Record<string, DocumentDetail> = {
  A1: {
    id: 'A1', title: 'With a case', text,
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
  A2: { id: 'A2', title: 'Complaint only', text: 'A damaged bottle.', extraction: { document_id: 'A2', catalog_version: '9.9', flags: ['no_adverse_event'], cases: [] } },
};

function mockApi(fail = false) {
  vi.stubGlobal('fetch', vi.fn(async (url: string) => {
    if (fail) return new Response(JSON.stringify({ error: 'Backend is down' }), { status: 503 });
    const body = url === '/api/catalog' ? catalog
      : url === '/api/documents' ? documents
      : details[url.split('/').pop()!];
    return new Response(JSON.stringify(body), { status: 200 });
  }));
}

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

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

  it('shows status and confidence at a glance and filters to risky fields', async () => {
    mockApi();
    render(<App />);
    await screen.findByText('Favourite colour');
    expect(screen.getByText('Conflict')).toBeInTheDocument();
    expect(screen.getAllByText('Not stated').some((el) => el.classList.contains('badge-unknown'))).toBe(true);
    expect(screen.getByText('Two values seen')).toBeInTheDocument();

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

  it('marks a reviewer edit', async () => {
    mockApi();
    render(<App />);
    const select = await screen.findByRole('combobox', { name: 'Favourite colour' });
    await userEvent.selectOptions(select, 'r');
    expect(screen.getByText('Edited')).toBeInTheDocument();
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
