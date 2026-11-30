# Implementation notes — 267

## Slice 1 — Catalog and capability membership (2026-09-24)

- Added `:opus-5.5` immediately after `:opus-5` with the design's verified id,
  limits, flags, and pricing. `:opus-5` remains unchanged.
- Added the key to `anthropic-json-schema-native-model-keys`, so existing
  metadata-driven structured-output dispatch selects native Anthropic JSON Schema.
- Ran `clj-paren-repair` and namespace-scoped `clj-kondo`; both source files are
  clean. Slice 2 must add the boundary tests before broader verification.

## Slice 2 — Boundary tests (2026-09-24)

- Added state-based catalog/registry, effective structured-output, `/model` command,
  resolve-role, and gated live-target-set coverage. The tests use real catalog and
  command collaborators; no mocks or interaction assertions were introduced.
- The full catalog test intentionally pins `:id` in addition to the sibling Opus 5
  test's attributes, satisfying this task's full-table criterion. The resolve test
  proves both affected roles still select OpenAI `gpt-5-nano` without ambiguity.
- Focused registry, selection, and commands tests passed; the opt-in Anthropic
  integration namespace loaded and passed via its credential-free skip path.
- Slice 3 remains: update the scoped CHANGELOG entry and the definitive TUI
  capability-enumeration bullet. `.psi/project.edn` was already modified outside
  this task and remains untouched.

## Review log

- architectural review added 3 new design steps

Context loaded for the review (useful for later passes):

- `:opus-5.5` as a catalog key and "entry is pure keyed data" hold for the
  catalog/structured-output sites: `anthropic_catalog.clj` entries are uniform
  maps and `anthropic-json-schema-native-model-keys` in `models.clj` is a plain
  key set; nothing dispatches on model identity.
- The one place the "pure keyed data" premise leaks is thinking: adaptive
  thinking is selected by `:adaptive-thinking`, but *disabling* thinking is an
  absence (no `thinking` key) driven by `:thinking-level :off` in
  `providers/anthropic/request.clj`, with no metadata key to forbid it. That is
  why open question 2 was classified actionable rather than deferrable.
- The only doc mentioning a concrete Opus id is `doc/tui.md`.
  (Corrected in the pass-7 closure: `ramora/META.md:40` *does* enumerate model
  ids — `gpt-5.6`, `gpt-5.5`, `gpt-6-astra` — as per-model OAuth-runtime policy.
  design.md now carries an explicit meta-model disposition; no META edit is
  required for `:opus-5.5`.)
- ambiguity review added 2 new design steps

Checked and deliberately not filed as ambiguities:

- "the gated live provider API test's target-id set" resolves to a single site,
  `target-model-ids` in `components/ai/test/psi/ai/providers/anthropic_models_api_test.clj`;
  discoverable, so not ambiguous.
- The acceptance criterion's "including the placeholder pricing" contradicts the
  verified-pricing section rather than under-specifying it; left for the
  inconsistency pass.
- inconsistency review added 3 new design steps

- Checked against sources rather than assumed: the "cheaper on every axis"
  claim holds against the `:opus-5` entry (5.0/25.0/0.5/6.25 → 4.0/20.0/0.2/5.0,
  cache read exactly 2.5x), and the Context claim that the catalog "stops at
  :opus-5 / :fable-5 / :sonnet-5" matches `anthropic_catalog.clj`. No follow-ups
  filed for either.

## Guidance for addressing the design-steps

All 8 steps are design-edit work on design.md only — no code, tests or docs
change while closing them. Scope stays frozen: none of the findings needs the
scope boundary moved, and no step raised a `SCOPE_QUESTION:`.

Principles to hold:

- design.md deliberately delegates procedure to
  `mementum/memories/add-built-in-model-procedure.md` as sole authority; keep
  edits localized (add/refine a decision, criterion or disposition) and do not
  restate the memory's steps back into the design.
- Evidence-vs-inference labelling is the through-line of three of the findings
  (verified pricing, measured probe rows, disposition of open questions). When
  correcting them, mark each claim as verified, measured, or inferred rather than
  smoothing the wording.
- Two steps only need a disposition sentence, not new investigation: the
  architecture step's thinking-off finding and the ambiguity step's open
  question 1. Deciding "accepted for this slice" is a legitimate resolution.

Project files the steps touch or cite:

- `components/ai/src/psi/ai/models/anthropic_catalog.clj` — entry site, sibling shapes
- `components/ai/src/psi/ai/models.clj` — `anthropic-json-schema-native-model-keys`
- `components/ai/src/psi/ai/providers/anthropic/request.clj` — `thinking-param`,
  `thinking-level->effort`, `effort-override->effort`
- `components/ai/test/psi/ai/providers/anthropic_models_api_test.clj` — `target-model-ids`
- `doc/tui.md` — "Model, speed, and effort commands" capability enumeration

## Design-steps closure (all 8 closed)

- All edits were confined to design.md; no code, test or doc changes yet.
- No `SCOPE_QUESTION:` items existed, so nothing is deferred to the user.
- Open questions renumbered: the old question 2 (thinking cannot be disabled)
  became **decision 10**; old 3/4 (tiered pricing, transport) are now 2/3.
  Any later text citing "open question 3/4" means the new 2/3.
- Verified against source while closing: `thinking-param` returns `nil` for
  `:thinking-level :off` (request.clj:56), and effort mapping tops out at
  `:xhigh → "highest"` (request.clj:46-50) — no `max`.
- `doc/tui.md` edit site is the bullet at doc/tui.md:68-71; the
  `claude-opus-4-8` clause in the same bullet is the shape to mirror for the
  new `claude-opus-5-5` mention.

## Review log (pass 4)

- architectural review added 2 new design steps

- Both findings are about *surfaces the catalog feeds*, not the entry itself.
  Verified in source: `model_selection.clj` `catalog-view` → `candidate-pool`
  (`:resolve` = whole catalog) → `rank-candidates` (role defaults for `:helper`
  and `:auto-session-name` carry `:input-cost`/`:output-cost` strong
  preferences; `:ambiguous?` fires on a full-preference tie). This is why
  "a new model is pure keyed data" leaks a second time — first thinking-off
  (decision 10), now resolve-mode ranking.
- The CHANGELOG finding is classified actionable on convention grounds (`λ
  changelog` category semantics + sibling entry shape at CHANGELOG.md:10-15),
  not because the disclosure is wrong; it is a placement question resolvable
  inside the frozen scope.
- No `SCOPE_QUESTION:` raised: neither finding needs the scope boundary moved.

## Review log (pass 5)

- ambiguity review added 3 new design steps

- All three are missing *closure conditions* rather than missing facts; each is
  resolvable by one sentence in design.md, no new investigation.
- Re-read only `doc/tui.md:60-78` (the sole in-scope doc site) to ground the
  first two; the bullet names two ids in one sentence, which is why "same shape
  as the existing claude-opus-4-8 mention" does not determine the end-state.
- Checked and deliberately not filed: open question 3 (transport) and question 2
  (tiered pricing) both name an owning task and an explicit defer, so they are
  under-determined by design rather than ambiguous.
- The decision 6 hedging question is filed as ambiguity (what the doc must
  claim), not as a placeholder/verified inconsistency — pass 3 already handled
  the pricing-vs-placeholder wording separately.

## Review log (pass 6)

- inconsistency review added 2 new design steps

- Both findings sit on acceptance criterion 2, which pass 3 rewrote; the rewrite
  fixed the pricing/placeholder wording but pulled decision 6's placeholder
  under the word "verified" and left "full" undefined against the real entry
  shape.
- Verified by targeted re-read of `anthropic_catalog.clj:186-202`: the `:opus-5`
  entry's full key set is `:id :name :provider :api :base-url
  :supports-reasoning :adaptive-thinking
  :supports-mid-conversation-system-messages :supports-images :supports-text
  :context-window :max-tokens` + four costs. Design decisions 1-7 cover all but
  `:name :provider :api :base-url` (and `:id`, which is fixed by the facts table).
- Checked and not filed: decision 4's "matching the `:opus-4.7`+ shape" is
  accurate — `:opus-4.7` still exists (anthropic_catalog.clj:149) and `:opus-5`
  carries `:supports-reasoning true` with `:adaptive-thinking true`, so the
  facts table's "extended thinking not supported" does not contradict
  `:supports-reasoning true`.
- Checked and not filed: Context delegates edit sites/ordering to the memory as
  "sole authority" while Scope enumerates in-scope sites. Not a contradiction —
  Scope fixes *this slice's* boundary, the memory fixes procedure — so no
  follow-up, and no scope question.

## Guidance for addressing the pass 4-6 design-steps (8 open)

All 8 open steps are again design.md-only edits; no code, test or doc change is
needed to close them. Scope stays frozen and no `SCOPE_QUESTION:` is outstanding.

Principles to hold:

- Most steps are answered by *deciding and stating*, not by investigating. Two
  of them (decision 10's closure condition, the doc placeholder hedging) are
  legitimately closed by one explicit sentence choosing an option.
- Keep the evidence vocabulary disciplined: verified (provider API / vendor
  page), measured (the probe table), inferred (doc rules applied to psi),
  placeholder (decision 6). Two pass-6 findings exist precisely because
  "verified" was applied to a placeholder — do not smooth that back over.
- Acceptance criterion 2 is the hot spot: it has now been rewritten once and
  each rewrite has introduced a new defect. Reword it so every attribute it
  demands is traceable to a decision, and it stays satisfiable by a single test.
- The architecture step about `model-selection` is the one step that may require
  a *new* acceptance criterion rather than a wording fix; prefer asserting
  no-change over describing intended new resolution outcomes.

Project files these steps cite (beyond those already listed above):

- `components/ai/src/psi/ai/model_selection.clj` — `catalog-view`,
  `candidate-pool` (`:resolve` = whole catalog), `rank-candidates`,
  `role-defaults-map` cost preferences
- `components/ai/test/psi/ai/model_selection_test.clj` — existing resolver
  coverage; no whole-catalog count assertions, so an added model does not break
  it mechanically
- `doc/tui.md:66-71` — the single bullet whose end-state two steps pin
- `CHANGELOG.md:9-15` — sibling `Added` entry shape for Opus 5 / gpt-6-astra,
  the precedent the changelog-scoping step is measured against

## Design-step pass (all steps closed, 2026-09-23)

All 15 design steps are now checked; design.md-only edits, no code/doc/test
change made. No `SCOPE_QUESTION:` items were present, so nothing is deferred to
the user.

Facts discovered while closing them, for implementation:

- Cheapest catalog entries by `:input-cost` are `claude-3-5-haiku-20241022` and
  `claude-haiku-4-5`, both `1.0` (`rg ":input-cost" components/ai/src/psi/ai/models/`
  gives the whole distribution: 1.0, 3.0, 5.0, 10.0, 15.0). `:opus-5.5` at `4.0`
  therefore cannot enter the top two for the `:helper` /
  `:auto-session-name` roles, which is why the design asserts *unchanged*
  resolve-mode outcomes rather than a new outcome.
- `rank-candidates` computes `:ambiguous?` from the top **two** ranked
  candidates only, so enlarging the pool below the top two cannot flip it. The
  new resolver test only needs to assert selected candidate + `:ambiguous?` for
  those two roles; it does not need whole-pool assertions.
- `:interactive` role has empty strong/weak preferences, so its `:ambiguous?` is
  already `true` and stays `true`. Do not write a test that reads this as a
  regression.
- The `:opus-5` map (anthropic_catalog.clj:186-202) is the exact key order to
  mirror; decision 1 now names the identity/transport keys explicitly so the
  catalog-entry test has a determinate full attribute list.
- `doc/tui.md:68-71` is one bullet naming two ids; the pinned end-state keeps
  both existing ids and adds the new one as lead, so the edit is a rewrite of
  that bullet, not an insertion.

Decisions taken in this pass (each closes a step; do not relitigate without the
user):

- CHANGELOG `Added` entry is scoped to the new model only. The preserved-thinking
  disclosure is deferred with the unfiled follow-up — this task writes **no**
  CHANGELOG sentence about it.
- Decision 10 has no observable closure condition: no test, no doc, no CHANGELOG.
- The doc's mid-conversation system-message claim is stated flatly, unhedged.

## Review log (pass 7)

- architectural review added 1 new design step

- Only new finding is the *meta* layer: `ramora/META.md:40` is per-model policy
  precedent (catalog exposure vs runtime support), contradicting the pass-1 note
  that ramora enumerates no model ids. Classified actionable because
  `change_chain` puts meta before spec/tests/code and the design is silent on it;
  resolvable by one disposition sentence, so no scope move and no
  `SCOPE_QUESTION:`.
- Checked and deliberately not re-filed: decision 10 leaves `/thinking off`
  reachable while producing an unsupported request shape, which sits against
  `λ shape(x). unreachable > forbidden`. The pass-1 step already surfaced it and
  the design consciously accepted it with a stated closure condition — not a new
  finding.
- Checked and not filed: `doc/configuration.md` mentions `claude-opus-4-8` only
  in illustrative config examples (lines 45, 174), not a capability enumeration,
  so `doc/tui.md` remains the sole in-scope doc surface as the design states.

## Review log (pass 7, ambiguity)

- ambiguity review added 1 new design step

- Sole finding is the pass-4-derived model-selection criterion: "unchanged from
  before" is unobservable post-change, and the suite's idiom is literal expected
  values (`model_selection_test.clj:425-473,559`). Classified actionable because
  the close condition differs between the two readings (named expectations vs a
  baseline comparison that cannot be written).
- Checked and deliberately not filed: the `doc/tui.md` end-state, decision 10's
  "no observable closure condition", open question 1's disposition and the
  CHANGELOG scoping all now state an explicit choice after the pass-5/6 closures,
  so they are decided rather than ambiguous. The live-provider target-id set
  resolves to one site (already recorded in an earlier note).

## Review log (pass 7, inconsistency)

- inconsistency review added 1 new design step

- The finding is the one remaining unlabelled evidence claim in design.md;
  everything else the earlier passes touched now carries verified/measured/
  inferred/placeholder labels. Note the `thinking` facts row is about the
  `enabled`/budget_tokens shape only — do not read it as evidence that thinking
  is mandatory.
- Checked and deliberately not filed: "the single exception recorded in decision
  10" does not contradict the Scope paragraph about `model_selection.clj` —
  ranking consumes metadata generically and the design asserts outcomes
  unchanged, so the resolver is an affected surface, not a second exception to
  the "pure keyed data" premise.

## Guidance for addressing the pass-7 design-steps (3 open)

All 3 are design.md-only edits: one disposition sentence (meta), one criterion
rewording (model-selection), one evidence relabel (decision 10). No code, test or
doc change closes them. Scope frozen; no `SCOPE_QUESTION:` outstanding.

Principles to hold:

- Prefer *deciding and stating* over investigating. The meta step is legitimately
  closed by "no META statement needed because the deviations are generic to the
  Anthropic adaptive-thinking request path, not model-scoped policy" — but say it,
  don't leave it implicit.
- Keep the verified/measured/inferred/placeholder vocabulary intact. The decision
  10 step exists because one claim escaped it; relabelling is the fix, softening
  the surrounding prose is not.
- Acceptance criterion 2 and the model-selection criterion have each been rewritten
  once already and each rewrite introduced a defect. When pinning the
  model-selection criterion, name concrete expected values traceable to the facts
  recorded in the earlier closure note (cheapest entries are `:input-cost 1.0`;
  `:ambiguous?` derives from the top two only; `:interactive` is already `true`).
- Fix the stale pass-1 implementation.md claim ("ramora/ enumerate no model ids")
  in place rather than leaving a contradicted note for a later pass to re-derive.

Project files these steps cite (beyond those already listed above):

- `ramora/META.md:40` — per-model catalog-exposure-vs-runtime-support precedent
- `components/ai/test/psi/ai/model_selection_test.clj:425-473,559` — the literal
  `(:candidate …)` / `(:ambiguous? …)` assertion idiom the criterion must match
- `components/ai/src/psi/ai/providers/anthropic/request.clj:56` — `thinking-param`
  returning `nil` for `:thinking-level :off`, the only source behind decision 10
- `doc/configuration.md:45,174` — `claude-opus-4-8` appears only as illustrative
  config, confirmed not a doc surface for this task

## Design-step pass 7 closure (all 3 closed, 2026-09-23)

design.md-only edits. No `SCOPE_QUESTION:` items existed, so nothing is deferred
to the user.

Facts discovered while closing, needed by implementation/review:

- **Measured, not assumed**: `:resolve`-mode selection with the built-in catalog
  (`(registry/init! {})`, no user models) returns `:ok` /
  `{:provider :openai :id "gpt-5-nano"}` / `:ambiguous? false` for **both**
  `:helper` and `:auto-session-name`. The ranked top three are `gpt-5-nano`,
  `gpt-5-mini`, `gpt-5.1-codex-mini`. The new resolver test asserts exactly
  these literals.
- The earlier closure note's "cheapest catalog entries are the Anthropic haikus
  at `:input-cost 1.0`" was **Anthropic-only** and therefore wrong for the
  whole-catalog pool: OpenAI built-ins live in
  `components/ai/src/psi/ai/models.clj` (not a `models/openai_catalog.clj`) and
  go down to `gpt-5-nano` at `0.05`. Scope in design.md is corrected; the
  conclusion (`:opus-5.5` at `4.0` cannot reach the top two) is unchanged and
  now has a wider margin.
- Repro for the measurement: `clojure -M` with
  `psi.ai.model-registry/init!` + `psi.ai.model-selection/resolve-selection`
  (`{:request {:mode :resolve :role role}}`); `catalog-view` is the `:catalog`
  default, so it need not be passed.
- Decision 10 no longer asserts any provider fact about mandatory thinking: the
  verified part is psi-side (`thinking-param` → `nil` for `:thinking-level
  :off`), the unsupported-shape consequence is labelled inferred. Do not
  reintroduce "Opus 5.5 is documented as…" without a citation.
- Meta disposition is now recorded in design.md Scope: no `ramora/META.md` edit
  for this task. Do not add one.

## Review log (pass 8, architecture)

- no architectural review feedback

- Checked and deliberately not filed: the entry gains a *third* derived facet not
  named in design.md — `annotate-model`'s computed `:cost-tier`
  (`components/ai/src/psi/ai/models.clj:465-471`). At `:input-cost 4.0` /
  `:output-cost 20.0` the new entry computes `:medium`, whereas `:opus-5`
  (5.0/25.0) computes `:high`, so `:opus-5.5` is the first Opus at `:medium`.
  Not actionable: `:cost-tier` is derived, never stored, and the only consumers
  that *filter* on it require `#{:zero :low}` (context-manager
  `context_manager.clj:318`, auto-session-name `auto_session_name.clj:218`), so
  `:medium` can never survive their required filter. The rank-path effect is
  already covered by the design's model-selection acceptance criterion.
- Also re-confirmed additive-only architecture: `anthropic-json-schema-native-model-keys`
  is a plain key set, `built-in-structured-output-capability` dispatches on
  `:api` + set membership, and no site dispatches on a model *identity*, so the
  "pure keyed data" premise holds for every site this slice touches (its two
  recorded leaks — decision 10 and resolve-mode ranking — remain the only ones).

## Review log (pass 8, ambiguity)

- no ambiguity review feedback

- Every criterion now names a determinate close condition; the four candidates
  re-checked this pass against source rather than assumed:
  - "gated live provider-API target-id set" is one `def`
    (`anthropic_models_api_test.clj:8`) consumed by *both* gated deftests
    (list at :49, retrieve at :56), so one edit satisfies the criterion — no
    choice left open.
  - Criterion 2's "full attribute table" is scoped by "fixed by decisions 1–7"
    and then enumerated, so it means the authored keys field-wise; it does not
    reach `annotate-model`'s derived `:cost-tier`/provider defaults (the
    ambiguity that task 259 had to file). Do not read it as whole-map equality —
    `find-model` returns the annotated map.
  - The `doc/tui.md` end-state criterion is satisfiable verbatim against the live
    bullet (doc/tui.md:67-71): three ids, new one as lead, both existing ids kept
    in the trailing parenthetical.
  - The CHANGELOG "shape of the sibling entries" resolves to CHANGELOG.md:15
    (Opus 5). Note that sibling sentence discloses *placeholder* pricing; this
    entry must not, since 267's pricing is verified — the design's
    no-disclosure criterion already says so, so this is a shape-not-content
    mirror.

## Review log (pass 8, inconsistency)

- inconsistency review added 1 new design step

- Classified actionable on the design's *own* evidence discipline (the
  through-line of passes 3/6/7): every other claim now carries a
  verified/measured/inferred/placeholder label, and this comparative gloss
  silently treats `:opus-5`'s placeholder pricing as a published baseline.
  Closable by one clause; no new investigation, no scope move, no
  `SCOPE_QUESTION:`.
- Source for the finding, so it is not re-derived: `:opus-4.7`, `:opus-4.8` and
  `:opus-5` all carry identical 5.0/25.0/0.5/6.25 pricing in
  `anthropic_catalog.clj`, and CHANGELOG.md:15 discloses Opus 5's pricing as a
  4.8 placeholder.
- Checked and deliberately not filed: the same placeholder fact means psi's
  catalog currently understates/overstates Opus 5's real price — that is a
  defect in a *different* entry and correcting it would widen this slice's
  boundary, so it stays out. Whoever verifies Opus 5 pricing owns it.
- Checked and not filed: decision 4's `:opus-4.7`+ shape reference, the
  cheapest-entry figures in Scope, and the "catalog stops at
  :opus-5/:fable-5/:sonnet-5" Context claim all still match source after the
  pass-7 edits.

## Guidance for addressing the pass-8 design-step (1 open)

The single open step is a design.md-only edit to one gloss in the Verified
pricing section; no code, test, doc or CHANGELOG change closes it. Scope frozen;
no `SCOPE_QUESTION:` outstanding.

Principles to hold:

- Relabel, do not soften. The fix is naming what the baseline is, not removing
  the word "cheaper" or hedging the verified figures — the four Opus 5.5 prices
  stay exactly as decision 7 states them.
- Do not turn this into a claim *about* `:opus-5`. The design must not assert
  what Opus 5 really costs; it only stops treating the catalog's 4.8-mirrored
  numbers as a published price.
- The "never mirror" rule still applies to this entry on its own terms (memory:
  `mementum/memories/add-built-in-model-procedure.md`, which mandates it for
  `:context-window`). If the comparative gloss is dropped rather than relabelled,
  keep the point that 267's pricing came from evidence, not from the sibling.

Project files this step cites (beyond those already listed above):

- `components/ai/src/psi/ai/models/anthropic_catalog.clj` — `:opus-4.7`,
  `:opus-4.8`, `:opus-5` share 5.0/25.0/0.5/6.25, the identity that makes the
  baseline a placeholder
- `CHANGELOG.md:15` — the Opus 5 `Added` entry's explicit placeholder disclosure
  (also the shape precedent this task's own entry mirrors, minus that disclosure)

## Pass-8 outcome (design-steps complete)

All design-steps are now checked; no `SCOPE_QUESTION:` items exist in this task.

- The Verified pricing gloss was **relabelled, not dropped**: it now says the
  Opus 5.5 figures are lower than "the values `:opus-5` currently carries",
  names that baseline as a 4.8 placeholder (evidence: identical 5.0/25.0/0.5/6.25
  across `:opus-4.7`/`:opus-4.8`/`:opus-5` in
  `components/ai/src/psi/ai/models/anthropic_catalog.clj`, plus CHANGELOG.md:15),
  and states explicitly that no claim about the real Opus 5 ↔ Opus 5.5 cost
  relationship follows. The four verified prices (4/20/0.20/5) are untouched.
- The "never mirror" point is preserved but re-derived: mirroring would have
  carried the 4.8 placeholder into a model with published prices.
- Added an explicit out-of-scope sentence: correcting `:opus-5`'s placeholder
  pricing is not part of 267. Implementation must not touch `:opus-5`'s row.
- Nothing downstream changes: decision 7's relative-cost facts, the
  model-selection acceptance criterion (which depends on `:opus-5.5` ranking
  strictly below `:opus-5` on the catalog's *stored* numbers, whatever their
  provenance), and the CHANGELOG/doc criteria are all unaffected by this edit.

## Review log (pass 9, architecture)

- no architectural review feedback

- The only design.md delta since pass 8 was the Verified-pricing evidence
  relabel plus the explicit "correcting `:opus-5`'s placeholder pricing is out
  of scope" sentence. Neither touches an architectural surface: the
  model-selection criterion depends on the catalog's *stored* numbers, whatever
  their provenance.
- Re-confirmed the consumer inventory is complete for this slice: outside
  `munera/`/`mementum/`, concrete Opus ids appear only in `CHANGELOG.md`,
  `doc/tui.md`, `models.clj` (native JSON-Schema key set),
  `anthropic_catalog.clj`, `model_registry_test.clj` and
  `anthropic_models_api_test.clj` — all already in the design's scope or
  acceptance criteria.
- Checked and deliberately not filed: no test asserts a catalog *size*
  (`model_registry_test.clj:649` only asserts `pos?`), so the additive entry
  cannot break an existing assertion mechanically.

## Review log (pass 9, ambiguity)

- no ambiguity review feedback

- The pass-8 design delta (Verified-pricing evidence relabel + the "`:opus-5`
  pricing is out of scope" sentence) introduces no new close condition: it is
  descriptive prose, and the out-of-scope sentence is determinate (implementation
  must not edit `:opus-5`'s row).
- Every acceptance criterion still resolves to a single reading; the four
  previously-at-risk ones (criterion 2's attribute list, the model-selection
  literals, the `doc/tui.md` end-state, the CHANGELOG scoping) were each pinned
  by an explicit choice in passes 5-7 and none was reopened.

## Review log (pass 9, inconsistency)

- no inconsistency review feedback

- The pass-8 relabel resolved cleanly and introduced no new conflict: re-verified
  against `anthropic_catalog.clj:186-202` that `:opus-5` is
  1000000/128000/5.0/25.0/0.5/6.25, so decision 2's "happens to equal the
  `:opus-5` value", decision 7's "lower on every axis (cache reads by 2.5x)"
  (0.5 → 0.2) and decision 1's identity/transport key list are all accurate.
- Note for implementation: `:max-tokens 128000` (decision 3) also coincides with
  the sibling's value. Like `:context-window`, it is chosen from the provider
  facts table, not mirrored — the coincidence is not evidence of mirroring and
  needs no further labelling.
- Checked and deliberately not filed: the design labels only `:opus-5`'s
  *pricing* as a 4.8 placeholder, while CHANGELOG.md:15 also names
  context-window and max-tokens as placeholders. Not an inconsistency — the
  design makes no claim about `:opus-5`'s limits, and extending the labelling
  there would be about a different entry.

## Pass-9 outcome (design stable — no design-steps added)

All three lenses ran clean in pass 9, so design-steps.md has no open items and
design.md needs no further edits. The next slice is implementation, not design
repair.

Principles to hold from here:

- design.md is now **closed for rewording**. Acceptance criterion 2 and the
  model-selection criterion were each rewritten twice and each rewrite
  introduced a defect; if implementation finds one unsatisfiable, change the
  implementation or raise it as a finding — do not quietly re-word the criterion.
- The verified/measured/inferred/placeholder vocabulary is load-bearing. Carry it
  into any new note; three separate design-steps existed only because a claim
  escaped it.
- Procedure remains delegated to
  `mementum/memories/add-built-in-model-procedure.md` as sole authority (edit
  sites + ordering). design.md holds only Opus-5.5-specific facts and decisions;
  do not restate the memory into either file.
- Two deliberate non-actions that implementation must not "fix": no
  `ramora/META.md` sentence, and no edit to `:opus-5`'s catalog row (including
  its placeholder pricing).

Where the implementation facts already live in this file (do not re-derive):
edit sites and the `:opus-5` key order in the pass-6/7 closure notes; the
measured `:resolve`-mode literals and their repro in the pass-7 closure note;
the derived `:cost-tier` analysis in the pass-8 architecture note.

## Review log (plan pass 1, ambiguity)

- ambiguity review added 3 new design steps

- Scope of this pass was plan.md + steps.md only (design.md closed for rewording
  by the pass-9 outcome note); all three findings are under-specified *close
  conditions* in steps.md slice 2/4, not design defects, and none reopens a
  design decision.
- Context loaded for the findings, so later steps need not re-derive it: sibling
  `opus-5-catalog-entry-test` is `model_registry_test.clj:366` and pins 15 keys
  (it omits `:id`, which design criterion 2 requires — hence steps.md's "sixteen
  keys" is a deliberate superset, not a mismatch) plus a `models-for-provider`
  enumeration block; the structured-output idiom is `model_registry_test.clj:305`;
  the `/model anthropic <id>` command-path precedent is
  `commands_test.clj:389` (asserts `model-registry/model-set-message`).
- `anthropic-json-schema-native-model-keys` is `models.clj:493` and currently
  ends at `:opus-5`; `target-model-ids` is `anthropic_models_api_test.clj:8`.

## Review log (plan pass 1, inconsistency)

- inconsistency review added 2 new design steps

- Both findings are plan/steps-level only; design.md is unchanged and stays
  closed for rewording. The first is an evidence-labelling slip identical in kind
  to the pass-7/8 findings; the second is a *carry-forward* gap — the design's
  explicit non-actions exist only in design.md and this file, so nothing in the
  execution surface guards them.
- Classified the `:opus-5`-row constraint as actionable rather than noise because
  slice 4's scope check is path-based and `anthropic_catalog.clj` is an allowed
  path, so an accidental sibling-row edit passes every check in steps.md today.
- Checked and deliberately not filed: steps.md slice 1 lists the sixteen keys in
  a different order from the sibling `:opus-5` map
  (`anthropic_catalog.clj:186-202`, which orders reasoning/thinking flags before
  the limits). The step fixes a key *set* with exact values and never claims
  sibling key ordering, so this is a formatting choice for implementation, not an
  inconsistency.

## Carry-forward for the plan-pass-1 design-steps (5 open items)

- **The edit surface is plan.md and steps.md, not design.md.** All five items
  resolve to pinning close conditions in the execution artifacts; design.md is
  closed for rewording (pass-9 outcome) and none of these findings reopens a
  decision. steps.md was read-only *to the reviews*; it is the intended edit
  target here.
- **Pin, do not add work.** Every item names an under-determined or missing
  close condition for work the plan already contains. Fixing them must not add a
  test, a slice, or a scope boundary — the two review passes each checked this
  and rejected candidate findings that would have.
- **Carry the verified/measured/inferred/placeholder vocabulary into plan.md.**
  It is currently only in design.md; the first inconsistency item exists because
  plan.md paraphrased a verified/placeholder distinction away.
- **Prefer a file+deftest reference over restating an assertion shape.** The
  sibling tests are the spec for shape; steps.md only needs to say which file and
  whether the item extends an existing deftest or adds a new one.
- **`mementum/memories/add-built-in-model-procedure.md` remains the sole
  authority for edit sites and ordering.** Pinning test *locations* in steps.md
  is not restating the memory, which names boundaries, not files.
- Slice-4 additivity check (inconsistency item 2) is expressible without new
  tooling: `git diff -- components/ai/src/psi/ai/models/anthropic_catalog.clj`
  should show added lines only.

## Plan-pass-1 design-steps closure (all 5 closed, 2026-09-23)

Edits confined to plan.md and steps.md; design.md untouched (closed for
rewording). No `SCOPE_QUESTION:` items; no test, slice or scope boundary added.

Decisions taken while closing (do not relitigate):

- **Registry coverage is subsumed**, not a separate deftest: the new
  `opus-5-5-catalog-entry-test` carries both the `find-model` lookup and the
  `models-for-provider` enumeration block (sibling shape,
  `model_registry_test.clj:366-393`). The *only* extra registry edit is one
  `(is (some? (registry/find-model :anthropic "claude-opus-5-5")))` line added
  to the known-built-ins block of `init-built-ins-only-test` (:68, list at
  :74-86), matching how `claude-opus-5` is covered in both places.
- Slice 2's four test files are now pinned: `model_registry_test.clj` (new
  catalog-entry deftest + extend `built-in-structured-output-capabilities-test`
  at :237, opus-5 block at :304-309 + extend :74-86),
  `commands_test.clj` (new deftest mirroring
  `dispatch-model-set-claude-sonnet-5-test`, :387),
  `model_selection_test.clj` (new deftest after `resolve-selection-test`, :450),
  `anthropic_models_api_test.clj` (`target-model-ids`, :8).
- Slice 4's scope check is **source-paths-only**; `munera/open/267-*` files are
  expected to change and are exempt. A second check pins catalog additivity
  (`git diff -- .../anthropic_catalog.clj` → added lines only), and a third
  pins the two non-actions (no `ramora/META.md`, no `:opus-5` row edit), which
  plan.md now carries alongside the no-source-change non-action.

Notes for implementation/review:

- Sibling `opus-5-catalog-entry-test` asserts fifteen keys and omits `:id`;
  steps.md deliberately requires sixteen (adds `:id`) per design acceptance
  criterion 2. Not a mismatch with the sibling — an intentional superset.
- `built-in-structured-output-capabilities-test` is one deftest of per-model
  `testing` blocks, so the structured-output item is an *extension*, not a new
  deftest; the same file therefore receives three separate edits.
- plan.md's Approach now carries the verified/placeholder distinction
  explicitly (decision 6 excepted); keep that vocabulary in any later plan edit.

## Review log (plan pass 2, ambiguity)

- ambiguity review added 1 new design step

- Scope was plan.md + steps.md only (design.md closed for rewording). The
  finding is an unsatisfiable *verification* close condition, not a design
  defect and not a reopening of the gated-test decision.
- Verified during this pass (do not re-derive): every site steps.md pins
  exists as stated — `opus-5-catalog-entry-test` at `model_registry_test.clj:366`
  asserting exactly fifteen attribute keys (no `:id`, so steps.md's sixteen is
  the intended superset), known-built-ins block at :74-86,
  `built-in-structured-output-capabilities-test` at :237 with the opus-5 block
  at :304-309, `dispatch-model-set-claude-sonnet-5-test` at
  `commands_test.clj:387`, `resolve-selection-test` at
  `model_selection_test.clj:450`, `target-model-ids` at
  `anthropic_models_api_test.clj:8`.
- Stale fact corrected: `anthropic-json-schema-native-model-keys`
  (`models.clj:493`) ends at `:sonnet-5`, not `:opus-5` as an earlier note in
  this file says. Set literal, so placement is free; not filed as a finding.
- Classified the gated-test item as actionable because `:skip-meta
  [:integration]` makes the stated check vacuous — it would pass without the
  `target-model-ids` edit ever being exercised.

## Review log (plan pass 2, inconsistency)

- no inconsistency review feedback

- Checked and deliberately not filed: plan.md's test list names "registry
  lookup" as a boundary while steps.md forbids a separate registry deftest.
  That is the memory's own step-4 wording ("cover catalog/registry lookup"),
  which names boundaries rather than deftests, so plan.md is consistent with
  both the memory and steps.md's subsumption decision.
- Also checked: doc scope is provably complete — outside the catalog, its tests
  and CHANGELOG, `claude-opus-5` appears only in `doc/tui.md`, so plan.md's
  "only `doc/tui.md`" is not an under-count; and slice 4's expected-file list
  matches slice 2's four test files exactly.
- The one stale cross-file claim found this pass (the native-JSON-Schema key
  set ends at `:sonnet-5`, not `:opus-5`) was already corrected in the pass-2
  ambiguity note above; not re-filed.

## Carry-forward for the plan-pass-2 design-step (1 open item)

- **Edit surface is steps.md only** — two sites, slice 2's last item and slice
  4's first item; both carry the same "skip path stays green" clause and must
  end up agreeing. design.md stays closed for rewording (its gated-live-test
  acceptance criterion is fine as written — the defect is in how steps.md
  proposes to *verify* it, not in the criterion).
- **Pin, do not add work** (unchanged from plan pass 1): the fix is a
  verification command or an explicit inspection-only statement. Do not add a
  test, a slice, or a scope boundary; do not make the integration suite a
  close-blocker, which would contradict plan.md's accepted "gated live test
  skips without credentials" risk.
- If the integration invocation is chosen, plan.md's matching Risks bullet
  should stay true as written (it already says local green does not prove the
  live id path) — check it rather than reword it.
- Relevant project files: `tests.edn` (unit suite `:skip-meta [:integration]`,
  the reason the current check is vacuous) and `bb.edn:307`
  (`clojure:test:integration`, the only task that loads `^:integration`
  namespaces).

## Plan pass 2 (ambiguity) — resolution

- Resolved the gated-live-test item by **naming a command**, not by dropping
  verification: steps.md slice 2's last item now closes on
  `bb clojure:test:integration` (green with the namespace loaded and taking its
  skip path), and slice 4 splits the old single `bb test` step into two — `bb
  test` (explicitly says nothing about `^:integration`) plus the integration
  run. plan.md's slice-4 line carries the same command.
- Verified rather than reworded: plan.md's "gated live test skips without
  credentials — local green does not prove the live id path" risk bullet stays
  true, because the integration run proves compilation of the edited namespace
  only. No test, slice or scope boundary added.
- Facts discovered for implementation:
  - `tests.edn` has three suites; `:unit` and `:extensions` carry `:skip-meta
    [:integration]`, `:integration` carries `:focus-meta [:integration]`.
  - `bb.edn` `clojure:test:integration` runs `run-scry-kaocha-suite!
    "integration" ["--focus" "integration"]` — the only task that loads
    `^:integration` namespaces.
  - The skip path in `anthropic_models_api_test.clj` is double-gated:
    `PSI_LIVE_ANTHROPIC_MODELS_API=1` **and** a non-blank `ANTHROPIC_API_KEY`.
    Either absent → `(is true)` under a "skipped: ..." testing block, so a
    credential-free run is green by construction.
  - The integration suite writes `.scry-results/` (untracked); it does not
    affect slice 4's `git diff --stat` check.

## Review log (plan pass 3, ambiguity)

- ambiguity review added 2 new design steps

- Scope was plan.md + steps.md only; design.md stays closed for rewording and
  neither finding reopens a decision. Both are under-determined *verification*
  close conditions in slice 4, the same class as the pass-2 gated-live-test
  finding.
- Facts for the lint item (do not re-derive): `bb lint` is `clojure -M:lint`
  over the repository (`bb.edn:242-244`); steps.md's pinned invocation covers
  `components/ai/src` only, while the task edits four test files across two
  components. design.md:230 is scope-free, so all three readings satisfy it.
- Checked and deliberately not filed: the CHANGELOG "sibling-entry shape"
  wording (design names Opus 5 / Sonnet 5 / gpt-6-astra, which differ on whether
  the context window is stated) — pass 8's ambiguity note already resolved it to
  CHANGELOG.md:15 and recorded that it is a shape-not-content mirror; not
  reopened. Also not filed: slice 1's "reload in nREPL" (procedural, no review
  or diff consequence) and slice 2/3's per-site references, all re-confirmed
  against source this pass (`opus-5-catalog-entry-test`
  `model_registry_test.clj:366`, known-built-ins block :74-86, `doc/tui.md`
  bullet :67-71).

## Review log (plan pass 3, inconsistency)

- no inconsistency review feedback

- The two pass-3 ambiguity findings (lint scope, plan.md's undefined "coherence
  check") both have an inconsistency face — design.md:230's scope-free
  `clj-kondo` vs steps.md's `components/ai/src`, and plan.md:81 naming a slice-4
  activity steps.md lacks — but they are already filed, so they are not
  re-filed here. Whoever closes them fixes both faces.
- Targeted re-reads this pass (nothing else was re-read): `commands_test.clj:387-395`
  confirms `dispatch-model-set-claude-sonnet-5-test` matches steps.md's stated
  precedent shape exactly (`:text`, `model-registry/model-set-message`,
  provider/id in session data); `models.clj:495-503` confirms
  `anthropic-json-schema-native-model-keys` *contains* `:opus-5` and *ends* at
  `:sonnet-5` — reconciling the two earlier notes in this file, both of which
  were partly right. Set literal, so `:opus-5.5` placement stays free.
- Checked and deliberately not filed: plan.md's Deliberate-non-actions claim
  "each verified by a slice-4 check" holds — source-change → slice 4 check 1,
  `:opus-5` row → checks 2 and 3, `ramora/META.md` → check 3; and slice 4 check
  1's expected-file list ("the four test files of slice 2") matches slice 2,
  whose three `model_registry_test.clj` edits are three edits to one file.

## Carry-forward for the plan-pass-3 design-steps (2 open items)

- **Edit surface is steps.md slice 4 and plan.md:81 only.** design.md stays
  closed for rewording — its `bb test` / `clj-kondo` criterion is satisfiable
  under every reading, and it never mentions a coherence check; the defects are
  in the execution artifacts. No design decision is reopened.
- **Pin, do not add work** (unchanged from plan passes 1-2): both items close by
  naming a command or choosing an explicit statement. Do not add a slice, a
  test, or a scope boundary, and do not make repo-wide lint cleanliness a
  close-blocker for pre-existing warnings in files this task never touches — if
  `bb lint` is chosen, scope the close condition to *no new* warnings.
- **Prefer the narrowest verification that still covers the edit set.** The
  edited-file set is fixed and already enumerated by slice 4's first check, so
  the lint item can reuse that list rather than inventing a second one; keeping
  the two lists identical is what stops them drifting apart later.
- The "coherence check" item is legitimately closed by deciding it aliases the
  three existing scope/additivity/non-action checks and rewording plan.md:81 to
  say so. That is a resolution, not a dodge — but say it explicitly rather than
  deleting the phrase silently, so a later review does not re-derive the gap.
- Both items have an inconsistency face as well as an ambiguity face (recorded
  in the pass-3 inconsistency note); closing them must leave plan.md, steps.md
  and design.md agreeing, not just steps.md self-consistent.

Project files these steps cite (beyond those already listed above):

- `bb.edn:242-244` — `bb lint` = `clojure -M:lint`, the repo-wide reading
- `components/ai/src/psi/ai/models.clj:495-503` —
  `anthropic-json-schema-native-model-keys`, a set literal containing `:opus-5`
  and ending at `:sonnet-5` (supersedes both earlier notes in this file)
- `components/agent-session/test/psi/agent_session/commands_test.clj:387-395` —
  the `/model` command-path precedent, re-verified this pass

## Plan pass 3 — resolution (design-steps plan-pass-3 items closed)

- Lint: steps.md slice 4 now pins **one** `clj-kondo --lint` invocation listing
  all six edited Clojure files (two src, four test), and states explicitly that
  neither `--lint components/ai/src` nor repo-wide `bb lint` is required. The
  path list is intentionally identical to slice 4's scope check — if the edit
  set changes, both items change together.
- Coherence check: resolved as reading (a). plan.md slice 4 no longer says
  "coherence check"; it names `bb test`, `bb clojure:test:integration`, the
  pinned `clj-kondo` run, and the three git-diff verifications, and adds one
  sentence recording that no separate coherence step is owed (doc/tui.md and
  CHANGELOG are authored in slice 3 and covered by the scope check). No new
  step was added — `bb lint` was deliberately *not* adopted.
- No design.md edit was needed or made this pass; both defects were in the
  execution artifacts only.

## Review log (plan pass 4, ambiguity)

- ambiguity review added 1 new design step

- Edit surface for it is steps.md slice 4 only (plan.md:81 names the three
  checks without a revision range, so it may stay as-is); design.md never
  specifies a diff base. The fix is one revision range, shared by all three
  checks so they cannot drift apart.
- Checked and deliberately not filed this pass (do not re-derive):
  - slice 2's "all sixteen keys — the sibling's fifteen plus `:id`" arithmetic
    is correct: `opus-5-catalog-entry-test` (`model_registry_test.clj:366-385`)
    asserts `(some? model)` plus exactly 15 attribute values, omitting `:id`.
  - the pinned `clj-kondo --lint` six-file command runs clean on HEAD today
    (0 errors, 0 warnings), so "clean output" is satisfiable as written and
    needs no "no new warnings" qualifier.
  - plan.md's Slice-order line still lists "registry lookup" among slice 2's
    tests while steps.md says registry coverage is subsumed (no separate
    deftest) — a wording overlap, not a second close condition; the lookup does
    live inside the catalog-entry test. Left for the inconsistency turn if it
    judges it worth filing.

## Review log (plan pass 4, inconsistency)

- no inconsistency review feedback

- Targeted re-reads this pass (nothing else): `CHANGELOG.md:7-15` — `[Unreleased]
  → Added` exists and the Opus 5 sibling entry is the shape slice 3 names;
  `doc/tui.md:67-71` — the live bullet still matches slice 3's stated start
  state (two ids, `claude-opus-5` as "latest", `claude-opus-4-8` parenthetical),
  so slice 3 is executable as written.
- The pass-4 ambiguity finding (missing diff base in slice 4's three git checks)
  has no separate inconsistency face: plan.md:81 names the same three checks
  without a revision range, so the artifacts agree — they are jointly
  under-specified, not in conflict. Not re-filed.
- Checked and deliberately not filed: plan.md's Slice-order line lists
  "registry lookup" among slice 2's tests while steps.md adds no registry
  deftest — not a conflict, the lookup is the first assertion of the
  catalog-entry test and slice 2 also extends the known-built-ins block;
  plan.md's model-selection bullet omits `:outcome :ok` that steps.md requires
  (a subset restatement, not a contradiction).

## Carry-forward for the plan-pass-4 design-step (1 open item)

- **Edit surface is steps.md slice 4 only.** design.md specifies no diff base
  and plan.md:81 names the checks without one; keep plan.md's phrasing unless
  the chosen range needs stating there too. No design decision is reopened.
- **Pin, do not add work** (unchanged from plan passes 1-3): the item closes by
  naming one revision range. Do not add a slice, a test, a commit-ordering
  rule, or a scope boundary.
- **Use one range for all three checks.** Scope, catalog-additivity and the
  non-action check must share it, for the same reason the lint path set was
  made identical to the scope check's file list — two lists drift, one does not.
- The task branch's pre-task base is discoverable from git history: every
  commit on this task is prefixed `⊨ 267:` (`git log --oneline --grep '267:'`),
  so the parent of the first such commit is the natural base if an explicit sha
  is preferred over `HEAD~N`. No source file has been touched yet — all commits
  so far are `munera/open/267-*` only, which is why the check is still vacuous
  rather than already broken.

Project files these steps cite (beyond those already listed above):

- `CHANGELOG.md:7-15` — `[Unreleased] → Added`; the Opus 5 entry at :15 is the
  sibling shape slice 3 mirrors (and the source of the `:opus-5` placeholder-
  pricing fact)
- `doc/tui.md:67-71` — the "Model, speed, and effort commands" Opus bullet in
  its pre-change state

## Plan-pass-4 design-step execution

- Diff base pinned as `a38f14960` ("⊘ Preserve launcher cwd through RPC
  startup"), the parent of this task's first commit
  (`e4eb64a1609ec5fec680463636c7adc8575dcf73`). All three slice-4 git checks
  share it and use `git diff <base>` (base vs **working tree**), so they are
  non-vacuous whether slices 1-3 are committed or not.
- The non-action check became runnable rather than prose: `git diff --stat
  a38f14960 -- ramora/META.md` must be empty; the `:opus-5` half is read off
  the preceding catalog-diff item rather than being a second command (one
  range, one diff — no second list to drift).
- steps.md slice 4 now opens with a base-definition item; plan.md's slice-4
  paragraph names the base by description only (steps.md holds the literal
  sha), so the sha lives in exactly one place.
- All design-steps.md items are now checked; no open plan-review follow-ups
  remain. Next pass is implementation of slice 1.

## Review log (plan pass 5, ambiguity)

- ambiguity review added 1 new design step

- Context loaded this pass (do not re-derive): `tests.edn` `:integration` suite
  is `:focus-meta [:integration]` over the full repo test paths (not a narrow
  suite), and `bb.edn:307-309` hardcodes the kaocha args, so the integration
  command is all-or-nothing. `components/ai/test/psi/ai/providers/anthropic_models_api_test.clj:7`
  holds `target-model-ids` as a `#{}` literal of four ids — slice 2's edit site.
- Verified and deliberately not filed: the slice-4 diff base `a38f14960` is
  correct (`e4eb64a16^`, the parent of this task's first commit) and the
  re-derivation command in steps.md reproduces it; `doc/tui.md:67-71` still
  matches slice 3's stated start state.
- Classified actionable because the two readings have different close
  conditions for the same step, and the broader reading is not reliably
  achievable locally (jar/tmux/live-provider namespaces).

## Review log (plan pass 5, inconsistency)

- no inconsistency review feedback

- Not re-filed (second face of the pass-5 ambiguity step): plan.md's slice-4
  paragraph says `bb clojure:test:integration` "loads the `^:integration`
  namespace `bb test` skips; expected green-by-skip" — singular, and green-by-skip
  is false of the suite as a whole (14 `^:integration` namespaces, incl. jar/bbin/
  release/tmux). Same defect, same remedy: whoever closes the pass-5 step must
  update this plan.md sentence too, not only steps.md, so the artifacts still agree.
- Targeted re-reads this pass only: `model_registry_test.clj:68-86` (known-built-ins
  block) and `:366-393` (`opus-5-catalog-entry-test`). Both line refs in steps.md
  slice 2 are still accurate, and the sibling's 15-attribute/`:id`-omitting shape
  holds, so slice 2's "sixteen keys" arithmetic and insertion points are unchanged.
- plan.md's "registry lookup" wording vs steps.md's "no separate registry deftest"
  was re-examined and again judged a subset restatement, not a conflict (third pass
  to reach this conclusion — do not re-derive).

## Carry-forward for the plan-pass-5 design-step (1 open item)

- **Edit surface is three places, not one**: steps.md slice 2 (last item's close
  condition), steps.md slice 4 (second item), and plan.md's slice-4 paragraph.
  design.md stays closed — its criterion ("the no-credential skip path stays
  green") is satisfied by either reading; the defect is in the execution artifacts.
- **Pin, do not add work** (unchanged from plan passes 1-4): the item closes by
  narrowing one close condition. Do not add a slice, a test, a CI rule, or a
  scope boundary, and do not adopt a new bb task.
- **Prefer the narrowest verification that still covers the edit set** (same
  principle that settled the lint item in plan pass 3): what this task owes is
  that its edited namespace still compiles and skips — not that 13 unrelated
  environment-dependent namespaces pass on this machine.
- Two viable resolutions, both acceptable; pick one and state it: (a) keep
  `bb clojure:test:integration` as the command and scope the close condition to
  `psi.ai.providers.anthropic-models-api-test` loading and reporting its skip
  path, explicitly exempting unrelated integration failures; or (b) name
  `clojure -M:test --focus psi.ai.providers.anthropic-models-api-test` as the
  command. (b) is narrower but introduces a command not otherwise used by this
  task; (a) keeps one command and matches how design.md phrases the criterion.
- Do **not** run the whole integration suite as evidence for closing this design
  step — its result is not attributable either way, which is the finding itself.

Project files these steps cite (beyond those already listed above):

- `tests.edn` — `:integration` suite: full repo test paths with
  `:focus-meta [:integration]` (contrast the `:unit` suite's `:skip-meta`)
- `bb.edn:307-309` — `clojure:test:integration` = `run-scry-kaocha-suite!`
  with hardcoded `["--focus" "integration"]`, no `*command-line-args*` pass-through
- `components/ai/test/psi/ai/providers/anthropic_models_api_test.clj:1,7` —
  `^:integration` ns metadata and the `target-model-ids` set literal (slice 2 edit site)

## Plan pass 5 — resolution (integration close condition)

- Chose resolution **(b)**: `clojure -M:test --focus psi.ai.providers.anthropic-models-api-test`
  is now the pinned command in steps.md slice 2 (last item) and slice 4
  (second item), and in plan.md's slice-4 paragraph. `bb clojure:test:integration`
  is explicitly named as *not* the close condition in both artifacts.
- **Verified by running it** (pre-implementation, no catalog entry yet, no
  credentials): green, `2 tests, 2 assertions, 0 failures`. That is the expected
  skip-path shape; implementation should see the same after adding
  `"claude-opus-5-5"` to `target-model-ids` (the test body enumerates the set
  only under the live gate). A different count means something else changed.
- Why (b) over (a): the `:test` alias is `-m kaocha.runner` (`deps.edn`, the
  `:main-opts` line inside `:test`), so `--focus <ns>` is honoured across suites —
  the `:unit` suite skips the ns by `:skip-meta`, the `:integration` suite runs it
  by `:focus-meta`. No new bb task, no tests.edn change, no argument
  pass-through problem.
- design.md untouched (its "skip path stays green" criterion is satisfied by the
  narrowed command); this was an execution-artifact fix only.

All design-steps.md items are now checked. Next pass is implementation (slice 1).

## Plan reset (2026-09-23, 刀-directed)

`plan.md` and `steps.md` were discarded and rewritten to the task-247
shape. Prior planning passes 1–5 and their closure notes above are
superseded; do not treat them as constraints.

Rationale: task artifacts had reached 1915 lines with no code written
(247 shipped on 366, 259 on 716) for a ~20-line catalog addition. The two
items blocking plan review were both self-inflicted wording churn, not
design questions:

- *Integration close condition* — resolved as one clause in slice 2:
  `bb test` skips `^:integration`, so load that namespace once to prove
  it compiles and skips.
- *Registry lookup wording* — the phrase was removed from `plan.md`;
  `steps.md` describes the real work.

The three previously "accepted but unowned" risks need no named
follow-up tasks; the preserved-thinking caveat is recorded in design.md
and non-blocking by user direction.

`design.md` is unchanged and remains authoritative for the verified
attribute table. Note that its caveat/probe sections are background, not
work items for this task.

## Slice 3 — User-visible surfaces (2026-09-24)

- Added the scoped `[Unreleased] / Added` CHANGELOG entry for `/model anthropic
  claude-opus-5-5`; as decided in design.md, it does not disclose the unrelated,
  cross-model preserved-thinking caveat.
- Rewrote the definitive TUI capability bullet to lead with Opus 5.5 and retain
  Opus 5 and Opus 4.8 as prior models with the same stated capabilities.
- Slice 4 remains: full suite, changed-file lint, additive/no-source-surface
  checks, and a live-session selection verification if available.

## Slice 4 — Verification handoff (2026-09-24)

- `bb test` was started after the documentation commit but exceeded the
  300-second command limit without reporting pass/fail; the focused changed-area
  tests and credential-free integration skip had already passed. Retry the full
  suite rather than treating the timeout as a product failure.
- Remaining deterministic checks are the `a38f14960`-based catalog/source/META
  diffs and lint over the six changed Clojure files. Live-session selection is
  still unperformed; the command boundary test covers the same selection state
  without requiring a live provider request.

## Slice 4 — verification retry (2026-09-24)

- The six changed Clojure files lint cleanly (0 errors, 0 warnings). The
  `a38f14960..HEAD` catalog diff is exactly the added `:opus-5.5` map; no
  provider, dispatch, or model-selection source changed and `ramora/META.md`
  remains untouched.
- `bb test` completed: 2,771 tests / 20,920 assertions passed, with 5 failures
  (39 assertions), all outside this task: task-260's four workflow
  review-follow-up prompt-contract failures and `psi.main-test` expecting
  startup options without the now-present `:cwd`. No task-edited namespace
  failed.
- No psi runtime or nREPL belonged to this worktree, so live-session selection
  remains unchecked. The existing real command-path test has already passed;
  it is not represented as a live-session substitute.

## Slice 4 — verification retry (2026-09-24, follow-up)

- Re-ran `bb test`: 2,771 tests / 20,211 assertions passed, with the same five
  unrelated failures (four task-260 review-follow-up prompt-contract tests and
  `psi.main-test`'s unexpected `:cwd` startup option). No task-edited namespace
  failed, so the full-suite checklist item remains accurately open rather than
  claiming green.
- Re-ran `clj-kondo` over all six task-edited Clojure files (0 errors, 0
  warnings) and the focused gated integration namespace (2 tests / 2 assertions
  green through its credential-free skip path). No psi runtime belongs to this
  worktree; discovered nREPL servers belong to other projects, so the live
  `/model` check remains open.

## Slice 4 — completed verification (2026-09-24)

- Started a managed worktree nREPL with `clojure -M:run:dev:test-paths --nrepl`, reloaded `psi.ai.models.anthropic-catalog`, `psi.ai.models`, and `psi.ai.model-registry`, initialized the registry, and confirmed that `find-model :anthropic "claude-opus-5-5"` returns the configured id, name, provider, API, 1,000,000-token context window, and 128,000-token output limit.
- `bb test` is now green: 2,776 tests and 20,946 assertions, no failures or errors. The earlier five unrelated failures were resolved outside task 267.
- Re-ran changed-file `clj-kondo`: 0 errors and 0 warnings. The `a38f14960` catalog diff remains purely additive; no provider, dispatch, model-selection source, or `ramora/META.md` changes occurred.
- The prior blocker is obsolete: the managed nREPL supplied the required runtime proof and the full suite is green. No task follow-up remains.

## Implementation review (2026-09-24)

- no actionable issues found

## Test review (2026-09-24)

- added 0 steps

## Test-shaper review (2026-09-24, pass 2)

- no new actionable issues found

## Documentation review (2026-09-24)

- added 1 step to be addressed
- addressed 1 review step
- no new actionable issues found

## Code-shaper review (2026-09-24)

- added 0 steps
