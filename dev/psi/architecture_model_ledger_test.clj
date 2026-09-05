(ns psi.architecture-model-ledger-test
  (:require [clojure.string :as string]
            [clojure.test :refer [deftest is testing]]
            [psi.architecture-model-ledger :as ledger-contract]
            [psi.architecture-model-test-support :as support]))

(def revision "0123456789abcdef0123456789abcdef01234567")
(def statement-id :psi.architecture.statement/test)

(defn ledger
  "Builds a minimal bounded ledger fixture."
  [rows revision]
  (str "# Test ledger\n\n"
       "| Statement identity | Statement | Classification | Authoritative evidence |\n"
       "| --- | --- | --- | --- |\n"
       rows
       "\nThe active evidence facts also record Git revision `" revision "`.\n"))

(def valid-row
  "| `:psi.architecture.statement/test` | Test statement. | observed implementation | `source.clj:L1-L2` |\n")

(defn parse-fixture [contents]
  (dissoc (ledger-contract/parse-ledger-contents contents) :entries))

(deftest parse-ledger-contract-test
  (testing "a valid minimal ledger produces deterministic contracts"
    (is (= {:revision revision
            :statement-rows [[statement-id "Test statement."]]
            :status-rows [[statement-id :psi.architecture-statement/status-observed-implementation]]
            :evidence-rows [[statement-id :psi.evidence/source.clj%40L1-L2 revision]]}
           (parse-fixture (ledger valid-row revision))))))

(deftest ledger-classification-status-test
  ;; Maps every supported ledger classification to its canonical model status.
  (doseq [[classification status]
          [["observed implementation"
            :psi.architecture-statement/status-observed-implementation]
           ["documented current/migration state"
            :psi.architecture-statement/status-documented-current-migration]
           ["documented intent"
            :psi.architecture-statement/status-documented-intent]
           ["inference"
            :psi.architecture-statement/status-inference]]]
    (testing classification
      (let [row (string/replace valid-row "observed implementation" classification)]
        (is (= [[statement-id status]]
               (:status-rows (parse-fixture (ledger row revision)))))))))

(deftest parse-ledger-rejects-invalid-contracts-test
  (testing "unsupported classifications fail before source resolution"
    (is (= "The ledger has an unsupported classification."
           (support/exception-message #(parse-fixture
                                        (ledger (string/replace valid-row "observed implementation" "unsupported") revision))))))
  (testing "separator rows must contain exactly four cells"
    (doseq [separator ["| --- |"
                       "| --- | --- | --- | --- | --- |"]]
      (is (= "The ledger table separator must contain exactly four cells."
             (support/exception-message
              #(parse-fixture
                (string/replace (ledger valid-row revision)
                                "| --- | --- | --- | --- |"
                                separator)))))))
  (testing "separator cells require at least three hyphens"
    (is (= {:revision revision
            :statement-rows [[statement-id "Test statement."]]
            :status-rows [[statement-id :psi.architecture-statement/status-observed-implementation]]
            :evidence-rows [[statement-id :psi.evidence/source.clj%40L1-L2 revision]]}
           (parse-fixture (ledger valid-row revision))))
    (doseq [separator ["| - | --- | --- | --- |"
                       "| -- | --- | --- | --- |"]]
      (is (= "The ledger has an invalid table separator."
             (support/exception-message
              #(parse-fixture
                (string/replace (ledger valid-row revision)
                                "| --- | --- | --- | --- |"
                                separator)))))))
  (testing "malformed evidence table rows fail locally"
    (is (= "Malformed ledger table row: [\"`:psi.architecture.statement/test`\" \"Test statement.\" \"observed implementation\"]"
           (support/exception-message #(parse-fixture
                                        (ledger "| `:psi.architecture.statement/test` | Test statement. | observed implementation |\n" revision))))))
  (testing "blank statement text fails locally"
    (is (= (str "Ledger statement text must not be blank: " statement-id)
           (support/exception-message
            #(parse-fixture
              (ledger (string/replace valid-row "Test statement." "") revision))))))
  (testing "no revision declaration fails locally"
    (is (= "The ledger must record exactly one immutable Git revision."
           (support/exception-message
            #(parse-fixture
              (string/replace
               (ledger valid-row revision)
               (str "\nThe active evidence facts also record Git revision `" revision "`.\n")
               ""))))))
  (testing "blank, invalid, and duplicate revisions fail locally"
    (is (= "The ledger must record a 40-character lowercase immutable Git revision."
           (support/exception-message #(parse-fixture (ledger valid-row "")))))
    (is (= "The ledger must record a 40-character lowercase immutable Git revision."
           (support/exception-message #(parse-fixture (ledger valid-row "not-a-revision")))))
    (is (= "The ledger must record exactly one immutable Git revision."
           (support/exception-message
            #(parse-fixture
              (str (ledger valid-row revision)
                   "\nGit revision `" revision "` is duplicated.\n")))))
    (is (= "The ledger must record exactly one immutable Git revision."
           (support/exception-message
            #(parse-fixture
              (str (ledger valid-row revision)
                   "\nGit revision `not-a-revision` is malformed.\n"))))))
  (testing "duplicate statement and evidence contracts fail locally"
    (let [duplicate-row (string/replace valid-row "Test statement." "Other statement.")]
      (is (= "The ledger has duplicate statement rows."
             (support/exception-message #(parse-fixture (ledger (str valid-row duplicate-row) revision))))))
    (let [duplicate-evidence (string/replace valid-row "`source.clj:L1-L2`" "`source.clj:L1-L2`; `source.clj:L1-L2`")]
      (is (= "The ledger has duplicate statement/evidence rows."
             (support/exception-message #(parse-fixture (ledger duplicate-evidence revision))))))))

(deftest bounded-statement-scope-test
  ;; Rejects omissions and additions to psi's fixed architecture-model scope.
  (let [statement-rows (mapv #(vector % "Statement")
                             (sort ledger-contract/bounded-statement-ids))
        require-scope! #(ledger-contract/require-bounded-statement-scope!
                         {:statement-rows %})]
    (testing "a missing required statement fails locally"
      (is (string/starts-with?
           (support/exception-message #(require-scope! (pop statement-rows)))
           "The ledger must contain exactly the fixed bounded statement scope:")))
    (testing "an extra statement fails locally"
      (is (string/starts-with?
           (support/exception-message #(require-scope!
                                        (conj statement-rows
                                              [:psi.architecture.statement/extra "Statement"])))
           "The ledger must contain exactly the fixed bounded statement scope:")))))

(deftest parse-evidence-contract-test
  (testing "multiple canonical locators produce every evidence range"
    (is (= [{:id :psi.evidence/source.clj%40L1-L2
             :path "source.clj"
             :start 1
             :end 2}
            {:id :psi.evidence/other.clj%40L3-L4
             :path "other.clj"
             :start 3
             :end 4}]
           (ledger-contract/parse-evidence "`source.clj:L1-L2`; `other.clj:L3-L4`"))))
  (testing "trailing prose and malformed locators fail locally"
    (doseq [evidence ["`source.clj:L1-L2` trailing prose"
                      "`source.clj:L1-L2`; `other.clj:L3-L4"
                      "`source.clj:L1-L2`; other.clj:L3-L4"
                      "`source.clj:L1-L2`;  `other.clj:L3-L4`"]]
      (is (= (str "Malformed ledger evidence: " evidence)
             (support/exception-message #(ledger-contract/parse-evidence evidence))))))
  (testing "line numbers must use canonical positive decimal notation within long range"
    (doseq [evidence ["`source.clj:L01-L2`"
                      "`source.clj:L1-L02`"
                      "`source.clj:L0-L1`"
                      "`source.clj:L9223372036854775808-L9223372036854775809`"]]
      (is (= (str "Malformed ledger evidence: " evidence)
             (support/exception-message #(ledger-contract/parse-evidence evidence))))))
  (testing "evidence paths must be normalized repository-relative paths"
    (doseq [path ["/absolute/source.clj"
                  "./source.clj"
                  "dir/./source.clj"
                  "dir/../source.clj"
                  "dir//source.clj"
                  "dir/"]]
      (is (= (str "Ledger evidence path must be normalized, repository-relative, and non-traversing: " path)
             (support/exception-message #(ledger-contract/parse-evidence (str "`" path ":L1-L2`"))))))))

(deftest canonical-evidence-id-encoding-test
  ;; Encodes repository paths byte-for-byte in stable project-owned identities.
  (testing "unreserved path characters remain literal"
    (is (= :psi.evidence/src%2FA_z-9.0.clj%40L1-L2
           (ledger-contract/canonical-evidence-id "src/A_z-9.0.clj" 1 2))))
  (testing "reserved path punctuation is uppercase percent encoded"
    (is (= :psi.evidence/dir%20with%20space%2Fthing%3F%23%25.clj%40L3-L4
           (ledger-contract/canonical-evidence-id "dir with space/thing?#%.clj" 3 4))))
  (testing "non-ASCII paths are encoded as UTF-8 octets"
    (is (= :psi.evidence/donn%C3%A9es%2F%E9%9B%AA.clj%40L5-L6
           (ledger-contract/canonical-evidence-id "données/雪.clj" 5 6)))))
