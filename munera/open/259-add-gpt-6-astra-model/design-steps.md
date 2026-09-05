# Design follow-ups — 259

## Architecture review

- [ ] Cover user-doc coherence in scope/acceptance. The project's change_chain requires `doc(reflect(meta spec code))` and keeps `README.md` + `doc/` synchronized with code. Built-in OpenAI models are enumerated in prose in `README.md:124`, `doc/configuration.md:161,208`, `doc/tui.md:74`, `doc/cli.md:116`, `doc/emacs-ui.md:99` (precedent: task 246 design-steps had to add exactly this). Design currently lists only CHANGELOG under Scope/Acceptance, so the OAuth-policy prose (open question 2) and `/model openai gpt-6-astra` selection docs would go stale. Add an explicit doc-update item + acceptance criterion naming those files.

## Ambiguity review

- [ ] Record the exact `:gpt-6-astra` catalog map before planning. Acceptance requires a test pinning "id, name, provider, api, base-url, capability flags, context window, max tokens, and all four cost fields", but design.md states none of `:name`, `:api`, `:base-url`, `:supports-reasoning/:supports-images/:supports-text`, and leaves `:context-window` as an open question (1050000 vs 922000). "Mirroring sibling field shape" fixes the key set, not the values. Add a resolved field/value table (and state how the doc `features` list — web_search/file_search/prompt_caching — maps to catalog keys or is intentionally unmodelled).
- [ ] Name the concrete artifact behind "Extend gated live provider test target-id set". No OpenAI gated live test currently holds an id set: `components/ai/test/psi/ai/providers/openai_integration_test.clj` selects a *single* model via `OPENAI_INTEGRATION_MODEL_KEY`/`OPENAI_CODEX_INTEGRATION_MODEL_KEY` env vars and skips otherwise. State which file/mechanism is extended and what "skip path stays green" means concretely.
