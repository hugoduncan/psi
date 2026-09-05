(ns psi.architecture-model-metara-test
  (:require [clojure.test :refer [deftest is testing]]
            [psi.architecture-model-metara :as metara]
            [psi.architecture-model-test-support :as support]))

(deftest valid-report-contract-test
  ;; Distinguishes malformed public reports from reports carrying failed validity.
  (let [report {:valid? true :diagnostics [:retained]}
        public-report? #(contains? % :valid?)]
    (testing "a valid public report is returned unchanged"
      (is (= report (metara/require-valid! "Test" public-report? :valid? report))))
    (testing "an invalid public report shape throws a diagnostic contract exception"
      (let [malformed-report {:diagnostics [:bad-shape]}
            thrown (support/capture-exception
                    #(metara/require-valid! "Test" public-report? :valid? malformed-report))]
        (is (instance? clojure.lang.ExceptionInfo thrown))
        (is (= {:psi.architecture-model-verifier/contract-failure true}
               (ex-data thrown)))
        (is (= (str "Test report has an invalid public shape: " (pr-str malformed-report))
               (.getMessage thrown)))))
    (testing "a false validity flag retains report diagnostics"
      (let [invalid-report {:valid? false :diagnostics [:invalid]}]
        (is (= (str "Test report is not valid at :valid?: " (pr-str invalid-report))
               (support/exception-message
                #(metara/require-valid! "Test" public-report? :valid? invalid-report))))))))

(deftest verified-projection-contract-test
  ;; Requires a verified disposable projection and retains rebuild diagnostics on failure.
  (let [report {:model.datahike/verified? true
                :model.datahike/diagnostics [:retained]}]
    (testing "a verified rebuild report is returned unchanged"
      (is (= report (metara/require-verified-projection! report))))
    (testing "a false verification flag retains the rebuild report"
      (let [unverified-report {:model.datahike/verified? false
                               :model.datahike/diagnostics [:unverified]}]
        (is (= (str "Projection rebuild report is not verified at :model.datahike/verified?: "
                    (pr-str unverified-report))
               (support/exception-message
                #(metara/require-verified-projection! unverified-report))))))))

(deftest query-row-contract-test
  ;; Requires report metadata and returned rows to match one exact retrieval contract.
  (let [expected [[:statement/a "A"] [:statement/b "B"]]
        report {:model.query/row-count 2
                :model.query/rows [[:statement/b "B"] [:statement/a "A"]]}
        require-rows! #(metara/require-query-rows! "Statement" expected % sort)]
    (testing "matching rows succeed independent of result order"
      (is (= report (require-rows! report))))
    (testing "a reported row-count mismatch fails locally"
      (is (= "Statement query reported 3 rows; expected 2."
             (support/exception-message #(require-rows!
                                          (assoc report :model.query/row-count 3))))))
    (testing "an actual row-count mismatch fails locally"
      (is (= "Statement query returned 1 rows; expected 2."
             (support/exception-message #(require-rows!
                                          (assoc report :model.query/rows [[:statement/a "A"]]))))))
    (testing "duplicate rows fail locally"
      (is (= "Statement query returned duplicate rows."
             (support/exception-message #(require-rows!
                                          (assoc report :model.query/rows
                                                 [[:statement/a "A"] [:statement/a "A"]]))))))
    (testing "wrong row content fails locally"
      (is (= "Statement query rows do not match the expected retrieval contract."
             (support/exception-message #(require-rows!
                                          (assoc report :model.query/rows
                                                 [[:statement/a "A"] [:statement/b "wrong"]]))))))))
