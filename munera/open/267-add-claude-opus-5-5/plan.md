# Plan — 267 Add Claude Opus 5.5

## Approach

Follow `mementum/memories/add-built-in-model-procedure.md` exactly. Every
provider fact this entry needs is already **verified** in design.md (live
`/v1/models` probe plus pricing page, 2026-09-23) except
`:supports-mid-conversation-system-messages`, which is design decision
6's sanctioned **placeholder** (unpublished; open question 1, whose
confirming probe is deferred with no owner). So no fact-gathering *work*
remains in this task — the one unverified attribute is deferred, not
pending. This is a
pure keyed-data addition — no provider/dispatch/model-selection code
changes — with the single accepted exception recorded in design decision
10 (thinking-off shape), which requires no code, test, or doc change.

Key decisions (all fixed by design.md, restated here for execution):

- Catalog key `:opus-5.5` placed immediately after `:opus-5` in
  `components/ai/src/psi/ai/models/anthropic_catalog.clj`, with the full
  attribute table of design decisions 1–7 (identity/transport, limits,
  thinking/reasoning flags, image/text,
  `:supports-mid-conversation-system-messages true` as the sanctioned
  placeholder, verified pricing 4.0/20.0/0.2/5.0).
- `:context-window 1000000` chosen from `max_input_tokens` (evidence,
  not mirrored, per the never-mirror rule).
- Add `:opus-5.5` to `anthropic-json-schema-native-model-keys` in
  `psi/ai/models.clj` (the established two-site edit).
- Tests at every boundary the memory names: dedicated
  `opus-5-5-catalog-entry-test` pinning the full attribute table,
  registry lookup, structured-output effective capability, `/model`
  user-command path, gated live `target-model-ids`, plus the
  model-selection invariance test (literal expected values
  `{:provider :openai :id "gpt-5-nano"}`, `:ambiguous? false` for
  `:helper` and `:auto-session-name` roles).
- Docs: only `doc/tui.md` "Model, speed, and effort commands" — promote
  `claude-opus-5-5` to lead id, demote `claude-opus-5` into the trailing
  parenthetical, drop no id, state mid-conversation system-message
  support flatly.
- CHANGELOG `[Unreleased] → Added`, scoped to the new model only; no
  placeholder or preserved-thinking disclosure (explicitly deferred by
  design).

Deliberate non-actions (design.md; implementation must not "fix" these,
each verified by a slice-4 check):

- No provider, dispatch, or model-selection source change.
- No `ramora/META.md` sentence for `:opus-5.5` — the recorded deviations
  are generic to the Anthropic adaptive-thinking request path, not
  model-scoped policy.
- No edit to `:opus-5`'s catalog row, including its pricing (which is
  itself a 4.8-mirrored placeholder per CHANGELOG.md:15). The catalog
  diff must be purely additive.

## Risks

- **Preserved-thinking prefix binding** (design caveat): accepted,
  non-blocking, no work in this task. Silent reasoning loss on this
  account; 400s possible for post-2026-08-31 accounts. Follow-up owns it.
- **Thinking-off request shape** (decision 10): accepted as-is; no
  observable closure condition.
- **Mid-conversation system-message flag** is a sanctioned placeholder
  (decision 6, open question 1); pinned by the catalog-entry test so it
  cannot drift unnoticed, but not verified.
- **Gated live test** skips without credentials — local green does not
  prove the live id path (task-247 shape); the id is already
  live-verified, mitigating this.
- Model-selection invariance rests on `gpt-5-nano` remaining cheapest;
  the test asserts literal pre-change values, so any concurrent catalog
  change surfaces as a test failure, not silent drift.

## Slice order

1. **Catalog data** — `:opus-5.5` entry + native JSON-Schema key set
   (two-site edit).
2. **Tests** — catalog-entry, registry, structured-output,
   user-command, model-selection invariance, gated live target-id set.
3. **User-visible surfaces** — `doc/tui.md` bullet, CHANGELOG entry.
4. **Verification** — `bb test`, plus a namespace-scoped integration run
   (`clojure -M:test --focus psi.ai.providers.anthropic-models-api-test`,
   which loads the `^:integration` namespace `bb test` skips; expected
   green-by-skip without credentials — not the repo-wide
   `bb clojure:test:integration`, whose 13 unrelated namespaces are
   environment-dependent), `clj-kondo` over the edited Clojure files
   (exact path set pinned in steps.md slice 4), and the three
   git-diff verifications: no out-of-scope source change, purely
   additive catalog diff, and the two deliberate non-actions — all three
   run against the single base pinned in steps.md slice 4 (the parent of
   this task's first commit), compared to the working tree, so they hold
   regardless of how slices 1-3 are committed. No
   separate coherence step is owed — doc/tui.md and the CHANGELOG are
   authored in slice 3 and their agreement with the shipped catalog
   entry is covered by the scope check.
