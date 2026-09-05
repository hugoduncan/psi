# Design follow-ups — 259

## Architecture review

- [x] Cover user-doc coherence in scope/acceptance. The project's change_chain requires `doc(reflect(meta spec code))` and keeps `README.md` + `doc/` synchronized with code. Built-in OpenAI models are enumerated in prose in `README.md:124`, `doc/configuration.md:161,208`, `doc/tui.md:74`, `doc/cli.md:116`, `doc/emacs-ui.md:99` (precedent: task 246 design-steps had to add exactly this). Design currently lists only CHANGELOG under Scope/Acceptance, so the OAuth-policy prose (open question 2) and `/model openai gpt-6-astra` selection docs would go stale. Add an explicit doc-update item + acceptance criterion naming those files.

## Ambiguity review

- [x] Record the exact `:gpt-6-astra` catalog map before planning. Acceptance requires a test pinning "id, name, provider, api, base-url, capability flags, context window, max tokens, and all four cost fields", but design.md states none of `:name`, `:api`, `:base-url`, `:supports-reasoning/:supports-images/:supports-text`, and leaves `:context-window` as an open question (1050000 vs 922000). "Mirroring sibling field shape" fixes the key set, not the values. Add a resolved field/value table (and state how the doc `features` list — web_search/file_search/prompt_caching — maps to catalog keys or is intentionally unmodelled).
- [x] Name the concrete artifact behind "Extend gated live provider test target-id set". No OpenAI gated live test currently holds an id set: `components/ai/test/psi/ai/providers/openai_integration_test.clj` selects a *single* model via `OPENAI_INTEGRATION_MODEL_KEY`/`OPENAI_CODEX_INTEGRATION_MODEL_KEY` env vars and skips otherwise. State which file/mechanism is extended and what "skip path stays green" means concretely.

## Ambiguity review (pass 2)

- [ ] Disambiguate "with a message" in open question 2's negative branch. `openai-oauth-runtime-model` (`model_registry.clj:212-245`) derives `:runtime/unsupported-message` generically for *every* id in `openai-oauth-unsupported-model-ids`; no per-model message is authored and no catalog key carries it. As written, "add to `openai-oauth-unsupported-model-ids` with a message" reads as "author a new message", which would also collide with the resolved catalog table's "No other keys are added". State that the negative branch is set membership only, with the existing shared message applying unchanged (or, if a bespoke message is genuinely wanted, say where it lives).

## Inconsistency review

- [x] Correct the file-location claim in Context. It says "Registry policy sets live in `components/ai/src/psi/ai/model_registry.clj`" immediately before Scope requires adding to `openai-chat-completions-native-model-keys`, but that set is defined in `components/ai/src/psi/ai/models.clj:457` (used at `models.clj:509`); only the OAuth id sets (`openai-oauth-codex-model-ids`, `openai-oauth-unsupported-model-ids`) live in `model_registry.clj:177,182`. Also, the "newest sibling" group is `sol`/`terra`/`luna` (see `model_registry.clj:180`), not the `luna`/`sol` pair as stated.
- [x] Reconcile open question 3 with Out of scope. Out of scope already decides "Modelling tiered/threshold pricing (>272K multiplier)" is excluded, yet open question 3 asks to "confirm ... that the >272K multiplier is acceptably unmodelled" while Acceptance requires all four open questions resolved. Keep the scope decision authoritative and reduce open question 3 to the part that is genuinely open (the four cost-field values).
