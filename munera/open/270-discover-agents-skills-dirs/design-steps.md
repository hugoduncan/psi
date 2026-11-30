# Design steps

- [ ] Add the `psi.prompt-assets.skills` namespace docstring "Architecture" source list (currently `.psi/skills/` and `~/.psi/agent/skills/` only) to the design's coherence surface, so the ordered `.agents` dirs are documented where discovery precedence is authoritatively described in code (design currently lists only spec, tests, prompt line, user docs, changelog).
- [ ] Pin the reach of decision 4 (canonical-path dedupe): state whether it applies to any candidate sharing the winner's canonical file (including across `:project`/`:user`/`:path`/`:built-in`, which previously emitted a collision) or only within one source class, and which candidate's `:file-path` the surviving skill reports. Acceptance 4 only covers the two dirs of one class.
- [ ] Name the target doc file for the "Where skills are discovered" section (scope says only "in `doc/`"; no existing doc covers skills discovery), so the implementer has one location.
- [ ] Clarify acceptance 6 "agree on dirs and order": the spec writes `~/.agents/skills` (tilde) while `default-config` holds the `user.home`-expanded path; state that agreement means equivalence after home expansion, not literal equality.
