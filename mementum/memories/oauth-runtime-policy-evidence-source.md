🎯 OAuth-backed provider runtime policy must be decided from evidence against the *runtime-equivalent* backend and account class — not the platform API surface.

For OpenAI OAuth (ChatGPT account), the platform Chat Completions endpoint (`api.openai.com/v1/chat/completions`) returned `429 insufficient_quota` for candidate models — a red herring that is NOT the runtime surface. The authoritative probe is the ChatGPT/Codex backend the runtime actually uses (`chatgpt.com/backend-api/codex/responses`). There, `gpt-5.5` was accepted (failing only because the one-off probe was non-streaming) while `gpt-5.6` was explicitly rejected: "model is not supported when using Codex with a ChatGPT account."

Rules:
- Explicit model-support rejection from the runtime-equivalent backend = hard negative evidence for that backend/id combo.
- A quota/billing error on a *different* surface proves nothing about routing policy.
- No silent fallback to another model/transport without equivalent structured probe evidence + explicit encoded policy + regression tests.
- Diagnostic probes should print structured status/body, not assert via `clojure.test`; keep them as `/tmp` diagnostics, pin the resolved policy in deterministic unit tests. (task 245)

**Recipe — verifying an OpenAI model id under psi's own credentials.** There is no OpenAI API key in `~/.psi/agent/auth.json` (the credential is an OAuth token), so `GET /v1/models/{id}` is unavailable. `POST https://chatgpt.com/backend-api/codex/responses` with `authorization: Bearer <access>`, `chatgpt-account-id` (from the token's `https://api.openai.com/auth` claim), `originator: psi`, and `"stream": true` — a non-streaming body is rejected with `{:detail "Stream must be set to true"}` (tasks 188, 245). Read the echoed `"model"` from the `response.created` SSE event, and repeat with a known-good sibling id as control. (task 259: `gpt-6-astra` and a `gpt-5.6-sol` control both returned HTTP 200.)
