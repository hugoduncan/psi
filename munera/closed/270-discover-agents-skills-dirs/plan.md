# Plan — 270 discover-agents-skills-dirs

## Approach

The multi-container discovery machinery already exists; this task is a
config extension plus one dedupe refinement, with spec/docs alignment.

Key decisions (from design.md):

1. **Config only, no new source class.** Extend `default-config` in
   `components/prompt-assets/src/psi/prompt_assets/skills.clj`:
   - `:project-skills-dirs` → `[".psi/skills" ".agents/skills"]`
   - `:global-skills-dirs` → `[<home>/.psi/agent/skills <home>/.agents/skills]`
   `.psi` entries first so psi-native wins ties via existing
   `:container-order` logic. `.agents` skills carry `:source :project` /
   `:user` like their `.psi` siblings.
2. **Canonical-path dedupe (decision 4).** In `discover-skills`'s
   collision loop (~L478), change the winner comparison from raw
   `(:file-path candidate)` vs `(:file-path winner)` to
   `canonical-file-path` of each (symlinks resolved). Same canonical
   file → silently dropped, no collision diagnostic. Winner selection
   (`winning-candidate` / `candidate-sort-key`) untouched; winner keeps
   its own raw `:file-path`; genuinely distinct files still produce the
   collision diagnostic with both raw paths.
3. **Spec expresses order.** `spec/skills.allium` `config` (L44-49):
   type of `global_skills_dirs` / `project_skills_dirs` changes from
   `Set<String>` to `List<String>`; contents already match. No other
   spec edits (pre-existing drift deliberately left alone).
4. **Docs.** Namespace docstring "Architecture" source list gains the
   ordered `.agents` dirs; `doc/configuration.md` gains a new
   "Where skills are discovered" `##` section (four sources, order,
   `npx skills add` locations, root-level `*.md` loading note);
   `extensions/context-manager` entity-resolution prompt line (~L113)
   also names `.agents/skills/<name>/SKILL.md`; `CHANGELOG.md`
   `[Unreleased]` → Added.

Tests use temp dirs via the existing `:global-skills-dirs` /
`:project-skills-dirs` options (nullable pattern, no real home dir), in
`components/prompt-assets/test/psi/prompt_assets/skills_discovery_test.clj`.

## Risks

- **Symlink test portability:** acceptance 4 needs a real symlink in a
  temp dir (`Files/createSymbolicLink`); fine on this machine
  (macOS/Linux), no Windows concern in CI.
- **Canonicalization of dropped candidates:** `canonical-file-path`
  does IO per candidate; only invoked for same-name candidate sets, so
  cost is negligible. Nonexistent paths cannot occur here (candidates
  come from existing files).
- **Default-config change ripple:** callers that rely on
  `default-config` ordering (e.g. `build-startup-plan`) pass nothing
  new; cwd-relative project dir resolution is a known pre-existing
  issue, explicitly out of scope.

## Slice order

1. **Config + spec order** — extend `default-config`; `List<String>` in
   `spec/skills.allium`; tests for `.agents` discovery, tie-break, and
   project-beats-global (acceptance 1–3, 5, 6).
2. **Canonical-path dedupe** — change collision comparison to canonical
   paths; symlink test for acceptance 4; distinct-file collision test
   stays green.
3. **Docs & prompt** — ns docstring, `doc/configuration.md`,
   context-manager prompt line, changelog (acceptance 7).
4. **Verify** — focused unit tests, clj-kondo, coherence check.
