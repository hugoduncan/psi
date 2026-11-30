# Steps — 270 discover-agents-skills-dirs

## Slice 1 — Config + spec order

- [x] In `components/prompt-assets/src/psi/prompt_assets/skills.clj`
      `default-config`, set `:project-skills-dirs` to
      `[".psi/skills" ".agents/skills"]` and `:global-skills-dirs` to
      `[(str home "/.psi/agent/skills") (str home "/.agents/skills")]`
      (`.psi` entries first).
- [x] In `spec/skills.allium` `config` (L44-49), change
      `global_skills_dirs` and `project_skills_dirs` types from
      `Set<String>` to `List<String>` with the same ordered contents
      (`.psi` first). No other spec edits.
- [x] Add test in `skills_discovery_test.clj`: skill only in a temp
      project `.agents/skills/<n>/SKILL.md` (second project dir) is
      discovered with `:source :project`; skill only in a temp second
      global dir is discovered with `:source :user` (acceptance 1).
- [x] Add test: same name as distinct files in both project dirs →
      first-dir (`.psi`-flavour) skill wins, one collision diagnostic
      naming both raw paths; likewise for the two global dirs
      (acceptance 2).
- [x] Add test: project skill beats same-name global skill when the
      project copy is in the second (`.agents`-flavour) project dir
      (acceptance 3).
- [x] Add test: `:disabled true` loads nothing from either new dir;
      nonexistent `.agents`-flavour dirs yield no diagnostics
      (acceptance 5).
- [x] Add test asserting `default-config` dirs equal the spec lists
      after home expansion, in order (acceptance 6) — compare against
      literal expected vectors.
- [x] Run `bb test --focus psi.prompt-assets.skills-discovery-test`;
      commit slice 1.

## Slice 2 — Canonical-path dedupe

- [x] In `discover-skills` collision loop, replace
      `(not= (:file-path candidate) (:file-path winner))` with a
      comparison of `canonical-file-path` of candidate vs winner, so
      same-canonical-file candidates are silently dropped. Winner
      selection and diagnostic contents unchanged.
- [x] Add test: create a skill dir under temp `.psi/skills` and a
      symlink to it under temp `.agents/skills`
      (`Files/createSymbolicLink`); `discover-skills` returns one skill
      whose `:file-path` is the `.psi` path and emits no collision
      diagnostic (acceptance 4).
- [x] Add test: symlinked duplicate across source classes (e.g. global
      symlink to a project skill file) is also dropped silently.
- [x] Confirm existing distinct-file collision tests still pass
      (genuine collisions still diagnosed).
- [x] Run focused tests; commit slice 2.

## Slice 3 — Docs & prompt

- [x] Update the `psi.prompt-assets.skills` ns docstring "Architecture"
      source list: project = `.psi/skills/`, `.agents/skills/`; global =
      `~/.psi/agent/skills/`, `~/.agents/skills/` (ordered).
- [x] Update `extensions/context-manager` entity-resolution prompt line
      (~L113) to also name `.agents/skills/<name>/SKILL.md`.
- [x] Add new `## Where skills are discovered` section to
      `doc/configuration.md`: four sources with precedence
      (`--skill path > project > user > built-in`), within-class order
      (`.psi` before `.agents`), `npx skills add` locations, and note
      that root-level `*.md` files in a skills dir also load as skills.
- [x] Add `CHANGELOG.md` `[Unreleased]` → Added entry for `.agents/skills`
      and `~/.agents/skills` discovery.
- [x] Commit slice 3.

## Slice 4 — Verify

- [x] Run `bb test --focus psi.prompt-assets.skills-discovery-test`.
- [x] `clj-kondo --lint components/prompt-assets/src` clean.
- [x] Verify coherence: spec, code, docstring, docs, changelog all list
      the same ordered dirs; acceptance criteria 1–7 all covered.
- [x] Final commit if anything changed in verification.

## Review follow-ups

- [x] `doc/configuration.md` "## Where skills are discovered": the table
      lists only project and user classes though the text says "four source
      classes" and design scope says "listing all four sources"; add
      `--skill <path>` and built-in rows (built-in location:
      `~/.psi/agent/built-in-skills`), and add a `---` separator before
      `## Precedence summary` to match the file's section convention.

## Test review follow-ups

- [x] `skills_discovery_test.clj` `symlinked-duplicate-dedupe-test`: add
      cases for decision 4 paths not yet covered — (a) the *winner* is the
      symlink (`.psi`-flavour dir holds the symlink, `.agents`-flavour holds
      the real file) and `:file-path` stays the winner's raw symlink path,
      not the target; (b) three same-name candidates (winner, symlink to
      winner, distinct file) yield exactly one collision naming the distinct
      file's path only.
- [x] `cleanup-dir!` (used by `with-dirs*`) recurses via `.isDirectory` /
      `.listFiles`, which follow symlinks; symlink tests only pass safely
      because the real dir happens to be cleaned first. Make cleanup
      symlink-safe (`Files/isSymbolicLink` → delete link without recursing)
      so cleanup order cannot delete outside the temp tree.
- [x] `agents-skills-dirs-discovery-test` "disabled … missing dirs are
      silent": the `:disabled` assertion is vacuous without a positive
      control (assert the same dirs load skills when not disabled, or
      assert `:extra-paths`-only result), and the missing-dir assertion
      filters diagnostics on a `"/missing/"` substring; assert no
      `:user`/`:project`-dir diagnostics more directly (e.g. empty
      diagnostics for the missing dirs alone with built-in root isolated).

- [x] `symlinked-duplicate-dedupe-test`: design decision 4 says the
      canonical-path drop applies to every source class (`:path`,
      `:project`, `:user`, `:built-in`), but tests cover only
      `:project`/`:user` pairs. Add a case where a `:path` (`:extra-paths`)
      winner has a same-name symlink candidate in a project/user dir
      (winner = extra-path raw `:file-path`, no collision diagnostic).

- [x] `skills_discovery_test.clj` `agents-skills-dirs-discovery-test`
      (first three `testing` blocks) and `symlinked-duplicate-dedupe-test`
      (first four blocks) call `discover-skills` without
      `:config {:built-in-resource-root "psi/test-built-in-skills"}`, so
      they materialize production built-in skills into the real
      `~/.psi/agent/built-in-skills` (IO outside the temp tree, violates
      design invariant "no reliance on the real home directory", slower,
      and lets real built-in names intrude on `by-name` lookups). Route all
      new tests through one shared opts helper (e.g. `isolated-opts`
      merging the test built-in root and a temp `:built-in-cache-dir`),
      replacing the per-test repeated `:config` literal.
- [x] `agents-skills-dirs-discovery-test` "disabled loads nothing from
      either dir; missing dirs are silent" bundles two distinct behaviours
      (acceptance 5 disabled, design decision 6 missing-dir silence) in one
      `testing` block with opaque bindings `p2`/`g2`; split into two
      blocks (single concern) so a failure names the violated contract.

## Docs review follow-ups

- [x] `doc/configuration.md` "## Where skills are discovered" documents
      `--skill <path>` (table row, precedence line, "only `--skill` paths
      remain") and `--no-skills` as CLI flags, but no such flags are parsed
      (`bases/main/src/psi/main.clj` has no skill args; `app-runtime`
      calls `(skills/discover-skills)` with no opts, so `:extra-paths` /
      `:disabled` are library options only). Remove or reword to match
      runtime reality, and keep the "four source classes" wording
      consistent with what remains.

## Code review follow-ups

- [x] `skills.clj` ns docstring "Architecture" (L13) and `discover-skills`
      docstring (`:disabled … (--no-skills)`, L445) still name `CLI --skill
      <path>` / `--no-skills`, but no such flags are parsed (docs review
      already removed them from `doc/configuration.md`). Reword to
      `:extra-paths` / `:disabled` library options so docstrings agree with
      the docs and runtime.
- [x] `discover-skills` collision loop: `(canonical-file-path (:file-path
      winner))` is recomputed (filesystem IO) for every candidate, and
      `winning-candidate` is evaluated twice per name (once for `winners`,
      once for `collisions`). Derive winner + canonical path once per name
      (e.g. a single `let`/helper returning `{:winner … :shadowed [...]}`)
      and compute `winners` and `collisions` from it, keeping winner
      selection and diagnostics unchanged.
