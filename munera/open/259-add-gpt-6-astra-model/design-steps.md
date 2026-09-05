# Design follow-ups — 259

## Architecture review

- [ ] Cover user-doc coherence in scope/acceptance. The project's change_chain requires `doc(reflect(meta spec code))` and keeps `README.md` + `doc/` synchronized with code. Built-in OpenAI models are enumerated in prose in `README.md:124`, `doc/configuration.md:161,208`, `doc/tui.md:74`, `doc/cli.md:116`, `doc/emacs-ui.md:99` (precedent: task 246 design-steps had to add exactly this). Design currently lists only CHANGELOG under Scope/Acceptance, so the OAuth-policy prose (open question 2) and `/model openai gpt-6-astra` selection docs would go stale. Add an explicit doc-update item + acceptance criterion naming those files.
