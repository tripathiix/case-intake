/** Shapes served by the backend. Field ids never appear here: they come from the catalog at run time. */

export type FieldType = 'string' | 'integer' | 'number' | 'date' | 'coded' | 'coded_multi' | 'string_list';

export interface CatalogOption {
  code: string;
  label: string;
}

export interface FieldDefinition {
  id: string;
  label: string;
  section: string;
  type: FieldType;
  options?: CatalogOption[];
  validation?: { pattern?: string; min?: number; max?: number };
  guidance?: string;
}

export interface Catalog {
  catalog_version: string;
  statuses: Record<string, string>;
  confidence_levels: string[];
  sections: { id: string; label: string }[];
  fields: FieldDefinition[];
}

export type FieldStatus = 'extracted' | 'unknown' | 'conflict';

export interface Provenance {
  quote: string;
  start: number;
  end: number;
}

export interface FieldResult {
  status: FieldStatus;
  value?: unknown;
  confidence?: string;
  provenance?: Provenance[];
  note?: string;
}

export interface CaseResult {
  case_index: number;
  label?: string;
  fields: Record<string, FieldResult>;
}

export interface Extraction {
  document_id: string;
  catalog_version: string;
  model?: string;
  flags?: string[];
  cases: CaseResult[];
}

export interface DocumentSummary {
  id: string;
  title: string;
  caseCount: number;
  flags: string[];
  processed: boolean;
  /** Catalog fields over all cases, and how many of them are reviewed, in conflict, unknown or below top confidence. */
  fieldCount: number;
  reviewedCount: number;
  conflictCount: number;
  unknownCount: number;
  uncertainCount: number;
}

export type Decision = 'accepted' | 'rejected' | 'edited';

export interface Review {
  decision: Decision;
  /** The reviewer's value, present when the decision is "edited". */
  value?: unknown;
  reviewed_at: string;
}

/** Reviewer decisions keyed by case index, then field id. */
export type Reviews = Record<string, Record<string, Review>>;

export interface DocumentDetail {
  id: string;
  title: string;
  text: string | null;
  extraction: Extraction | null;
  reviews: Reviews;
}

export type MatchKind = 'SAME' | 'DIFFERENT' | 'NOT_COMPARABLE';

/** Two documents that describe the same case, compared field by field in catalog order. */
export interface DuplicatePair {
  leftDocument: string;
  leftCase: number;
  rightDocument: string;
  rightCase: number;
  compared: number;
  agreed: number;
  fields: { fieldId: string; label: string; left: FieldResult; right: FieldResult; match: MatchKind }[];
}
