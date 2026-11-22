(ns psi.ai.gpt-6-2-catalog-test
  (:require
   [clojure.test :refer [deftest is testing]]
   [psi.ai.model-registry :as registry]
   [psi.ai.models :as built-in]
   [psi.ai.structured-output :as structured-output]))

(deftest gpt-6-2-catalog-entries-test
  ;; Pin independently evidenced metadata and the composed native capability.
  (registry/init! {})
  (doseq [[id label input output read-cost write-cost]
          [["gpt-6.2-astra" "GPT-6.2 Astra" 8.0 40.0 0.4 10.0]
           ["gpt-6.2-sol" "GPT-6.2 Sol" 2.0 10.0 0.1 2.5]]]
    (testing id
      (let [expected {:id id :name label :provider :openai
                      :api :openai-completions
                      :base-url "https://api.openai.com/v1"
                      :supports-reasoning true :supports-images true :supports-text true
                      :context-window 922000 :max-tokens 128000
                      :input-cost input :output-cost output
                      :cache-read-cost read-cost :cache-write-cost write-cost}
            model (registry/find-model :openai id)]
        (is (= expected (get built-in/openai-models (keyword id))))
        (is (= expected (select-keys model (keys expected))))
        (is (= (structured-output/normalize-structured-output-capability
                structured-output/openai-chat-completions-native-capability)
               (structured-output/effective-capability model)))))))
