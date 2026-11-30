# Steps — 270 discover-agents-skills-dirs

## Slice 1 — Config + spec order

- [ ] In `components/prompt-assets/src/psi/prompt_assets/skills.clj`
      `default-config`, set `:project-skills-dirs` to
      `[".psi/skills" ".agents/skills"]` and `:global-skills-dirs` to
      `[(str home "/.psi/agent/skills") (str home "/.agents/skills")]`
      (`.psi` entries first).
- [ ] In `spec/skills.allium` `config` (L44-49), change
      `global_skills_dirs` and `project_skills_dirs` types from
      `Set<String>` to `List<String>` with the same ordered contents
      (`.psi` first). No other spec edits.
- [ ] Add test in `skills_discovery_test.clj`: skill only in a temp
      project `.agents/skills/<n>/SKILL.md` (second project dir) is
      discovered with `:source :project`; skill only in a temp second
      global dir is discovered with `:source :user` (acceptance 1).
- [ ] Add test: same name as distinct files in both project dirs →
      first-dir (`.psi`-flavour) skill wins, one collision diagnostic
      naming both raw paths; likewise for the two global dirs
      (acceptance 2).
- [ ] Add test: project skill beats same-name global skill when the
      project copy is in the second (`.agents`-flavour) project dir
      (acceptance 3).
- [ ] Add test: `:disabled true` loads nothing from either new dir;
      nonexistent `.agents`-flavour dirs yield no diagnostics
      (acceptance 5).
- [ ] Add test asserting `default-config` dirs equal the spec lists
      after home expansion, in order (acceptance 6) — compare against
      literal expected vectors.
- [ ] Run `bb test --focus psi.prompt-assets.skills-discovery-test`;
      commit slice 1.

## Slice 2 — Canonical-path dedupe

- [ ] In `discover-skills` collision loop, replace
      `(not= (:file-path candidate) (:file-path winner))` with a
      comparison of `canonical-file-path` of candidate vs winner, so
      same-canonical-file candidates are silently dropped. Winner
      selection and diagnostic contents unchanged.
- [ ] Add test: create a skill dir under temp `.psi/skills` and a
      symlink to it under temp `.agents/skills`
      (`Files/createSymbolicLink`); `discover-skills` returns one skill
      whose `:file-path` is the `.psi` path and emits no collision
      diagnostic (acceptance 4).
- [ ] Add test: symlinked duplicate across source classes (e.g. global
      symlink to a project skill file) is also dropped silently.
- [ ] Confirm existing distinct-file collision tests still pass
      (genuine collisions still diagnosed).
- [ ] Run focused tests; commit slice 2.

## Slice 3 — Docs & prompt

- [ ] Update the `psi.prompt-assets.skills` ns docstring "Architecture"
      source list: project = `.psi/skills/`, `.agents/skills/`; global =
      `~/.psi/agent/skills/`, `~/.agents/skills/` (ordered).
- [ ] Update `extensions/context-manager` entity-resolution prompt line
      (~L113) to also name `.agents/skills/<name>/SKILL.md`.
- [ ] Add new `## Where skills are discovered` section to
      `doc/configuration.md`: four sources with precedence
      (`--skill path > project > user > built-in`), within-class order
      (`.psi` before `.agents`), `npx skills add` locations, and note
      that root-level `*.md` files in a skills dir also load as skills.
- [ ] Add `CHANGELOG.md` `[Unreleased]` → Added entry for `.agents/skills`
      and `~/.agents/skills` discovery.
- [ ] Commit slice 3.

## Slice 4 — Verify

- [ ] Run `bb test --focus psi.prompt-assets.skills-discovery-test`.
- [ ] `clj-kondo --lint components/prompt-assets/src` clean.
- [ ] Verify coherence: spec, code, docstring, docs, changelog all list
      the same ordered dirs; acceptance criteria 1–7 all covered.
- [ ] Final commit if anything changed in verification.
