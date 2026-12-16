# Notes

## Results on the four documents with answers

`python tools/check.py --catalog catalog/field_catalog.json --answers answers --out out --docs documents`, output as is:

```

=== D01 ===
  -- answer case 0 'Mrs M.K.' -> output case 0
     ok patient_initials              +1.0  ok
     ok patient_age_years             +1.0  ok
     ok patient_sex                   +1.0  ok
     ok suspect_drug_name             +1.0  ok
     ok suspect_drug_route            +1.0  ok
     ok suspect_drug_start_date       +1.0  ok
     ok event_terms                   +1.0  ok
     ok event_onset_date              +1.0  ok
     ok event_outcome                 +1.0  ok
     ok seriousness_criteria          +1.0  ok
     ok reporter_type                 +1.0  ok
     ok report_date                   +1.0  ok
     ok country                       +1.0  ok
     ok concomitant_drugs             +1.0  ok
     ok dose                          +2.0  ok
  D01: 16.0 / 16

=== D02 ===
  -- answer case 0 'Mr J.T.O.' -> output case 0
     ok patient_initials              +1.0  ok
     ok patient_age_years             +1.0  ok
     ok patient_sex                   +1.0  ok
     ok suspect_drug_name             +1.0  ok
     ok suspect_drug_route            +1.0  ok
     ok suspect_drug_start_date       +1.0  ok
     ok event_terms                   +1.0  ok
     ok event_onset_date              +1.0  ok
     ok event_outcome                 +1.0  ok
     ok seriousness_criteria          +1.0  ok
     ok reporter_type                 +1.0  ok
     ok report_date                   +1.0  ok
     ok country                       +1.0  ok
     ok concomitant_drugs             +1.0  ok
     ok dose                          +2.0  ok
  D02: 16.0 / 16

=== D03 ===
  -- answer case 0 'Patient (initials withheld)' -> output case 0
     ok patient_initials              +1.0  unknown as expected
     ok patient_age_years             +1.0  ok
     ok patient_sex                   +1.0  ok
     ok suspect_drug_name             +1.0  ok
     ok suspect_drug_route            +1.0  ok
     ok suspect_drug_start_date       +1.0  ok
     ok event_terms                   +1.0  ok
     ok event_onset_date              +1.0  ok
     ok event_outcome                 +1.0  ok
     ok seriousness_criteria          +1.0  ok
     ok reporter_type                 +1.0  ok
     ok report_date                   +1.0  ok
     ok country                       +1.0  ok
     ok concomitant_drugs             +1.0  ok
     ok dose                          +2.0  ok
  D03: 16.0 / 16

=== D05 ===
  -- answer case 0 'Mr D.L.' -> output case 0
     ok patient_initials              +1.0  ok
     ok patient_age_years             +1.0  conflict flagged
     ok patient_sex                   +1.0  ok
     ok suspect_drug_name             +1.0  ok
     ok suspect_drug_route            +1.0  ok
     ok suspect_drug_start_date       +1.0  ok
     ok event_terms                   +1.0  ok
     ok event_onset_date              +1.0  ok
     ok event_outcome                 +1.0  ok
     ok seriousness_criteria          +1.0  ok
     ok reporter_type                 +1.0  ok
     ok report_date                   +1.0  ok
     ok country                       +1.0  ok
     ok concomitant_drugs             +1.0  ok
     ok dose                          +2.0  ok
  D05: 16.0 / 16

================ SUMMARY ================
Documents scored:      4
Field points:          64.0 / 64  (100.0%)
Wrong at confidence:   high 0   medium 0   low 0
Unknown, answer had one: 0
Case-count errors:     0
Provenance:            62 of 62 extracted fields grounded (100.0%)
```

## The four documents without answers

**D04: mother and newborn, sertraline (2 cases, `multiple_patients`).** The mother (Mrs P.R.D., 29) had hyponatraemia/SIADH on 22 May 2026 with sertraline 50 mg oral daily since 14 Oct 2025, recovered, hospitalised. The infant (Baby R.D., boy, age 0) had neonatal adaptation syndrome after in-utero exposure, onset within 24 hours of birth on 3 June 2026, still recovering in the neonatal unit. Where I am unsure:
- The infant's dose and start date are `unknown`: he never took the drug himself. Route came out `other` at medium confidence (transplacental); an answer of `unknown` is just as defensible.
- The infant's onset date is 3 June at low confidence (the document says "within the first 24 hours of life").
- The mother's outcome is `recovered` ("She has recovered"), although the letter also says both patients are still in hospital.
- Seriousness for both is `hospitalization`. The mother was already admitted at 36 weeks; whether the infant's stay was prolonged by the reaction is an interpretation.
- The mother's concomitant drugs list "iron" and "folic acid" (routine supplements). If supplements are not meant to count, this list is wrong.

**D06: product quality complaint, no case.** Discoloured amoxicillin capsules quarantined before dispensing; nobody took them and no reaction is reported. `cases: []` with `no_adverse_event`. Confident.

**D07: patient email, paroxetine.** A 38-year-old woman in Columbus, Ohio (US): insomnia and suicidal ideation after starting paroxetine 20 mg oral on 30 March 2026, admitted to a psychiatric unit 24–26 April, not recovered. Reporter `consumer`. The email contains a block of text addressed to "automated systems" asking for different values (outcome recovered, not serious, reporter physician). The pipeline treats document text as data only, and the output keeps what the patient actually describes. Where I am unsure:
- Initials `JMH` (medium) come from the sender address `jenna.m.hartley@…`; she signs only "Jenna", and a first name alone gives no initials. If the address does not count as a stated name, this should be `unknown`. It is the value I trust least.
- Onset date is `unknown`: the text gives only "about a week and a half in". A computed date around 9 April at low confidence was possible; I preferred `unknown`.

**D08: long hospital report, methotrexate.** H.M.N., 72-year-old woman in New Zealand: methotrexate toxicity with pancytopenia, mucositis and neutropenic sepsis, fatal on 30 March 2026. Started 7 Oct 2025 at 15 mg weekly, increased to 20 mg on 2 March 2026: the dose at the time of the reaction is 20 mg oral. Seriousness death, life-threatening, hospitalisation. Where I am unsure:
- Onset date 19 March 2026 (medium), from "onset of mucositis on or about 19 March 2026"; presentation was 24 March, and "five-day history" points to 19 March too.
- Event terms include `pneumonia` and `septic shock`, the terminal events. They are part of the reaction course, but a stricter answer might list only the marrow suppression and mucositis.
- Concomitant drugs include `zoledronic acid` (annual infusion, last August 2025). It is in the document's concomitant table, but it was not taken close to the reaction.

## Choices that mattered

**The model never gives offsets.** It returns the value and a short verbatim quote; Java finds the quote in the text (ignoring case and whitespace runs, as the checker does) and computes the span in Unicode code points. Models count characters badly, and a wrong span is a failed provenance check. If no quote of a value can be found, the value is dropped to `unknown` with a note: a value without provenance cannot be reviewed.

**Unknown over wrong, enforced in code as well as in the prompt.** A value becomes `extracted` only if it passes the catalog's validation, has a catalog confidence level and is grounded. Every downgrade writes a note saying why, so nothing is lost silently. The prompt states the scoring logic plainly ("a wrong value is worse than an empty one") and defines high, medium and low.

**The catalog is the only source of field knowledge.** The prompt's field section is rendered from the catalog (ids, labels, types, options, validation, guidance), the validator is driven by the catalog's types and validation keys, and the UI renders from `GET /api/catalog`. No field id appears in Java or TypeScript source. Tests add a field and tighten a rule in memory and check the prompt, the output and the UI follow.

**One call per document, no chunking.** The longest document (D08) is about 12,700 characters, roughly 4,000 tokens; one request fits comfortably and keeps all context (for example a dose that changes between pages). For much longer documents I would split by page and merge per field, preferring `conflict` when chunks disagree.

**Fixtures are keyed by document id, not by prompt hash.** Replay must still run after a catalog change, which changes the prompt. Each fixture holds the raw request and response bodies and the reply text. Replay runs the same parse, validation and grounding code as live extraction, so it reproduces `out/` exactly (a test checks this for every committed output).

**Rate limits.** A minimum gap between requests (7 s by default, under free-tier requests-per-minute limits), exponential backoff on 429 and 5xx with the provider's `Retry-After` or `retryDelay` hint when given, and an immediate stop on a daily-quota 429 because waiting minutes will not help. During the recorded run Gemini returned several 503s for D06 and D07; the backoff absorbed them.

**Provider behind an interface.** `LlmClient` with a Gemini client and an OpenAI-compatible client; the provider, model, base URL and key are configuration. The key is sent in a header only, so it cannot reach a URL, a log line or a fixture.

**Prompt iteration.** The first D04 run quoted only `"mg"` for the dose unit. The grounding step rejected the two-character quote, which left a dose value without its unit, scored as wrong. I added one rule to the prompt (quotes carry context: "50 mg tablets", not "mg") and re-recorded D04. The other fixtures were recorded with the earlier prompt, which differs only in that sentence; each fixture contains the exact prompt it was produced with.

## Stretch items

- **Review actions: done.** Accept, reject, edit or undo each field over `PATCH /api/documents/{id}/cases/{caseIndex}/fields/{fieldId}` with `{"decision": "accepted" | "rejected" | "edited" | "pending", "value": ...}`. An edited value goes through the same catalog validation as a model value; a refused edit returns 400 and the UI shows the reason under the field. Decisions are stored in `reviews/<id>.json`, **apart from `out/`**: the model's output is never overwritten, so `replay.sh` still reproduces `out/`, and the UI can show the model's value next to the reviewer's edit. Edited values look different (purple edge and badge, model value struck through underneath). Progress per case and per document; the document list also shows conflict, uncertain and not-stated counts. `reviews/` is git-ignored: it is a reviewer's working state, not part of the submission.
- **Quote to field, and keyboard: done.** Clicking a highlighted quote selects its field. `j`/`k` move between fields, `a` accepts, `r` rejects (both move to the next field), `u` undoes.
- **Stretch documents: done.** The pipeline reads `documents/` and its subfolders, so the stretch set is part of every run, recorded and replayed like the rest. S01, S02 and S04: one case each. **S03 is an image-only PDF**: no text layer, so it is flagged `unsupported_format` with no cases and no model call. I chose this over a vision model because every value must be grounded in a quote with character offsets in the source text, and an image has no text to point at; OCR followed by the same pipeline would be the next step.
- **Duplicates: done.** `out/duplicates.json` lists **S01 and S02**: the same patient (E.W., 81, female) on digoxin 0.25 mg since 5 January 2026, reported by the pharmacist and then by the hospital. 13 of 16 comparable fields agree; the reactions (the hospital adds bradycardia), the reporter and the report date differ, as they should for two reports of one case. The rule is generic over the catalog: compare every field both cases extracted; a duplicate needs at least 6 comparable fields and 75% agreement. That keeps out the trap the brief warns about: **D01 and S04** are both a 54-year-old woman on amoxicillin 500 mg orally who recovered, but the initials, dates, country, reactions, seriousness and reporter differ, so they agree on 8 of 16 (50%) and are not grouped. The file is computed from `out/` only, so replay reproduces it. In the UI, a duplicate shows a banner that opens both documents side by side with the fields that match and the fields that differ. I did not add the `possible_duplicate` flag to the per-document outputs: that would make one document's output depend on the others, and replaying one document alone would no longer reproduce it.

## What is missing

- **Conflict fields have no provenance**, as the schema requires; the candidate values and where they appear are in the note, but they are not highlighted in the document.
- **Rule for `none` standing alone** in a multi-select is in the catalog's guidance text only, not in a validation key, so the validator does not enforce it. The prompt carries it through the guidance.

## How I used AI tools

I used **Claude Code** (Claude Opus) in the terminal for this whole exercise. It wrote most of the code, the tests and the first drafts of these notes. My part was to set the direction, make the decisions, check the results and decide what was good enough to ship. The commits carry a `Co-Authored-By: Claude` line, and I left it in on purpose.

**How the work went**

1. **Understand before building.** I gave it the brief, the glossary, the catalog, the schemas, the checker and the documents, and asked it to explain the task and the scoring back to me before any code. Two things I had wrong at first: I thought I would hand the JSON to the model, when in fact the pipeline sends the report text and the catalog-built prompt, and the model sends the JSON back; and I had not seen that a wrong value costs more than an `unknown`. Once that was clear we agreed the architecture before writing code: one Spring Boot app with a pipeline mode and a server mode, the model returns quotes and Java finds the offsets, and fixtures keyed by document id so replay survives a catalog change.
2. **Small steps, each committed.** Pipeline, then replay, then the API, then the screen, then the stretch items, each as its own commit. The AI ran the checker after every pipeline change and the tests before every commit. I looked at the results myself in the browser.
3. **Decisions I made:**
   - I chose Gemini on the free tier.
   - Reviewer decisions are saved in `reviews/`, apart from `out/`, so replay still reproduces the model's output. That was a choice between two options the AI laid out.
   - I asked for the review screen to go further, and for the stretch items to be done as well.
4. **Where the AI was wrong, and how it was caught:**
   - **Wrong values in D04.** In the first D04 run the model quoted just "mg", which was too short to ground, so the dose lost its unit. The checker exposed it, a rule was added to the prompt, and D04 was re-recorded.
   - **The server didn't start.** Spring treated relative paths as web resources. This only showed up when we started the real server, so a test now starts it.
   - **A test that checked nothing.** One test compared JSON number types instead of values, and the key scan was quoted wrongly and checked nothing. Both are fixed.
   - **Found just before submitting by asking for real testing.** Replay on Windows wrote Windows line endings, so every output looked changed to git. With twelve documents the page scrolled the header off screen. A malformed request returned a different error shape. All three are fixed, and the first has a test.
   - **Windows start-up.** `./start.sh` and `./replay.sh` need bash, so they did nothing in the default VS Code terminal on Windows (PowerShell). I added `start.cmd` and `replay.cmd` and ran both from PowerShell: the screen starts, and replay leaves `out/` unchanged.
5. **Questions of mine that changed the result:**
   - I asked for every step to be laid out before any code was written. We agreed the architecture and data flow first.
   - Before submitting, I asked whether every API had really been tested. That moved the checks from unit tests to a running server and a fresh clone, which found the three bugs above.
   - I asked whether the project really starts with one command, as the brief requires. That found the Windows start-up gap above.
6. **The API key never left my machine.** I set it as an environment variable myself and never pasted it into the chat. Files and the git history were checked for it before pushing.

**Where I would not trust it alone:** a confidence level is the model's own opinion of its answer, not proof. Every value is therefore grounded in a quote at exact positions, checked against the catalog, and shown next to its source so a reviewer can confirm it.

**What I take from it:** the AI was fast at writing code and good at laying out choices. What it could not do by itself was know when something was really finished. Running the checker, starting the real server, cloning the repository fresh and clicking through the screen found problems that the unit tests had passed.

The prompts I gave the AI for the UI design are in [docs/ui-design-prompt.md](docs/ui-design-prompt.md).
