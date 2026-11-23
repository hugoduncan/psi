(ns psi.turn-runtime.codex-response-test
  (:require
   [cheshire.core :as json]
   [clojure.test :refer [deftest is testing]]
   [psi.agent-session.test-support :as test-support]
   [psi.ai.core :as ai]
   [psi.ai.providers.http-boundary :as http-boundary]
   [psi.ai.providers.openai :as openai]
   [psi.turn-runtime.core :as turn-runtime]
   [psi.turn-runtime.response-mode-test-support :refer [create-session-context prepared-request]]))

(deftest execute-prepared-request-gpt-6-2-reaches-real-codex-provider-test
  ;; Real dispatch and SSE parsing must produce assistant content, not merely
  ;; preserve the prepared model. Chat Completions cannot parse this Codex data.
  (doseq [id ["gpt-6.2-astra" "gpt-6.2-sol"]]
    (testing id
      (let [[ctx session-id] (create-session-context
                              {:persist? false
                               :oauth-ctx (test-support/oauth-openai-ctx)})
            _ (swap! (:state* ctx) assoc-in
                     [:agent-session :sessions session-id :data :model]
                     {:provider "openai" :id id})
            reply "Codex response through real provider"
            events [{:type "response.output_item.added"
                     :item {:type "message" :id "msg_269" :role "assistant"
                            :status "in_progress" :content []}}
                    {:type "response.content_part.added"
                     :part {:type "output_text" :text ""}}
                    {:type "response.output_text.delta" :delta reply}
                    {:type "response.output_item.done"
                     :item {:type "message" :id "msg_269" :role "assistant"
                            :status "completed"
                            :content [{:type "output_text" :text reply}]}}
                    {:type "response.completed"
                     :response {:model id :status "completed"
                                :usage {:input_tokens 5 :output_tokens 3
                                        :total_tokens 8}}}]
            body (apply str (mapv #(str "data: " (json/generate-string %) "\n\n") events))
            http-client (http-boundary/nullable
                         [{:status 200
                           :body (java.io.ByteArrayInputStream.
                                  (.getBytes body java.nio.charset.StandardCharsets/UTF_8))}])
            prepared (update (prepared-request ctx session-id "turn-gpt-6-2"
                                               {:resolve-runtime-model? true})
                             :prepared-request/ai-options assoc
                             :http-boundary http-client
                             :api-key "aaa.eyJodHRwczovL2FwaS5vcGVuYWkuY29tL2F1dGgiOnsiY2hhdGdwdF9hY2NvdW50X2lkIjoiYWNjX3Rlc3QifX0.bbb")
            result (turn-runtime/execute-prepared-request!
                    (ai/create-context {:providers {:openai openai/provider}})
                    ctx session-id prepared nil)]
        (is (= id (:id (:prepared-request/model prepared))))
        (is (= :turn.outcome/stop (:execution-result/turn-outcome result)))
        (is (= :stop (:execution-result/stop-reason result)))
        (is (nil? (:execution-result/runtime-unsupported-reason result)))
        (is (= [{:type :text :text reply}]
               (get-in result [:execution-result/assistant-message :content])))))))
