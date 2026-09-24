# Steps — 267 Add Claude Opus 5.5

## Slice 1 — Catalog + registry data

- [x] Add `:opus-5.5` entry to
      `components/ai/src/psi/ai/models/anthropic_catalog.clj` immediately
      after `:opus-5`, with the attribute table from design.md
      (`:id "claude-opus-5-5"`, `:name "Claude Opus 5.5"`,
      `:adaptive-thinking true`, `:supports-reasoning true`,
      `:supports-mid-conversation-system-messages true`,
      `:supports-images true`, `:supports-text true`,
      `:context-window 1000000`, `:max-tokens 128000`,
      `:input-cost 4.0`, `:output-cost 20.0`, `:cache-read-cost 0.2`,
      `:cache-write-cost 5.0`)
- [x] Add `:opus-5.5` to `anthropic-json-schema-native-model-keys` in
      `components/ai/src/psi/ai/models.clj`
- [x] Lint changed namespaces (`clj-kondo --lint` on both files; clean)

## Slice 2 — Tests

- [x] Add `opus-5-5-catalog-entry-test` to
      `components/ai/test/psi/ai/model_registry_test.clj` pinning the
      full attribute table, mirroring the sibling `*-catalog-entry-test`s
- [x] Assert `(find-model :anthropic "claude-opus-5-5")` is non-nil and
      that the model appears in `(models-for-provider :anthropic)`
- [x] Assert the effective structured-output capability for
      `:opus-5.5` is the Anthropic native JSON-Schema capability
- [x] Add `"claude-opus-5-5"` to `target-model-ids` in
      `components/ai/test/psi/ai/providers/anthropic_models_api_test.clj`
      (gated `^:integration`; skips without credentials)
- [x] Assert `/model anthropic claude-opus-5-5` selects the model through
      `components/agent-session/test/psi/agent_session/commands_test.clj`
- [x] Assert built-in `:resolve` selection for `:helper` and
      `:auto-session-name` remains `:ok` with `gpt-5-nano` and no ambiguity
      in `components/ai/test/psi/ai/model_selection_test.clj`
- [x] Run focused tests: `bb test --focus psi.ai.model-registry-test`,
      `bb test --focus psi.ai.model-selection-test`, and
      `bb test --focus psi.agent-session.commands-test`; then run
      `bb clojure:test:integration --focus psi.ai.providers.anthropic-models-api-test`
      to compile and exercise the gated namespace's credential-free skip path.

## Slice 3 — User-visible surfaces

- [x] CHANGELOG `[Unreleased] / Added` entry for Claude Opus 5.5, scoped to
      the selectable model and its verified capabilities; the design defers the
      preserved-thinking disclosure to its cross-model follow-up
- [x] Update the `doc/tui.md` model bullet to lead with
      `claude-opus-5-5` while retaining both prior Opus ids
- [x] Add Claude Opus 5.5 to `doc/extension-api.md`'s definitive list of models
      supporting mid-conversation system-message injection; the implementation
      sets the capability true, but the list previously stopped at Claude Opus 5

## Slice 4 — Verification

- [x] `bb test` green — 2,776 tests / 20,946 assertions passed with no
      failures or errors on 2026-09-24; task 260 and `psi.main-test` drift
      are now resolved outside this task.
- [x] `git diff a38f14960` on `anthropic_catalog.clj` is purely additive
      (`:opus-5`'s row unchanged)
- [x] `git diff a38f14960` changes no provider, dispatch, or model-selection
      source and leaves `ramora/META.md` untouched
- [x] Verify against a running runtime that `anthropic`/`claude-opus-5-5`
      resolves to the new catalog entry. A managed worktree nREPL was started
      with `clojure -M:run:dev:test-paths --nrepl`; after reloading the changed
      catalog, models, and registry namespaces, `find-model` returned the id,
      name, provider, API, and configured limits for `claude-opus-5-5`.
- [x] Commit completed slices with `⚒` symbols
