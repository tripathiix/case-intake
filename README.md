# Case intake

A small version of an adverse-event intake system. A Java 21 / Spring Boot 3 pipeline asks a language model for the fields in `catalog/field_catalog.json`, grounds every value in a quote from the document, and writes `out/<DOCUMENT_ID>.json`. A Spring Boot REST API serves the outputs, and a React 19 + TypeScript screen lets a reviewer check each value against its source.

Design decisions, results and how AI tools were used: [NOTES.md](NOTES.md).

## Start the review screen (no API key needed)

Requirements: Java 21, Node 20+.

```bash
./start.sh          # macOS, Linux, or Git Bash on Windows
```

```powershell
.\start.cmd         # Windows: PowerShell, cmd, or the default VS Code terminal
```

Then open **http://localhost:5173**. Ctrl+C stops both. This builds and starts the backend on port 8787, serving the committed `out/` and `documents/`, and starts the UI. Set `BACKEND_PORT` to use another port.

If you prefer two terminals:

```bash
cd backend && ./mvnw spring-boot:run      # API on http://localhost:8787
cd ui && npm ci && npm run dev            # UI on http://localhost:5173
```

On the screen: click a field to highlight its quote, or a highlighted quote to select its field. Accept, reject, edit or undo each field; decisions are saved in `reviews/`. Keyboard: `j`/`k` next and previous field, `a` accept, `r` reject, `u` undo. "Needs attention" shows the risky fields not reviewed yet. A document that duplicates another shows a banner that opens both side by side.

## Rebuild `out/` from the recordings (no key, no network)

```bash
./replay.sh                        # with the committed catalog
./replay.sh path/to/catalog.json   # with another catalog
```

On Windows without bash: `.\replay.cmd` or `.\replay.cmd path\to\catalog.json`. Afterwards `git status` shows no change in `out/`.

With a changed catalog, recorded values are re-checked against it. A value that no longer passes, or a field the recordings do not cover (for example a newly added one), comes out `unknown` with a note that says why.

## Run the pipeline against the model

Provider and model used: **Google Gemini, `gemini-3.8-flash`** (free tier), temperature 0, JSON output.

```bash
export GEMINI_API_KEY=...                      # never committed; read from the environment only
cd backend
./mvnw -q -DskipTests package
java -jar target/case-intake-0.0.1-SNAPSHOT.jar --mode=extract                 # every document, stretch/ included
java -jar target/case-intake-0.0.1-SNAPSHOT.jar --mode=extract --only=D04      # some documents
```

In PowerShell, set the key with `$env:GEMINI_API_KEY = "..."` and build with `.\mvnw.cmd -q -DskipTests package`; the `java -jar` lines are the same.

A new document: drop `D09.txt` into `documents/` (or a subfolder) and run with `--only=D09`. It appears in the UI on refresh.

Each call is recorded to `fixtures/<DOCUMENT_ID>.json` (the API key travels only in a request header and is never written). After every run the pipeline also rewrites `out/duplicates.json` from all outputs.

Switching provider is configuration only:

| Variable | Default | Meaning |
|---|---|---|
| `LLM_PROVIDER` | `gemini` | `gemini`, or `openai` for any OpenAI-compatible endpoint (OpenAI, Groq, OpenRouter, Ollama) |
| `LLM_MODEL` | `gemini-3.8-flash` | the provider's model name |
| `LLM_BASE_URL` | Gemini API root | e.g. `https://api.groq.com/openai/v1` |
| `GEMINI_API_KEY` / `LLM_API_KEY` | | the key, from the environment |
| `LLM_MIN_INTERVAL` | `7s` | minimum gap between requests (requests-per-minute limits) |

## Tests (offline)

```bash
cd backend && ./mvnw test            # (.\mvnw.cmd test in PowerShell) pipeline, catalog changes, replay = committed out/, API, real server
cd ui && npm test                    # review screen with a made-up catalog
cd ui && npx tsc --noEmit            # type check
python tools/check.py --catalog catalog/field_catalog.json --answers answers --out out --docs documents
```

## Layout

```
backend/    Spring Boot: pipeline command (--mode=extract|replay) and REST API (default)
  catalog/      catalog loading and validation          extraction/  prompt, parsing, grounding, assembly
  llm/          provider clients, rate limits, fixtures documents/   reading the documents folder
  review/       reviewer decisions (reviews/<id>.json)   duplicates/  same case in two documents
  api/          GET /api/catalog, /api/documents, /api/documents/{id}, /api/duplicates
                PATCH /api/documents/{id}/cases/{caseIndex}/fields/{fieldId}  {"decision": "accepted"|"rejected"|"edited"|"pending", "value"}
ui/         React 19 + TypeScript review screen (Vite)
catalog/ documents/ schema/ answers/ tools/   exercise material
fixtures/   recorded model exchanges            out/   outputs for D01–D08, S01–S04, and duplicates.json
reviews/    reviewer decisions (git-ignored, created when you review)
docs/       the brief, glossary and the UI design prompt
```
