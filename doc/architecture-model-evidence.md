# Initial architecture evidence ledger

This is the bounded, statement-level source ledger for the first revision. An
entry is **observed implementation** only where the cited implementation source
establishes it. A documentation-only entry retains the documented status shown
below; it is not upgraded by a matching component name.

| Statement identity | Statement | Classification | Authoritative evidence |
|---|---|---|---|
| `:psi.architecture.statement/engine-statecharts` | Engine provides statechart infrastructure and system state. | observed implementation | `components/engine/src/psi/engine/core.clj:L46-L58`; `components/engine/src/psi/engine/core.clj:L113-L134` |
| `:psi.architecture.statement/query-eql` | Query provides the Pathom3 EQL query surface and resolver/mutation registration. | observed implementation | `components/query/src/psi/query/core.clj:L64-L76`; `components/query/src/psi/query/core.clj:L121-L144` |
| `:psi.architecture.statement/ai-providers` | AI provides provider streaming and registers query resolvers. | observed implementation | `components/ai/src/psi/ai/core.clj:L90-L108`; `components/ai/src/psi/ai/core.clj:L203-L217` |
| `:psi.architecture.statement/agent-session` | Agent-session is the public session façade and delegates context, dispatch, prompting, settings, compaction, introspection, and lifecycle operations. | observed implementation | `components/agent-session/src/psi/agent_session/core.clj:L16-L230` |
| `:psi.architecture.statement/app-runtime` | App-runtime creates live interactive session contexts and bootstraps their sessions. | observed implementation | `components/app-runtime/src/psi/app_runtime.clj:L272-L340`; `components/app-runtime/src/psi/app_runtime.clj:L536-L551` |
| `:psi.architecture.statement/rpc` | RPC exposes high-level runtime, transport-loop, and session request-routing entrypoints. | observed implementation | `components/rpc/src/psi/rpc.clj:L16-L28` |
| `:psi.architecture.statement/tui` | TUI is a differential renderer with focus and overlay management. | observed implementation | `components/tui/src/psi/tui/core.clj:L116-L167`; `components/tui/src/psi/tui/core.clj:L171-L285` |
| `:psi.architecture.statement/emacs-ui` | Emacs UI opens dedicated process buffers and starts their RPC clients. | observed implementation | `components/emacs-ui/psi-entry.el:L137-L200` |
| `:psi.architecture.statement/canonical-state` | The agent-session context creates one root `:state*` map for queryable session state. | observed implementation | `components/agent-session/src/psi/agent_session/context.clj:L96-L105`; `components/agent-session/src/psi/agent_session/context.clj:L300-L319` |
| `:psi.architecture.statement/dispatch-effects` | Agent-session dispatch uses the listed interceptor chain and delegates event handling to the state-kernel pipeline. | observed implementation | `components/agent-session/src/psi/agent_session/dispatch.clj:L148-L184` |
| `:psi.architecture.statement/introspection` | Introspection bridges engine, query, and optional agent-session into a uniform EQL surface. | observed implementation | `components/introspection/src/psi/introspection/core.clj:L55-L69`; `components/introspection/src/psi/introspection/core.clj:L136-L165`; `components/introspection/src/psi/introspection/core.clj:L167-L245` |
| `:psi.architecture.statement/extensions` | Agent-session has an isolated extension registry. | observed implementation | `components/agent-session/src/psi/agent_session/extensions.clj:L1-L44`; `components/agent-session/src/psi/agent_session/context.clj:L300-L319` |
| `:psi.architecture.statement/adapter-convergence` | Shared TUI/Emacs answers should converge in app-runtime while RPC remains transport/protocol adaptation. | documented intent | `doc/architecture.md:L65-L88`; `AGENTS.md:L321-L325` |

The canonical view records exactly these thirteen identities and their `Statement` text. Evidence
identities use the task-defined reversible form
`:psi.evidence/<percent-encoded-path>%40L<start>-L<end>` for every distinct
source range above. The active evidence facts also record Git revision
`a922d085f35ec75c67704cc907b025cdb7b16d1c`, so each path/range resolves
against the immutable repository state from which this ledger was verified.
The extension transaction initially defined only the statement type, status
values, and required status/provenance attributes; append-only follow-ups add
the required statement-text and optional evidence-revision attributes.
