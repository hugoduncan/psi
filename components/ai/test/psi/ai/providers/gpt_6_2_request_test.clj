(ns psi.ai.providers.gpt-6-2-request-test
  (:require
   [cheshire.core :as json]
   [clojure.test :refer [deftest is testing]]
   [psi.ai.conversation :as conv]
   [psi.ai.model-registry :as registry]
   [psi.ai.providers.openai :as openai]
   [psi.provider-auth.oauth.core :as oauth]))

(def ^:private result-schema
  {:type "object" :properties {:ok {:type "boolean"}}
   :required ["ok"] :additionalProperties false})

(def ^:private report-tool
  {:name "report" :description "Report the result" :parameters result-schema})

(deftest gpt-6-2-request-matrix-test
  ;; Real auth routing and builders preserve each id across both wire contracts.
  ;; Off omits effort; it does not promise to disable model-internal reasoning.
  (registry/init! {})
  (doseq [id ["gpt-6.2-astra" "gpt-6.2-sol"]
          auth-kind [:api-key :oauth]
          effort [:off :high]
          mode [:text :tool :structured]]
    (testing (str [id auth-kind effort mode])
      (let [codex? (= :oauth auth-kind)
            ctx {:oauth-ctx
                 (oauth/create-null-context
                  {:credentials {:openai (if codex?
                                           {:type :oauth :access "tok" :refresh "ref"
                                            :expires 99999999999999}
                                           {:type :api-key :key "sk-test"})}})}
            model (registry/resolve-runtime-model ctx :openai id)
            conversation (cond-> (-> (conv/create "Be precise")
                                     (conv/add-user-message "Report success"))
                           (= mode :tool) (conv/add-tool report-tool))
            options (cond-> {:api-key (if codex?
                                        "aaa.eyJodHRwczovL2FwaS5vcGVuYWkuY29tL2F1dGgiOnsiY2hhdGdwdF9hY2NvdW50X2lkIjoiYWNjX3Rlc3QifX0.bbb"
                                        "sk-test")
                             :thinking-level effort}
                      (= mode :structured)
                      (assoc :structured-output
                             {:schema-id :psi.test/report :schema-version 1
                              :name "report_result" :json-schema result-schema
                              :strict? true :fallback-allowed? false}))
            request ((if codex? openai/build-codex-request openai/build-request)
                     conversation model options)
            body (json/parse-string (:body request) true)]
        (is (= id (:model body)))
        (is (= (if codex? :openai-codex-responses :openai-completions) (:api model)))
        (is (= "Report success" (if codex?
                                  (get-in body [:input 0 :content 0 :text])
                                  (get-in body [:messages 1 :content]))))
        (if (= effort :off)
          (is (not (contains? body (if codex? :reasoning :reasoning_effort))))
          (is (= "high" (if codex? (get-in body [:reasoning :effort])
                            (:reasoning_effort body)))))
        (if (= mode :tool)
          (is (= [(if codex?
                    (assoc report-tool :type "function" :strict nil)
                    {:type "function" :function report-tool})]
                 (:tools body)))
          (is (not (contains? body :tools))))
        (if (= mode :structured)
          (is (= (if codex?
                   {:type "json_schema" :name "report_result"
                    :schema result-schema :strict true}
                   {:type "json_schema"
                    :json_schema {:name "report_result" :schema result-schema :strict true}})
                 (if codex? (get-in body [:text :format]) (:response_format body))))
          (is (nil? (if codex? (get-in body [:text :format]) (:response_format body)))))
        (is (not (contains? body (if codex? :response_format :input))))))))
