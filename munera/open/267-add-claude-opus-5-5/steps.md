# Steps — 267 Add Claude Opus 5.5

## Slice 1 — Catalog data

- [ ] Add `:opus-5.5` entry to `anthropic-models` in
      `components/ai/src/psi/ai/models/anthropic_catalog.clj`,
      immediately after `:opus-5`, with exactly:
      `:id "claude-opus-5-5"`, `:name "Claude Opus 5.5"`,
      `:provider :anthropic`, `:api :anthropic-messages`,
      `:base-url "https://api.anthropic.com"`,
      `:context-window 1000000`, `:max-tokens 128000`,
      `:adaptive-thinking true`, `:supports-reasoning true`,
      `:supports-images true`, `:supports-text true`,
      `:supports-mid-conversation-system-messages true`,
      `:input-cost 4.0`, `:output-cost 20.0`,
      `:cache-read-cost 0.2`, `:cache-write-cost 5.0`
- [ ] Add `:opus-5.5` to `anthropic-json-schema-native-model-keys` in
      `components/ai/src/psi/ai/models.clj`
- [ ] `clj-paren-repair` both edited files; reload in nREPL

## Slice 2 — Tests

- [ ] **Add** new `opus-5-5-catalog-entry-test` in
      `components/ai/test/psi/ai/model_registry_test.clj`, immediately
      after the sibling `opus-5-catalog-entry-test` (:366), mirroring its
      two-`testing`-block shape: block 1 pins the full attribute table
      from slice 1 (all sixteen keys — the sibling's fifteen plus `:id`,
      required by design acceptance criterion 2), block 2 asserts
      `models-for-provider :anthropic` enumerates `"claude-opus-5-5"`
- [ ] Registry coverage is **subsumed** by the preceding item's
      `registry/find-model` lookup and its `models-for-provider`
      enumeration block — add no separate registry deftest. The only
      additional registry edit is to **extend** the known-built-ins
      block of `init-built-ins-only-test`
      (`model_registry_test.clj:68`, "catalog includes built-in models",
      :74-86) with
      `(is (some? (registry/find-model :anthropic "claude-opus-5-5")))`
      next to the existing `claude-opus-5` line
- [ ] **Extend** `built-in-structured-output-capabilities-test`
      (`model_registry_test.clj:237`) with a `testing` block for
      `claude-opus-5-5`, mirroring the `claude-opus-5` block (:304-309):
      `:supported? true`, `:native-mechanism
      :anthropic/json-schema-output`, `:strategies` contains
      `:provider-native`
- [ ] **Add** new deftest
      `dispatch-model-set-claude-opus-5-5-test` in
      `components/agent-session/test/psi/agent_session/commands_test.clj`,
      mirroring `dispatch-model-set-claude-sonnet-5-test` (:387):
      `/model anthropic claude-opus-5-5` returns `:text` with
      `model-registry/model-set-message` and writes provider/id into
      session data
- [ ] **Add** new deftest
      `catalog-addition-does-not-change-resolve-mode-outcomes-test` in
      `components/ai/test/psi/ai/model_selection_test.clj`, after
      `resolve-selection-test` (:450): built-in catalog
      (`registry/init! {}`), no user models, `:resolve` mode — for each
      of `:helper` and `:auto-session-name` roles assert `:outcome :ok`,
      candidate `{:provider :openai :id "gpt-5-nano"}`, `:ambiguous?
      false` (literal-expected-value idiom of that file, :425-473,559)
- [ ] Add `"claude-opus-5-5"` to `target-model-ids` in
      `components/ai/test/psi/ai/providers/anthropic_models_api_test.clj`.
      That namespace is `^:integration`, so `bb test` (unit suite,
      `:skip-meta [:integration]` in `tests.edn`) never loads it. Close
      condition — **one namespace, one command**:
      `clojure -M:test --focus psi.ai.providers.anthropic-models-api-test`
      runs green with the namespace loaded and taking its no-credential
      skip path (no `PSI_LIVE_ANTHROPIC_MODELS_API=1` / `ANTHROPIC_API_KEY`
      in the environment; verified shape today: `2 tests, 2 assertions,
      0 failures`). Do **not** use `bb clojure:test:integration` for this
      item: that task hardcodes `["--focus" "integration"]` (`bb.edn:307`)
      and so runs all 14 `^:integration` namespaces, whose
      environment-dependent failures are unrelated to this edit. This
      proves the edited namespace still compiles; it does not exercise
      the live id path.

## Slice 3 — User-visible surfaces

- [ ] Update `doc/tui.md` "Model, speed, and effort commands" bullet:
      `claude-opus-5-5` becomes the lead id, described as the latest
      Anthropic adaptive-thinking model with native JSON Schema
      structured output and mid-conversation system-message support
      (stated flatly, unhedged); `claude-opus-5` moves into the trailing
      parenthetical alongside the retained `claude-opus-4-8` clause as
      prior Opus models with the same capabilities; no id dropped
- [ ] Add CHANGELOG `[Unreleased] → Added` entry naming
      `/model anthropic claude-opus-5-5`, scoped to the new model
      (capabilities and pricing facts only, sibling-entry shape); no
      placeholder or preserved-thinking disclosure

## Slice 4 — Verification

- [ ] Run `bb test` — all green, including the model-selection
      invariance assertions. This suite skips `^:integration` namespaces,
      so it says nothing about the gated live test
- [ ] Run `clojure -M:test --focus psi.ai.providers.anthropic-models-api-test`
      without live credentials — green, with the namespace loaded and
      taking its skip path (slice 2's close condition for the
      `target-model-ids` edit). Scoped to this one namespace on purpose;
      the repo-wide `bb clojure:test:integration` is not the close
      condition and unrelated integration failures do not block this task
- [ ] Lint every Clojure file this task edits — one command, clean
      output (this is the single pinned reading of design.md's
      "`clj-kondo` clean"; neither `--lint components/ai/src` alone nor
      repo-wide `bb lint` is required):
      `clj-kondo --lint components/ai/src/psi/ai/models/anthropic_catalog.clj components/ai/src/psi/ai/models.clj components/ai/test/psi/ai/model_registry_test.clj components/ai/test/psi/ai/model_selection_test.clj components/ai/test/psi/ai/providers/anthropic_models_api_test.clj components/agent-session/test/psi/agent_session/commands_test.clj`
- [ ] **Diff base for the three git checks below** (one range, shared by
      all three): `a38f14960`, the parent of this task's first commit
      (every task commit is prefixed `⊨ 267:`; re-derive with
      `git log --oneline --grep '267:' --format=%H | tail -1` then `^`).
      All three checks use the two-dot-free form `git diff <base> ...`,
      which compares the base against the **working tree**, so they hold
      whether or not slices 1-3 have been committed
- [ ] Verify no changes were made to provider, dispatch, or
      model-selection source: `git diff --stat a38f14960` over source
      paths only
      (i.e. excluding `munera/open/267-*`, whose `steps.md` and
      `implementation.md` are expected to change) shows only
      `components/ai/src/psi/ai/models/anthropic_catalog.clj`,
      `components/ai/src/psi/ai/models.clj`, the four test files of
      slice 2, `doc/tui.md` and `CHANGELOG.md`
- [ ] Verify the catalog diff is purely additive:
      `git diff a38f14960 -- components/ai/src/psi/ai/models/anthropic_catalog.clj`
      shows added lines only, all belonging to the `:opus-5.5` entry —
      no line of the `:opus-5` row (or any other sibling) is modified
- [ ] Verify the two deliberate non-actions hold over the same base:
      `git diff --stat a38f14960 -- ramora/META.md` is empty, and the
      catalog diff of the preceding item touches no `:opus-5` line
      (including its placeholder pricing)
- [ ] Update `implementation.md` with any decisions or discoveries made
      during execution
