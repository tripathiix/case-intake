# UI design prompt

The prompt given to the AI (Claude Code) to design the review screen, as used.

---

Design a single-screen review tool for a drug-safety reviewer who checks values a language model extracted from adverse-event reports. React 19 + TypeScript, no component library, plain CSS with design tokens.

Who uses it and what matters to them:
- A reviewer checks every field before a case leaves the system. A wrong value is worse than an empty one, and every value must show where in the document it came from.
- They want to find the risky fields first, without reading every row.

Layout:
- Left rail: the document list. Each row shows the id, a one-line title, the number of cases, and its flags. The current document is clearly selected.
- Centre: the source document as the reviewer would read it, in a readable serif, original line breaks kept. Every quoted span of the current case is faintly marked; the spans of the selected field are strongly highlighted and scrolled into view. Clicking a marked span selects its field.
- Right: the fields of the current case, grouped by catalog section in catalog order. Case tabs when a document has more than one patient. A summary strip on top counts conflicts, unknowns and low/medium confidence values, with a "Needs attention" filter.

Field rows:
- Label from the catalog, the value in a control that matches its catalog type: a select with the catalog options for coded, a date input for dates, toggle chips for multi-select codes, a tag list for string lists, number and text inputs.
- Status and confidence visible at a glance through a coloured left edge and a short badge. High confidence is calm (green). Medium is amber, low is orange. Unknown is neutral grey with a dashed edge and says "Not stated". Conflict is red and shows the model's note with the candidate values.
- A reviewer's edit looks different from the model's value ("Edited" badge, different edge).

Rules:
- Everything about fields (order, labels, sections, controls, options) comes from the catalog served by the API. No field id appears in the UI source.
- Loading, error and empty states are designed, not afterthoughts. A document with no reportable case says so plainly and shows the document's flags, and looks intentional.
- Keyboard: j / k or arrow keys move between fields.
- Quiet, dense, professional: neutral background, one accent colour, 13–14 px UI text, clear hierarchy, consistent 4 px spacing scale, subtle motion only for selection and scrolling. Accessible contrast and focus rings.

---

## Follow-up prompt (review actions, after the first version)

After using the first version, I asked to take the screen further. The brief for that round:

- Accept and Reject buttons on every field, plus Undo, saved through `PATCH /api/documents/{id}/cases/{caseIndex}/fields/{fieldId}`. Keep reviewer decisions apart from the model's output, so replay still reproduces `out/` and the model's value can be shown next to an edit.
- An edit is a decision too: an edited value must pass the catalog's validation on the server, and a refused edit shows the reason under the field.
- Progress per case and per document. "Needs attention" shows only the risky fields that are not reviewed yet, so the list shrinks as the reviewer works.
- Risk at a glance in the document list: conflicts, uncertain values, values not stated.
- Keyboard: `a` accept and `r` reject (both move to the next field), `u` undo, with a legend.
- The conflict note in its own box. An unknown field with no note says plainly that the document does not state it.
- Then for duplicates: a banner on a document that duplicates another, opening both side by side with the fields that match and the fields that differ.

