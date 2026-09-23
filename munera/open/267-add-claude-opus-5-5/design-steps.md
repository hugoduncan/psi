# Design steps — 267

## Inconsistency review (pass 6)

- [x] Acceptance criterion 2 now calls the pinned table "the **full** verified
      attribute table of decisions 1–7" and then explicitly lists the
      "mid-conversation-system-message flag" inside it — but that flag is
      decision 6, which the design itself labels a *sanctioned placeholder*
      mirroring `:opus-5` and still carries open question 1. Calling a
      placeholder "verified" contradicts decision 6 and the Facts-not-published
      section. Reword so the criterion pins the whole attribute table while
      naming decision 6's value as the one unverified entry in it (the pinning
      requirement itself is right — unguarded placeholders drift).
- [x] The same criterion cannot be satisfied from decisions 1–7 alone: a
      sibling-shaped entry also carries `:id`, `:name`, `:provider`, `:api` and
      `:base-url` (see the `:opus-5` map, anthropic_catalog.clj:186-202), and
      `:name "Claude Opus 5.5"` is evidenced only indirectly via the
      `display_name` row of the Verified provider facts table, which no decision
      converts into a catalog value. Either add the identity/transport keys to
      the decisions or scope the criterion to the attributes the decisions
      actually fix, so "full" has a determinate referent.

## Architecture review (pass 1)

- [x] Open question 2 ("thinking cannot be disabled") is already answerable
      from source and its answer contradicts the design's "pure keyed data"
      premise: `components/ai/src/psi/ai/providers/anthropic/request.clj`
      `thinking-param` returns `nil` for `:thinking-level :off`, so psi omits
      `thinking` entirely — a thinking-disabled request shape — and no catalog
      metadata key can express "thinking is mandatory for this model". Resolve
      in design.md: state that `/thinking off` on `:opus-5.5` sends an
      unsupported shape, decide whether that is accepted for this slice (as with
      the preserved-thinking caveat) and note that expressing the constraint
      would need a new metadata key (separate task), so the reader is not left
      believing the capability dispatches generically today.
- [x] Correct decision 9's premise: psi *does* have an effort dimension today
      (`:effort-override` and `thinking-level->effort` in
      `providers/anthropic/request.clj`, plus the TUI effort commands) — it lives
      in per-request options, not in model metadata, and psi's ceiling is
      `:xhigh → "highest"` with no `max`. Restate the out-of-scope rationale in
      those terms (options-level dimension, no per-model declaration) instead of
      "psi models no effort dimension today", so a follow-up task is scoped
      against the real architecture.
- [x] Name the concrete in-scope doc surface and add a matching acceptance
      criterion: `doc/tui.md` "Model, speed, and effort commands" currently
      calls `claude-opus-5` "the latest Anthropic adaptive-thinking model" and
      enumerates its capabilities. That is a definitive capability enumeration
      plus a latest-ness claim that this change falsifies; design.md's doc scope
      sentence is generic and its acceptance criteria omit docs entirely.

## Architecture review (pass 4)

- [x] The design's affected-surface list (Scope, acceptance criteria) omits
      `components/ai/src/psi/ai/model_selection.clj`, which is the second
      consumer of built-in catalog membership: `catalog-view` builds the
      resolver-facing candidate set from the registry and `candidate-pool` uses
      the *whole* catalog for `:resolve` mode, after which `rank-candidates`
      orders by the role policies' `:input-cost`/`:output-cost` strong
      preferences (`:helper`, `:auto-session-name`) and reports `:ambiguous?`
      when the top two tie on all effective preferences. Adding a *cheaper*
      Opus (decision 7: strictly below `:opus-5` on all four axes, and equal to
      it on `:context-window` per decision 2) therefore perturbs a resolution
      surface the design asserts is untouched ("capabilities dispatch
      generically on metadata — a new model is pure keyed data"). Record the
      resolver as an affected surface and either assert (with a test) that
      resolve-mode outcomes and `:ambiguous?` are unchanged, or state the
      intended new resolution outcome. Do not change scope: this concerns the
      already-in-scope catalog entry's effect on an existing mechanism.
- [x] The CHANGELOG acceptance criterion loads a *pre-existing, cross-model*
      defect disclosure (preserved-thinking prefix invalidation, its
      account-creation-date-dependent 400-vs-silent-drop behaviour, and that
      `:fable-5` is equally affected) into this task's `Added` entry. That
      conflicts with the project's changelog convention (`λ changelog`: an entry
      describes the user-visible δ of *this* change, categorised
      Added/Changed/Fixed/Removed) and with the design's own statement that the
      preserved-thinking work is not filed as a task. Sibling entries (Opus 5,
      Sonnet 5, gpt-6-astra) carry only per-model capability/pricing caveats.
      Decide where the cross-cutting disclosure belongs (its own
      non-`Added` entry, or deferred with the unfiled follow-up) and keep the
      `Added` entry scoped to the new model.

## Ambiguity review (pass 2)

- [x] The CHANGELOG acceptance criterion ("must note that long-running Opus 5.5
      sessions may hit preserved-thinking 400s") does not say what the user-facing
      entry has to claim, and the caveat it points at qualifies the 400 in ways the
      criterion drops: the error is default-enforced only for API accounts created
      on or after 2026-08-31, is a silent drop otherwise, and is not
      Opus-5.5-specific. Pin the required content (which condition, which failure
      mode, whether `:fable-5` is mentioned) so implementation and review agree on
      when the criterion is met.
- [x] Open question 1 (mid-conversation system messages) has no stated disposition:
      unlike questions 3 and 4 it names no owning task, and "confirm ... and correct
      if wrong" leaves open whether the confirming probe is work inside this task, a
      close-blocker, or deferred with no owner. State the disposition explicitly.
      (Open question 2's disposition is handled by the architecture-review step
      above; do not restate it there or here.)

## Ambiguity review (pass 5)

- [x] The `doc/tui.md` acceptance criterion under-specifies the required
      end-state of the bullet. The live text (doc/tui.md:68-71) is a single
      bullet naming *two* ids: `claude-opus-5` as "the latest Anthropic
      adaptive-thinking model ... " plus a parenthetical "(`/model anthropic
      claude-opus-4-8` selects the prior Opus 4.8 with the same capabilities.)".
      The criterion says only that `claude-opus-5` must stop being called latest
      and that `claude-opus-5-5` must be named "in the same shape as the existing
      `claude-opus-4-8` mention" — it does not say whether `claude-opus-5`
      becomes the parenthetical "prior" model, whether the `claude-opus-4-8`
      clause is kept, demoted or dropped, or whether `claude-opus-5-5` is to be
      labelled the new latest. Pin the intended end-state so implementation and
      review agree.
- [x] The same criterion requires the doc to name mid-conversation system
      messages among `claude-opus-5-5`'s capabilities, but that flag is decision
      6's sanctioned placeholder (unverified, open question 1). The criterion
      does not say whether the user-facing doc claim must be hedged or may be
      stated flatly like the verified capabilities beside it. State which,
      since the two readings have different close conditions.
- [x] Decision 10 ("thinking-disabled requests are accepted as-is for this
      slice") states an acceptance but no closure condition, and the acceptance
      criteria are silent on it. It is unclear whether closing the task requires
      anything observable — a test pinning today's `/thinking off` behaviour on
      `:opus-5.5`, a doc or CHANGELOG mention of the unsupported shape, or
      nothing at all beyond the design note. Say explicitly which, as the
      preserved-thinking caveat does for the CHANGELOG.

## Inconsistency review (pass 3)

- [x] Acceptance criterion 2 requires pinning "the placeholder pricing"
      (design.md:108) while the Verified pricing section states "These are **not**
      placeholders" (design.md:56) and the CHANGELOG criterion says "No placeholder
      disclosure is needed (pricing and limits are verified)" (design.md:117). The
      pricing is verified; the only sanctioned placeholder in this design is
      decision 6's `:supports-mid-conversation-system-messages`. Reword the
      criterion to pin the full verified attribute table, and make the
      no-disclosure sentence say explicitly that it concerns pricing/limits and
      does not cover the decision 6 placeholder.
- [x] Decision 6 cross-references the wrong open question: it cites "open question
      2" (design.md:83) for mid-conversation system messages, but that is open
      question 1 — question 2 is "thinking cannot be disabled". The Facts-not-
      published section already points at question 1 correctly (design.md:68). Fix
      the reference.
- [x] The caveat asserts psi violates the prefix check "— measured, see below — on
      at least four counts" (design.md:157), naming mid-session system rebuilds,
      mutating `tools`, client-side compaction, and tool-result trimming. The probe
      table measures only the first two, and conclusion 1 says so ("psi's two
      structural patterns both break"). Separate measured from inferred so a later
      reader does not treat compaction and trimming as evidenced.

## Architecture review (pass 7)

- [x] The design records no disposition for psi's meta layer, and the pass-1
      review note in implementation.md asserts "`ramora/` ... enumerate no model
      ids", which is false: `ramora/META.md:40` states a *per-model* policy
      ("OpenAI catalog exposure and OpenAI OAuth runtime support are distinct
      policy surfaces"), naming `gpt-5.6`, `gpt-5.5`, `gpt-6-astra` and the
      Codex runtime path. That is the established precedent for recording a
      model whose catalog exposure diverges from its runtime support — and this
      design records exactly such a divergence twice: decision 10 (`/thinking
      off` on `:opus-5.5` sends a shape the model does not support) and the
      measured preserved-thinking result (silent loss of returned thinking on
      the OAuth path, rows 2-4 of the probe table). Per `change_chain`, the
      intent/boundary layer must be considered before spec/tests/code. Resolve
      in design.md by stating the meta-model disposition explicitly — either why
      `ramora/META.md` needs no statement for `:opus-5.5` (e.g. the deviations
      are generic to the Anthropic adaptive-thinking path, not
      model-scoped policy), or that a META sentence is required. Do not move the
      scope boundary; this is a one-sentence disposition, as with decision 10's
      closure condition. Also correct the stale implementation.md claim so later
      passes do not re-derive it.

## Ambiguity review (pass 7)

- [x] The model-selection acceptance criterion ("for the `:helper` and
      `:auto-session-name` roles the selected candidate and the `:ambiguous?`
      flag are the same as before this change") has no observable referent once
      the entry exists: it does not say whether the test asserts *named expected*
      candidates (provider + model id) and a literal `:ambiguous?` value, or
      compares against some pre-change baseline the test cannot obtain. Existing
      resolver tests assert concrete values (`model_selection_test.clj`
      `(= :local-helper (:provider (:candidate result)))`, `(false? (:ambiguous?
      result))`), so "same as before" is not a shape the suite can express. Pin
      the criterion to the concrete expected candidate id(s) and `:ambiguous?`
      value per role, so implementation and review agree when it is met.

## Inconsistency review (pass 7)

- [x] Decision 10 asserts "Opus 5.5 is documented as no longer available with
      thinking switched off" with no citation, and nothing else in the design
      supports it: the Verified provider facts table's `thinking` row says only
      "`adaptive` supported; `enabled` (budget_tokens) **not** supported" — which
      is about the *extended-thinking budget* shape, not about thinking being
      mandatory — and the Facts-not-published section lists mid-conversation
      system messages as the sole unpublished fact, so a mandatory-thinking
      constraint is neither listed as verified nor as unpublished. This also
      breaks the design's own verified/measured/inferred discipline (the only
      unlabelled claim in the document). Either cite the source that documents
      thinking as mandatory, or label the claim inferred and restate decision 10
      as "psi cannot express a mandatory-thinking constraint" without asserting
      the provider fact. Decision 10's acceptance and its "no observable closure
      condition" stand either way — this is an evidence-labelling fix, not a
      re-litigation.

## Inconsistency review (pass 8)

- [x] The Verified pricing section's comparative gloss — "they are *cheaper*
      than Opus 5 on every axis (cache reads by 2.5x), so mirroring the sibling
      would have overstated cost — a further instance of the 'never mirror'
      rule" — compares 267's *verified* numbers against a baseline that is
      itself an unverified placeholder, which breaks the design's own
      verified/measured/inferred discipline. `:opus-5`'s catalog pricing
      (`anthropic_catalog.clj`: 5.0/25.0/0.5/6.25) is byte-identical to
      `:opus-4.8` *and* `:opus-4.7`, and CHANGELOG.md:15 states outright that
      Opus 5's "Pricing/context-window/max-tokens mirror Claude Opus 4.8 as
      placeholders pending official Anthropic publication". So "cheaper than
      Opus 5" is a comparison to a placeholder, not to a published Opus 5 price,
      and the inference that mirroring "would have overstated cost" does not
      follow from evidence. Fix by labelling the baseline (e.g. "cheaper than
      the values `:opus-5` currently carries, which are themselves a 4.8
      placeholder"), or drop the comparative gloss. Decisions 1–7 and the
      verified values themselves are unaffected; this is an evidence-labelling
      fix in the one remaining unlabelled comparative claim, not a re-opening of
      pricing. Do not widen scope to correct `:opus-5`'s placeholder pricing.

## Ambiguity review (plan pass 1)

- [x] steps.md slice 2 pins a file path for only two of its six test items
      (`model_selection_test.clj` as an idiom reference, and
      `components/ai/test/psi/ai/providers/anthropic_models_api_test.clj`); the
      catalog-entry, registry, structured-output and user-command items name no
      file or deftest, so "add" vs "extend an existing test" is undetermined.
      The concrete sites exist and are discoverable — sibling
      `opus-5-catalog-entry-test` and the structured-output assertion live in
      `components/ai/test/psi/ai/model_registry_test.clj` (:305, :366), and the
      `/model anthropic <id>` user-command precedent is
      `components/agent-session/test/psi/agent_session/commands_test.clj:389`.
      Pin file (and, where extending, deftest) per item so implementation and
      review agree on the expected diff.
- [x] The registry item ("Add/extend registry test asserting
      `registry/find-model :anthropic "claude-opus-5-5"` returns the entry") has
      no distinct close condition: the catalog-entry test of the preceding item
      already begins with exactly that lookup, and the sibling
      `opus-5-catalog-entry-test` folds both the lookup and a
      `models-for-provider` enumeration assertion into one deftest, while
      `model_registry_test.clj:78` carries a separate known-ids resolution test.
      Say whether the registry coverage is subsumed by the catalog-entry test,
      requires extending the `:78` known-ids test, or requires the sibling's
      `models-for-provider` enumeration block — the three readings produce
      different diffs.
- [x] steps.md slice 4's no-scope-creep check ("`git diff --stat` shows only
      catalog, models key set, tests, doc/tui.md, CHANGELOG") omits the task's
      own files, yet steps.md and implementation.md are mutated continuously
      during execution and will appear in that diff — so the check is literally
      unsatisfiable as written. State that `munera/open/267-*` files are exempt
      (or that the check is run over source paths only).

## Inconsistency review (plan pass 1)

- [x] plan.md's Approach opens "all provider facts are already verified in
      design.md (live `/v1/models` probe plus pricing page, 2026-09-23), so no
      fact-gathering remains", which contradicts design decision 6 and open
      question 1 — `:supports-mid-conversation-system-messages` is explicitly a
      *sanctioned placeholder*, is listed under "Facts not published", and its
      confirming probe is deferred with no owner. plan.md's own Risks section
      says exactly that two paragraphs later, so the inconsistency is internal to
      plan.md as well as against design.md. This breaks the
      verified/measured/inferred/placeholder discipline that the pass-9 note
      calls load-bearing. Reword the Approach sentence to except decision 6 (the
      point it is making — no fact-gathering *work* remains in this task — stays
      true, because the probe is deferred, not pending).
- [x] design.md and the pass-9 carry-forward note record two deliberate
      non-actions implementation "must not fix" — no `ramora/META.md` sentence,
      and no edit to `:opus-5`'s catalog row (including its placeholder
      pricing) — but neither plan.md nor steps.md carries them, while the
      analogous non-action (no provider/dispatch/model-selection source change)
      gets both a plan statement and its own slice-4 verification step. The
      `:opus-5` constraint is the one that cannot surface on its own: the row
      sits in `anthropic_catalog.clj`, already an allowed path in slice 4's
      `git diff --stat` check. Carry both non-actions into plan.md and add a
      slice-4 check that the catalog diff is purely additive (`:opus-5.5` only).

## Ambiguity review (plan pass 2)

- [x] The gated live test's close condition names no runnable command, and the
      one command it is attached to cannot satisfy it. steps.md slice 2 ends
      with "verify the no-credential skip path stays green" and slice 4 says
      "Run `bb test` — all green, including ... the gated live test skip path",
      but `anthropic_models_api_test` is `^:integration` and the unit suite in
      `tests.edn` declares `:skip-meta [:integration]`, so `bb test` never
      loads that namespace — a green `bb test` is not evidence about the skip
      path either way. Pin the intended verification in steps.md: either name
      the integration invocation (`bb clojure:test:integration`, expected to
      skip without credentials) as the close condition, or state that the
      `target-model-ids` edit is verified by inspection only and drop the
      "stays green" clause from both slices so implementation and review agree.

## Ambiguity review (plan pass 3)

- [x] The lint close condition has three live readings and the one steps.md
      pins excludes most of the files this task edits. design.md:230 says only
      "`clj-kondo` clean"; steps.md slice 4 pins
      `clj-kondo --lint components/ai/src`, which covers the two source edits
      but *none* of the four edited test files
      (`components/ai/test/psi/ai/model_registry_test.clj`,
      `model_selection_test.clj`,
      `components/ai/test/psi/ai/providers/anthropic_models_api_test.clj`,
      `components/agent-session/test/psi/agent_session/commands_test.clj`);
      a third reading is the repo-wide `bb lint` (`bb.edn:242`, `clojure -M:lint`).
      The project rule `λ lint(f). after(write(f) ∨ edit(f)) → sync → lint` points
      at the edited-file set, so implementation and review can disagree about
      whether a green run over `components/ai/src` alone closes the criterion.
      Pin one command (or one explicit path set covering every edited Clojure
      file) in steps.md slice 4; design.md stays closed for rewording — its
      criterion is satisfied by any of the readings, the defect is in the
      execution artifact.
- [x] plan.md's slice 4 names a "coherence check" that steps.md does not carry
      and nothing defines. plan.md:81 lists slice 4 as "`bb test`,
      `bb clojure:test:integration`, `clj-kondo`, coherence check", but
      steps.md slice 4 has items for the first three plus three git-diff /
      non-action verifications and the implementation.md update — no item is
      labelled a coherence check. Two readings: (a) the three
      scope/additivity/non-action checks *are* what plan.md means, or (b) an
      additional `change_chain`-style verification that meta/spec/tests/code/doc
      agree (e.g. that `doc/tui.md` and the CHANGELOG match the shipped entry)
      is owed. These close differently, and under (b) the step is currently
      missing from the execution surface. Either drop the phrase from plan.md in
      favour of naming the existing checks, or state the coherence check's
      artifacts and close condition. Pin, do not add work: if (a) is intended,
      no new step is needed.

## Ambiguity review (plan pass 4)

- [x] All three of slice 4's git verifications name no diff **base**, and the
      default reading makes them vacuous under this task's own working style.
      `git diff --stat` / `git diff -- <catalog>` show *unstaged working-tree*
      changes only; the project works step-by-step with a commit after each
      step (and this task's history already shows one commit per review pass),
      so by the time slice 4 runs, slices 1-3 are committed and all three
      checks pass over an empty diff — proving nothing. Pin the base in
      steps.md slice 4 for all three items (e.g. `git diff --stat <pre-task-sha>..HEAD`,
      or `git diff HEAD~N`, or an explicit "run these before committing
      slices 1-3"), so scope, catalog-additivity and the `:opus-5` /
      `ramora/META.md` non-action checks have an observable close condition.
      Pin, do not add work: no new slice, test or scope boundary — the same
      class as the plan-pass-1 "check is literally unsatisfiable as written"
      finding, which fixed the *path* set but left the revision range open.

## Ambiguity review (plan pass 5)

- [ ] The `bb clojure:test:integration` close condition does not say whose
      green it is. `tests.edn`'s `:integration` suite uses `:focus-meta
      [:integration]` over the whole repo, so the pinned command runs **all 14**
      `^:integration` namespaces — including `psi.tui.tmux-integration-harness-test`,
      `psi.bbin-install-smoke-test`, `psi.build-jar-smoke-test`,
      `psi.release-packaging-smoke-test` and the other live-provider namespaces
      — and the bb task hardcodes `["--focus" "integration"]` with no argument
      pass-through (`bb.edn:307-309`), so it cannot be narrowed. steps.md slice 2
      and slice 4 both require the suite to run "green"; if an unrelated,
      environment-dependent integration namespace fails, it is undetermined
      whether the `target-model-ids` item is closed. Pin the close condition to
      the one namespace this task edits (e.g. "`psi.ai.providers.anthropic-models-api-test`
      loads and reports its skip path; unrelated integration failures do not
      block"), or name a narrower invocation
      (`clojure -M:test --focus psi.ai.providers.anthropic-models-api-test`)
      as the command. Pin, do not add work — no new slice, test or scope change.
