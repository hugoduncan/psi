🔁 Prove OpenAI transport dispatch with real provider logic over nullable HTTP response data, not an injected `:stream` function that echoes its model arguments. An echo provider replaces the request/response logic the proof should exercise.

Use real auth-aware model resolution and `openai/provider`; supply Codex SSE bytes through `psi.ai.providers.http-boundary/nullable` via `:http-boundary`, with a synthetic account-bearing token. Assert downstream assistant content and positive stop outcomes, not just the prepared model or provider invocation.

Make the fixture transport-discriminating: Codex output events must produce text through the real Codex parser. Temporarily changing the dispatched `:api` to Chat Completions must fail the content assertion. Task 269 demonstrated empty content under that mutation, then removed it. This verifies that the test locks routing as well as parsing without live credentials or logic stubs.

Reusable fixture: `components/turn-runtime/test/psi/turn_runtime/codex_response_test.clj`. Evidence: task 269 test-review follow-up; commits `19a650bee`, `7975e2711`.
