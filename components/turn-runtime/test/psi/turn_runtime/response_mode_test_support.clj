(ns psi.turn-runtime.response-mode-test-support
  (:require
   [psi.agent-session.core :as session]
   [psi.agent-session.prompt-request :as prompt-request]
   [psi.agent-session.test-support :as test-support]
   [psi.session-state.state :as ss]))

(defn create-session-context
  "Create an isolated session context and return its context and session id."
  ([] (create-session-context {}))
  ([opts]
   (let [ctx (session/create-context (test-support/safe-context-opts opts))
         sd  (session/new-session-in! ctx nil {})]
     [ctx (:session-id sd)])))

(defn prepared-request
  "Prepare a test turn with optional auth-aware runtime model resolution."
  ([ctx session-id]
   (prepared-request ctx session-id "turn-1"))
  ([ctx session-id turn-id]
   (prepared-request ctx session-id turn-id {}))
  ([ctx session-id turn-id {:keys [resolve-runtime-model?]}]
   (let [augmentation-record {:session-id session-id
                              :turn-id turn-id
                              :workflow-run-id nil
                              :status :no-op
                              :replay? false
                              :accepted-operation-count 0
                              :operations []
                              :providers []}]
     (swap! (:state* ctx) assoc-in
            [:agent-session :sessions session-id :data :turn-augmentations turn-id]
            augmentation-record)
     (prompt-request/build-prepared-request
      ctx session-id (cond-> {:turn-id turn-id
                              :user-message {:role "user"
                                             :content [{:type :text :text "hello"}]}}
                       (not resolve-runtime-model?)
                       (assoc :runtime-model (:model (ss/get-session-data-in ctx session-id))))))))
