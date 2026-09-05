# Model psi's architecture with Metara

## Goal

Create a source-grounded Metara project model that makes psi's current architecture inspectable as a revisioned, validated architecture record rather than leaving it solely distributed across prose documentation and source layout.

## Context

psi already describes its architectural intent and current state in `AGENTS.md`, `ramora/META.md`, and `doc/architecture.md`. The repository already has a development-only pinned Metara dependency, but contains no `.project-model/` canonical model source. Consequently, architectural components, boundaries, evidence, and the distinction between implemented and aspirational architecture are not available as validated, queryable model data.

The model must describe psi as it is evidenced today. It must not promote roadmap targets, convergence goals, or inferred implementation details into observed facts.

## Scope

- Establish the canonical `.project-model/` source for psi using Metara's public project-recording workflow.
- Select the smallest Metara vocabulary that can represent the required architecture record. When the closed built-in vocabulary cannot canonically represent a required project-specific architecture concept, create the smallest project-owned vocabulary extension through Metara's supported public modelling workflow; use `architecture.reasoning` only when its architecture, context, provenance, quality, or decision concepts are needed.
- Record a bounded initial architecture view covering the major runtime components and their documented responsibilities and boundaries:
  - engine/statecharts, query/EQL, AI providers, agent/session domain, app-runtime, RPC, TUI, and Emacs UI;
  - canonical state, dispatch/effects, introspection, extensions, and adapter convergence boundaries where source evidence supports them.
- Preserve provenance for every recorded statement by identifying the authoritative repository source(s). `evidence-ledger.md` is the bounded, statement-level construction input: it records exact source ranges and classifications before transaction construction. Where the selected built-in vocabulary has no canonical general status for an architecture statement, define the minimum project-specific vocabulary required to represent the statement's epistemic classification.
- Apply the evidence-authority rule statement by statement: classify a claim as observed implementation only when direct runtime observation or inspected implementation source supports it (runtime is preferred); classify claims supported only by `AGENTS.md`, `ramora/META.md`, or `doc/architecture.md` as documented current/migration state or documented intent, according to that source's wording. Record each specific evidence source with the statement; documentation is never promoted to an observed fact.
- Represent documented architecture intent, current migration/convergence status, and observed implementation facts without conflating them.
- Add an append-only canonical transaction sequence: first the project-owned vocabulary extension, then the architecture view based on it; set the manifest's one selected head to the view transaction.
- Validate generic project structure and every applicable imported-vocabulary semantic layer through Metara public APIs, rebuild only a disposable projection for verification, and run a bounded read-only query that demonstrates retrieval of the recorded architecture.
- Document enough local usage guidance for a future maintainer to locate the model, understand its evidence boundary, validate it, and extend it through new transactions rather than edits to existing transaction content.

## Out of scope

- Changing psi runtime behavior, component boundaries, source namespaces, or adapter implementation.
- Treating generated Datahike state or exported projections as canonical source, or committing generated state.
- Modelling every namespace, resolver, mutation, test, workflow, or historical architectural decision in the first revision.
- Modifying Metara, copying or altering immutable Metara library transactions, or using Metara private APIs. A minimal project-owned vocabulary extension required by this design is in scope.
- Encoding undocumented aspirations as implemented architecture, or deriving facts solely from names when repository evidence is insufficient.
- Publishing model changes without explicit authorization. This task's explicit completion instruction authorizes one task-owned Git commit after validation; it does not authorize any other publication or commit of unrelated worktree changes.

## Design constraints and invariants

- Canonical authority is `.project-model/project-model.edn` plus UUID-named transaction sources. The manifest selects exactly one head; generated state is disposable.
- Existing canonical transaction bytes are immutable. Later corrections and extensions are new transactions based on the current selected head.
- Model identities must be stable, project-owned keywords and checked for collision before use.
- Transactions use format-v1 canonical serialization, v7 transaction IDs, and public content-hash construction. Built-in vocabulary imports use only Metara's supported closed registry; a project-owned vocabulary extension is defined as canonical project source and must not alter or shadow imported library vocabulary.
- The model's claims must be source-grounded. Use built-in canonical observation, claim, decision, and derived-result shapes where they apply. For arbitrary architecture statements whose required epistemic classification is unsupported, the project-owned vocabulary defines only the minimum explicit status concept and permitted values needed to distinguish observed implementation, documented current/migration state, documented intent, and inference; it must carry provenance and must not represent unsupported facts as observed. Define that status concept as a project-owned content language (a `:meta.model/model`) and its four status values as project-owned entity types; define one required, single-valued status attribute whose domain is the project-owned architecture-statement entity type and whose value type is that status entity type. Define a required, many-valued provenance attribute on the same statement type with `:meta.value/ref` values. The architecture statement entity type is a `:model.view/model-element`; its required `:model.view/member-of` relation locates it in the initial view revision. This extension is its own append-only transaction before the transaction that records the view, and the view declares the extension in `:model.view/uses-language`. No project-specific status attribute is applied to an imported-vocabulary entity type.
- Validation succeeds before rebuild; rebuild succeeds before query; queries are read-only and never repair a projection.
- The committed model tree contains canonical manifest and transaction source only—never `generated/` data.
- The initial model stays deliberately bounded and navigable: it provides a useful architectural view and traceable evidence, not an exhaustive duplicate of source or prose.

## Acceptance criteria

1. `.project-model/` exists as canonical Metara source with one manifest-selected head and a valid append-only transaction DAG.
2. The selected built-in vocabulary imports and any project-owned vocabulary extension are the smallest set that represents the initial architecture view. The extension neither modifies nor shadows imported library vocabulary, and any use of `architecture.reasoning` is justified by represented concepts.
3. A validated architecture view identifies the scoped major components, their documented responsibilities, and the critical runtime/adapter boundaries without asserting unsupported relations.
4. Each modelled architectural statement has explicit repository evidence and a canonical epistemic classification. Built-in status shapes are used where applicable; otherwise the project-owned extension distinguishes observed implementation, documented current/migration state, documented intent, and inference without conflation.
5. Public Metara APIs report valid generic project validation and all applicable vocabulary semantic validations.
6. A disposable rebuild reports a valid, verified projection, and a bounded public query returns the expected architecture-model entities or relations.
7. No generated projection artifacts are committed, and existing unrelated Metara dependency configuration and repository changes are preserved.
8. Repository documentation explains the model location, its evidence/status discipline, validation/retrieval workflow, and append-only extension rule.
