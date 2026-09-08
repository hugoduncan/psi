(ns psi.rpc.session.command-pickers-test
  (:require
   [clojure.test :refer [deftest is]]
   [psi.agent-session.test-support :as agent-test-support]
   [psi.ai.model-registry :as model-registry]
   [psi.rpc.session :as rpc.session]
   [psi.rpc.session.command-pickers :as command-pickers]
   [psi.rpc-test-support :as support]
   [psi.session-state.state :as ss]))

(defn- capture-model-picker-items
  "Invoke the /model picker command with a capturing emit! and return the
  picker item id pairs [provider id] offered at the picker boundary."
  []
  (let [captured (atom nil)
        emit!    (fn [_event-type payload] (reset! captured payload))]
    (command-pickers/handle-picker-command! "req-1" emit! "/model")
    (->> (get-in @captured [:ui/action :ui/items])
         (mapv :ui.item/id)
         (into #{}))))

(deftest model-picker-offers-enumerated-openai-codex-models-test
  ;; Surface-level acceptance coverage: the /model picker (one of the named
  ;; model-selection surfaces) must offer each of the OAuth/Codex ids
  ;; enumerated below. The list is a hardcoded literal, so this proves nothing
  ;; about ids added to the production `openai-oauth-codex-model-ids` set
  ;; without also being added here; deriving it from that set is tracked by
  ;; Munera task 261 (derive-codex-model-id-test-coverage). The picker derives
  ;; unconditionally from the shared catalog join point, so this also guards
  ;; against a future picker filter dropping the enumerated ids.
  (let [offered (capture-model-picker-items)]
    (doseq [id ["gpt-5.6-sol" "gpt-5.6-terra" "gpt-5.6-luna" "gpt-6-astra"]]
      (is (contains? offered ["openai" id])
          (str "/model picker should offer " id)))))

(deftest model-selection-accepts-enumerated-openai-codex-models-under-oauth-test
  ;; Surface-level *accept*-path coverage: driving each of the enumerated
  ;; OAuth/Codex ids below through the picker-backed selection accept boundary
  ;; (`handle-model-selection!` + `resolve-model`) under an OpenAI OAuth
  ;; context must be accepted and persisted with a success `command-result`,
  ;; and must not take the `unsupported_model` reject branch that bare
  ;; `gpt-5.6` takes. That second half is falsifiable: the reject branch keys
  ;; off `openai-oauth-unsupported-model-ids`, so adding any of these ids to
  ;; that set fails this test.
  ;;
  ;; Scope, stated so it is not over-read: this does NOT prove OAuth/Codex
  ;; routing. `rpc.session/resolve-model` (session.clj:210-220) falls back to a
  ;; linear `ai-models/all-models` scan, and `persistable-model` keeps only
  ;; `{:provider :id :reasoning}` — so if codex resolution regressed to nil,
  ;; the plain catalog entry would be found and both the message and the
  ;; persisted map would be byte-identical. Verified by probe, not argued:
  ;; removing an id from `openai-oauth-codex-model-ids` leaves this namespace
  ;; green while failing `psi.ai.model-registry-test`. No selection surface can
  ;; prove routing; that lives in `psi.ai.model-registry-test`
  ;; (`resolve-runtime-model`) and `psi.turn-runtime.response-mode-test`
  ;; (preflight + provider-seam dispatch).
  ;;
  ;; The list is a hardcoded literal, not the production
  ;; `openai-oauth-codex-model-ids` set — deriving it is tracked by Munera task
  ;; 261 (derive-codex-model-id-test-coverage).
  (doseq [id ["gpt-5.6-sol" "gpt-5.6-terra" "gpt-5.6-luna" "gpt-6-astra"]]
    (let [[ctx sid] (support/create-session-context
                     {:oauth-ctx (agent-test-support/oauth-openai-ctx)})
          emitted   (atom [])
          emit!     (fn [event payload]
                      (swap! emitted conj {:event event :payload payload}))]
      (command-pickers/handle-model-selection!
       ctx sid
       (fn [ctx' provider id']
         (rpc.session/resolve-model ctx' provider id'))
       emit!
       {:provider "openai" :id id})
      (is (= [{:event "command-result"
               :payload {:type "text"
                         :message (model-registry/model-set-message
                                   {:provider "openai" :id id})}}]
             @emitted)
          (str id " should emit a model-set success result under OAuth"))
      (is (= {:provider "openai" :id id :reasoning true}
             (:model (ss/get-session-data-in ctx sid)))
          (str id " should be persisted as the selected model")))))
