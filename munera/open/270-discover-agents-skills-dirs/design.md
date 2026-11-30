# 270 — Discover skills from `.agents/skills` and `~/.agents/skills`

## Goal

Skills installed with `npx skills add` are discovered by psi without the
user copying or symlinking them into psi-specific directories.

## Context

`npx skills add` (the cross-agent skills installer) writes skills to the
universal agent location: `<project>/.agents/skills/<name>/SKILL.md`
(project scope) or `~/.agents/skills/<name>/SKILL.md` (`-g`, global
scope). Evidence on this machine: `~/.agents/skills/hf-cli/SKILL.md` and
`~/.agents/.skill-lock.json` exist.

psi discovers skills from four precedence classes
(`components/prompt-assets/src/psi/prompt_assets/skills.clj`,
`discover-skills`; precedence `:path > :project > :user > :built-in`):

| Class | Today | After |
|-------|-------|-------|
| project | `.psi/skills` | `.psi/skills`, `.agents/skills` |
| user (global) | `~/.psi/agent/skills` | `~/.psi/agent/skills`, `~/.agents/skills` |

**Spec/code drift.** `spec/skills.allium` `config` already declares
`global_skills_dirs = {"~/.psi/agent/skills", "~/.agents/skills"}` and
`project_skills_dirs = {".psi/skills", ".agents/skills"}`. The code's
`default-config` lists only the `.psi` entries. This task makes the code
satisfy the spec it already has for the two config values; the spec
changes only to express their order (below). Other spec/code drift is
pre-existing and left alone (see "Pre-existing drift left alone").

The multi-container machinery already exists: `discover-skills` takes
seqs of dirs, assigns `:container-order` by position, and resolves
same-source collisions by earlier container order. No new discovery
mechanism is needed.

## Decisions

1. **Extend the configured dirs; add no new option or source.**
   `:project-skills-dirs` becomes
   `[".psi/skills" ".agents/skills"]`; `:global-skills-dirs` becomes
   `[~/.psi/agent/skills ~/.agents/skills]`. No new option, no new source
   class, no new `:source` value — `.agents` skills are `:project` /
   `:user` like their `.psi` siblings. (The separate `discover-skills`
   dedupe change is decision 4.)
2. **psi-native wins ties.** Within a source class the `.psi` directory
   precedes the `.agents` directory, so an explicit psi skill shadows an
   installed one of the same name (existing collision diagnostic reports
   it). Rationale: psi-specific content is deliberate; `.agents` is
   shared with other agents and may be managed by an installer.
3. **Spec expresses order.** `spec/skills.allium` types the two config
   values as ordered (`List<String>`), since `OrderedUnion` and decision 2
   depend on order and a `Set` cannot carry it.
4. **Symlinked duplicates are not collisions.** The installer may
   symlink skills into several agent dirs, so the same physical
   `SKILL.md` can be reached via both `.psi/skills` and `.agents/skills`.
   After the existing winner selection, any same-name candidate whose
   canonical file path (`canonical-file-path`, symlinks resolved) equals
   the winner's is dropped silently rather than reported as a name
   collision. This applies to every candidate regardless of source class
   or container (`:path`, `:project`, `:user`, `:built-in`), not only
   within one class. The surviving skill is the winner chosen by the
   existing precedence/container-order rules and reports that winner's
   own `:file-path` (e.g. the `.psi/skills` path, not the symlink target
   or the dropped candidate's path). Genuinely distinct files with the
   same name still produce the collision diagnostic.
5. **Same loader, same rules.** `.agents` dirs go through
   `load-skills-from-dir` unchanged: name/description validation,
   `disable-model-invocation`, `advertise`, hidden-dir and `node_modules`
   skipping. `--no-skills` suppresses both new dirs along with the
   existing ones; `--skill <path>` is unaffected.
6. **Missing dirs are silent.** A nonexistent `.agents/skills` yields no
   skills and no diagnostic (existing `load-skills-from-dir` behaviour);
   most projects will not have one.
7. **Prompt text.** The entity-resolution prompt in
   `extensions/context-manager` that maps `skill → .psi/skills/<name>/SKILL.md`
   also names `.agents/skills/<name>/SKILL.md`.

## Scope

In:
- `default-config` change and `discover-skills` canonical-path dedupe.
- `spec/skills.allium` ordered config types.
- Tests in `skills_discovery_test.clj`.
- The entity-resolution prompt line (decision 7).
- The `psi.prompt-assets.skills` namespace docstring "Architecture"
  source list (currently names only `.psi/skills/` and
  `~/.psi/agent/skills/`): update it to list the ordered `.agents`
  dirs, since that docstring is where code describes discovery
  precedence.
- User docs: a short "Where skills are discovered" section in
  `doc/configuration.md` (new `##` section; no existing doc covers skills
  discovery) listing all four sources, their order, and the
  `npx skills add` locations; note that root-level `*.md` files in a
  skills dir also load as skills (decision 5). `CHANGELOG.md`
  `[Unreleased]` → Added.

## Out of scope / adjacent

- **Project dir resolution base.** `.psi/skills` is a relative path
  resolved against the JVM process cwd, and `build-startup-plan` calls
  `discover-skills` without the session cwd/worktree. That affects
  `.agents/skills` identically; fixing it (worktree-relative project
  discovery) is a separate task, not a prerequisite.
- Running, wrapping, or managing `npx skills` itself; reading
  `.skill-lock.json`.
- Other agents' directories (`.claude/skills`, `.codex/skills`, …).
- Changing precedence classes, collision rules for distinct files, or the
  Agent Skills frontmatter validation.
- Skill discovery inside extensions or built-in skill packaging.

## Pre-existing drift left alone

`spec/skills.allium` differs from the code in ways this task does not
touch (the only spec edit is decision 3):

- `SkillsDiscoveredForContext` orders `OrderedUnion(GlobalSkills,
  ProjectSkills, …)` with first-wins (`not exists Skill with name`),
  i.e. global beats project; the code (and acceptance 3) has
  `:project` > `:user`. Acceptance 6 does not depend on this.
- `SkillNameCollision` warns on every same-name creation with no
  same-file exemption; decision 4's silent drop of same-canonical-file
  candidates is therefore not reflected in the spec. The spec gains no
  exemption in this task.
- The spec `source` enum (`user|project|package|settings|cli`) differs
  from the code's `:built-in/:path/...`.

Aligning these is a separate task.

## Acceptance criteria

1. `discover-skills` with default config finds a skill placed only at
   `<project>/.agents/skills/<n>/SKILL.md` with `:source :project`, and
   one placed only at `~/.agents/skills/<n>/SKILL.md` with `:source :user`.
2. A name present in both `.psi/skills` and `.agents/skills` (distinct
   files) resolves to the `.psi` one and emits one collision diagnostic
   naming both paths; likewise for the two global dirs.
3. A project skill still beats a global skill of the same name regardless
   of directory flavour (`:project` > `:user`).
4. The same physical skill reachable through a symlink in both dirs
   yields one skill and no collision diagnostic.
5. `:disabled true` loads neither new dir; absent dirs produce no
   diagnostics.
6. `spec/skills.allium` and `default-config` agree on the contents and
   order of `global_skills_dirs` and `project_skills_dirs`. Agreement is
   equivalence after home expansion (spec `~/.agents/skills` ≡
   `default-config` `<user.home>/.agents/skills`), not literal string
   equality. It covers order within each list only, not cross-class
   precedence (see "Pre-existing drift left alone").
7. Docs (`doc/configuration.md` section), the namespace docstring update,
   and changelog entry present; `bb clojure:test:unit` for
   `psi.prompt-assets.skills-discovery-test` passes; `clj-kondo` clean.

## Invariants / ownership

- `psi.prompt-assets.skills` owns discovery config and ordering; callers
  (`app-runtime`) pass nothing new.
- Discovery stays pure over explicit paths (nullable pattern) — tests use
  temp dirs via the existing `:global-skills-dirs` / `:project-skills-dirs`
  options; no reliance on the real home directory.

## Alternatives considered

- *Configurable extra dirs via settings/CLI:* more general, but
  `--skill <path>` already covers ad hoc paths and the standard location
  is fixed by the installer; config adds surface for no current need.
- *Fold `.agents` into a new `:agents` source class:* needless precedence
  complexity; the class distinction users care about is project vs user.
- *Tell users to symlink:* pushes installer-specific work onto every
  user and project.
