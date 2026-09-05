(ns psi.architecture-model-verifier-test
  (:require [clojure.java.shell :as shell]
            [clojure.string :as string]
            [clojure.test :refer [deftest is testing]]
            [psi.architecture-model-test-support :as support]
            [psi.architecture-model-verifier :as verifier]))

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
  (dissoc (verifier/parse-ledger-contents contents) :entries))

(defn exception-message [f]
  (try
    (f)
    nil
    (catch AssertionError error
      (some-> (.getMessage error)
              string/split-lines
              first
              (#(string/replace % "Assert failed: " ""))))))

(defn run-fixture-git!
  "Runs a Git fixture command with repository-local policy and fails immediately."
  [root hooks-path & arguments]
  (let [{:keys [exit out err] :as result}
        (apply shell/sh
               (concat ["git"
                        "-c" "commit.gpgsign=false"
                        "-c" (str "core.hooksPath=" hooks-path)
                        "-c" "user.email=test@example.com"
                        "-c" "user.name=Test"]
                       arguments
                       [:dir root]))]
    (when-not (zero? exit)
      (throw (ex-info (str "Git fixture setup failed: " (string/join " " arguments)
                           "\n" err out)
                      {:arguments arguments
                       :exit exit})))
    result))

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
           (exception-message #(parse-fixture
                                (ledger (string/replace valid-row "observed implementation" "unsupported") revision))))))
  (testing "separator rows must contain exactly four cells"
    (doseq [separator ["| --- |"
                       "| --- | --- | --- | --- | --- |"]]
      (is (= "The ledger table separator must contain exactly four cells."
             (exception-message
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
             (exception-message
              #(parse-fixture
                (string/replace (ledger valid-row revision)
                                "| --- | --- | --- | --- |"
                                separator)))))))
  (testing "malformed evidence table rows fail locally"
    (is (= "Malformed ledger table row: [\"`:psi.architecture.statement/test`\" \"Test statement.\" \"observed implementation\"]"
           (exception-message #(parse-fixture
                                (ledger "| `:psi.architecture.statement/test` | Test statement. | observed implementation |\n" revision))))))
  (testing "blank statement text fails locally"
    (is (= (str "Ledger statement text must not be blank: " statement-id)
           (exception-message
            #(parse-fixture
              (ledger (string/replace valid-row "Test statement." "") revision))))))
  (testing "no revision declaration fails locally"
    (is (= "The ledger must record exactly one immutable Git revision."
           (exception-message
            #(parse-fixture
              (string/replace
               (ledger valid-row revision)
               (str "\nThe active evidence facts also record Git revision `" revision "`.\n")
               ""))))))
  (testing "blank, invalid, and duplicate revisions fail locally"
    (is (= "The ledger must record a 40-character lowercase immutable Git revision."
           (exception-message #(parse-fixture (ledger valid-row "")))))
    (is (= "The ledger must record a 40-character lowercase immutable Git revision."
           (exception-message #(parse-fixture (ledger valid-row "not-a-revision")))))
    (is (= "The ledger must record exactly one immutable Git revision."
           (exception-message
            #(parse-fixture
              (str (ledger valid-row revision)
                   "\nGit revision `" revision "` is duplicated.\n")))))
    (is (= "The ledger must record exactly one immutable Git revision."
           (exception-message
            #(parse-fixture
              (str (ledger valid-row revision)
                   "\nGit revision `not-a-revision` is malformed.\n"))))))
  (testing "duplicate statement and evidence contracts fail locally"
    (let [duplicate-row (string/replace valid-row "Test statement." "Other statement.")]
      (is (= "The ledger has duplicate statement rows."
             (exception-message #(parse-fixture (ledger (str valid-row duplicate-row) revision))))))
    (let [duplicate-evidence (string/replace valid-row "`source.clj:L1-L2`" "`source.clj:L1-L2`; `source.clj:L1-L2`")]
      (is (= "The ledger has duplicate statement/evidence rows."
             (exception-message #(parse-fixture (ledger duplicate-evidence revision))))))))

(deftest bounded-statement-scope-test
  ;; Rejects omissions and additions to psi's fixed architecture-model scope.
  (let [statement-rows (mapv #(vector % "Statement")
                             (sort verifier/bounded-statement-ids))
        require-scope! #(verifier/require-bounded-statement-scope!
                         {:statement-rows %})]
    (testing "a missing required statement fails locally"
      (is (string/starts-with?
           (exception-message #(require-scope! (pop statement-rows)))
           "The ledger must contain exactly the fixed bounded statement scope:")))
    (testing "an extra statement fails locally"
      (is (string/starts-with?
           (exception-message #(require-scope!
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
           (verifier/parse-evidence "`source.clj:L1-L2`; `other.clj:L3-L4`"))))
  (testing "trailing prose and malformed locators fail locally"
    (doseq [evidence ["`source.clj:L1-L2` trailing prose"
                      "`source.clj:L1-L2`; `other.clj:L3-L4"
                      "`source.clj:L1-L2`; other.clj:L3-L4"
                      "`source.clj:L1-L2`;  `other.clj:L3-L4`"]]
      (is (= (str "Malformed ledger evidence: " evidence)
             (exception-message #(verifier/parse-evidence evidence))))))
  (testing "line numbers must use canonical positive decimal notation within long range"
    (doseq [evidence ["`source.clj:L01-L2`"
                      "`source.clj:L1-L02`"
                      "`source.clj:L0-L1`"
                      "`source.clj:L9223372036854775808-L9223372036854775809`"]]
      (is (= (str "Malformed ledger evidence: " evidence)
             (exception-message #(verifier/parse-evidence evidence))))))
  (testing "evidence paths must be normalized repository-relative paths"
    (doseq [path ["/absolute/source.clj"
                  "./source.clj"
                  "dir/./source.clj"
                  "dir/../source.clj"
                  "dir//source.clj"
                  "dir/"]]
      (is (= (str "Ledger evidence path must be normalized, repository-relative, and non-traversing: " path)
             (exception-message #(verifier/parse-evidence (str "`" path ":L1-L2`"))))))))

(deftest inclusive-line-range-test
  ;; Recognizes exactly one-based inclusive ranges within the source line count.
  (testing "valid inclusive ranges"
    (is (true? (verifier/inclusive-line-range? 2 1 2))))
  (testing "lower, inverted, and upper boundaries"
    (doseq [[start end] [[0 1] [2 1] [3 4]]]
      (is (false? (verifier/inclusive-line-range? 2 start end))))))

(deftest verification-root-cleanup-test
  ;; Public verification removes its invocation-owned root after preflight failure.
  (let [workspace (java.nio.file.Files/createTempDirectory
                   "architecture-public-verification-cleanup-"
                   (make-array java.nio.file.attribute.FileAttribute 0))]
    (support/run-with-cleanup!
     (fn []
       (let [temp-parent (java.nio.file.Files/createDirectory
                          (.resolve workspace "tmp")
                          (make-array java.nio.file.attribute.FileAttribute 0))
             ledger-path (.resolve workspace "ledger.md")
             expression (str
                         "(require '[psi.architecture-model-verifier :as verifier]) "
                         "(try "
                         "  (verifier/verify! " (pr-str (str ledger-path)) ") "
                         "  (throw (ex-info \"Expected bounded-scope rejection.\" {})) "
                         "  (catch AssertionError error "
                         "    (println (.getMessage error))))")]
         (spit (.toFile ledger-path) (ledger valid-row revision))
         (let [{:keys [exit out err]}
               (shell/sh (str (java.nio.file.Path/of
                               (System/getProperty "java.home")
                               (into-array String ["bin" "java"])))
                         (str "-Djava.io.tmpdir=" temp-parent)
                         "-cp" (System/getProperty "java.class.path")
                         "clojure.main" "-e" expression)]
           (is (zero? exit) (str err out))
           (is (string/includes?
                out
                "The ledger must contain exactly the fixed bounded statement scope:"))
           (with-open [paths (java.nio.file.Files/list temp-parent)]
             (is (empty? (vec (iterator-seq (.iterator paths)))))))))
     [#(verifier/delete-tree! workspace)])))

(deftest verification-cleanup-failure-reporting-test
  ;; Surfaces cleanup failures and preserves primary verification failures.
  (let [cleanup-error (ex-info "cleanup failed" {})]
    (testing "cleanup-only failure is surfaced"
      (let [thrown (try
                     (verifier/run-with-cleanup! (constantly :complete) #(throw cleanup-error))
                     nil
                     (catch Throwable error
                       error))]
        (is (identical? cleanup-error thrown))))
    (testing "cleanup failure is attached to a primary failure"
      (let [primary-error (ex-info "verification failed" {})
            thrown (try
                     (verifier/run-with-cleanup!
                      #(throw primary-error)
                      #(throw cleanup-error))
                     nil
                     (catch Throwable error
                       error))]
        (is (identical? primary-error thrown))
        (is (= [cleanup-error]
               (vec (.getSuppressed ^Throwable thrown))))))))

(deftest valid-report-contract-test
  ;; Distinguishes malformed public reports from reports carrying failed validity.
  (let [report {:valid? true :diagnostics [:retained]}
        public-report? #(contains? % :valid?)]
    (testing "a valid public report is returned unchanged"
      (is (= report (verifier/require-valid! "Test" public-report? :valid? report))))
    (testing "an invalid public report shape retains report diagnostics"
      (let [malformed-report {:diagnostics [:bad-shape]}]
        (is (= (str "Test report has an invalid public shape: " (pr-str malformed-report))
               (exception-message
                #(verifier/require-valid! "Test" public-report? :valid? malformed-report))))))
    (testing "a false validity flag retains report diagnostics"
      (let [invalid-report {:valid? false :diagnostics [:invalid]}]
        (is (= (str "Test report is not valid at :valid?: " (pr-str invalid-report))
               (exception-message
                #(verifier/require-valid! "Test" public-report? :valid? invalid-report))))))))

(deftest verified-projection-contract-test
  ;; Requires a verified disposable projection and retains rebuild diagnostics on failure.
  (let [report {:model.datahike/verified? true
                :model.datahike/diagnostics [:retained]}]
    (testing "a verified rebuild report is returned unchanged"
      (is (= report (verifier/require-verified-projection! report))))
    (testing "a false verification flag retains the rebuild report"
      (let [unverified-report {:model.datahike/verified? false
                               :model.datahike/diagnostics [:unverified]}]
        (is (= (str "Projection rebuild report is not verified at :model.datahike/verified?: "
                    (pr-str unverified-report))
               (exception-message
                #(verifier/require-verified-projection! unverified-report))))))))

(deftest query-row-contract-test
  ;; Requires report metadata and returned rows to match one exact retrieval contract.
  (let [expected [[:statement/a "A"] [:statement/b "B"]]
        report {:model.query/row-count 2
                :model.query/rows [[:statement/b "B"] [:statement/a "A"]]}
        require-rows! #(verifier/require-query-rows! "Statement" expected % sort)]
    (testing "matching rows succeed independent of result order"
      (is (= report (require-rows! report))))
    (testing "a reported row-count mismatch fails locally"
      (is (= "Statement query reported 3 rows; expected 2."
             (exception-message #(require-rows!
                                  (assoc report :model.query/row-count 3))))))
    (testing "an actual row-count mismatch fails locally"
      (is (= "Statement query returned 1 rows; expected 2."
             (exception-message #(require-rows!
                                  (assoc report :model.query/rows [[:statement/a "A"]]))))))
    (testing "duplicate rows fail locally"
      (is (= "Statement query returned duplicate rows."
             (exception-message #(require-rows!
                                  (assoc report :model.query/rows
                                         [[:statement/a "A"] [:statement/a "A"]]))))))
    (testing "wrong row content fails locally"
      (is (= "Statement query rows do not match the expected retrieval contract."
             (exception-message #(require-rows!
                                  (assoc report :model.query/rows
                                         [[:statement/a "A"] [:statement/b "wrong"]]))))))))

(deftest evidence-range-revision-resolution-test
  ;; Enforces inclusive source ranges against an actual committed Git revision.
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "architecture-evidence-range-"
                       (make-array java.nio.file.attribute.FileAttribute 0)))
        hooks-path (.getPath (java.io.File. root "disabled-hooks"))]
    (support/run-with-cleanup!
     (fn []
       (spit (java.io.File. root "source.clj") "one\ntwo\nthree\n")
       (run-fixture-git! root hooks-path "init" "--quiet")
       (run-fixture-git! root hooks-path "add" "source.clj")
       (run-fixture-git! root hooks-path "commit" "--quiet" "-m" "fixture")
       (let [revision (string/trim (:out (run-fixture-git! root hooks-path
                                                           "rev-parse" "HEAD")))
             entries (fn [start end]
                       [{:id statement-id
                         :evidence [{:path "source.clj" :start start :end end}]}])]
         (testing "a valid inclusive range succeeds"
           (is (nil? (verifier/require-evidence-ranges-at-revision!
                      (.getPath root) revision (entries 2 3)))))
         (testing "an invalid committed source range fails"
           (is (= (str "Ledger evidence range is invalid at " revision
                       ":source.clj:L3-L4 for " statement-id)
                  (exception-message
                   #(verifier/require-evidence-ranges-at-revision!
                     (.getPath root) revision (entries 3 4))))))
         (testing "an unavailable immutable revision fails"
           (let [unavailable-revision "ffffffffffffffffffffffffffffffffffffffff"]
             (is (string/starts-with?
                  (exception-message
                   #(verifier/require-evidence-ranges-at-revision!
                     (.getPath root) unavailable-revision (entries 1 1)))
                  (str "Ledger evidence is unavailable at " unavailable-revision
                       ":source.clj:")))))
         (testing "a missing path at a valid revision fails"
           (is (string/starts-with?
                (exception-message
                 #(verifier/require-evidence-ranges-at-revision!
                   (.getPath root) revision
                   [{:id statement-id
                     :evidence [{:path "missing.clj" :start 1 :end 1}]}]))
                (str "Ledger evidence is unavailable at " revision
                     ":missing.clj:"))))))
     [#(verifier/delete-tree! (.toPath root))])))

(def canonical-transaction-id "01234567-89ab-7def-8123-456789abcdef")

(defn with-temp-directory
  ([prefix f]
   (with-temp-directory prefix f verifier/delete-tree!))
  ([prefix f delete!]
   (let [root (java.nio.file.Files/createTempDirectory
               prefix
               (make-array java.nio.file.attribute.FileAttribute 0))
         result (volatile! nil)
         primary-error (volatile! nil)]
     (try
       (vreset! result (f root))
       (catch Throwable error
         (vreset! primary-error error)))
     (try
       (delete! root)
       (catch Throwable cleanup-error
         (if-let [error @primary-error]
           (.addSuppressed ^Throwable error cleanup-error)
           (vreset! primary-error cleanup-error))))
     (if-let [error @primary-error]
       (throw error)
       @result))))

(deftest temp-directory-cleanup-failure-reporting-test
  ;; Preserves body failures while retaining cleanup diagnostics.
  (testing "cleanup-only failures are surfaced"
    (let [cleanup-error (ex-info "cleanup failed" {})
          thrown (try
                   (with-temp-directory
                     "architecture-cleanup-only-"
                     identity
                     (fn [root]
                       (verifier/delete-tree! root)
                       (throw cleanup-error)))
                   nil
                   (catch Throwable error
                     error))]
      (is (identical? cleanup-error thrown))))
  (testing "cleanup failures are attached to primary failures"
    (let [primary-error (ex-info "body failed" {})
          cleanup-error (ex-info "cleanup failed" {})
          thrown (try
                   (with-temp-directory
                     "architecture-primary-cleanup-"
                     (fn [_root]
                       (throw primary-error))
                     (fn [root]
                       (verifier/delete-tree! root)
                       (throw cleanup-error)))
                   nil
                   (catch Throwable error
                     error))]
      (is (identical? primary-error thrown))
      (is (= [cleanup-error]
             (vec (.getSuppressed ^Throwable thrown)))))))

(defn create-canonical-source-tree! [root]
  (spit (.toFile (.resolve root "project-model.edn")) "{}")
  (java.nio.file.Files/createDirectory
   (.resolve root "transactions")
   (make-array java.nio.file.attribute.FileAttribute 0))
  (spit (.toFile (.resolve root
                           (str "transactions/" canonical-transaction-id ".edn")))
        "{}"))

(defn with-canonical-source-tree [f]
  (with-temp-directory
    "architecture-source-tree-"
    (fn [root]
      (create-canonical-source-tree! root)
      (f root))))

(deftest canonical-tree-copy-test
  ;; Copies canonical source with JVM filesystem APIs and retains boundary diagnostics.
  (with-canonical-source-tree
    (fn [source-root]
      (testing "a canonical tree is copied beneath the disposable project root"
        (with-temp-directory
          "architecture-copy-destination-"
          (fn [project-root]
            (let [destination (verifier/copy-canonical-tree! source-root project-root)]
              (is (= (.resolve project-root ".project-model") destination))
              (is (= "{}" (slurp (.toFile (.resolve destination "project-model.edn")))))
              (is (= "{}" (slurp (.toFile
                                  (.resolve destination
                                            (str "transactions/" canonical-transaction-id ".edn"))))))))))
      (testing "a copy failure identifies its source, destination, and cause"
        (with-temp-directory
          "architecture-copy-failure-"
          (fn [project-root]
            (let [destination (.resolve project-root ".project-model")
                  manifest (.resolve destination "project-model.edn")]
              (java.nio.file.Files/createDirectories
               manifest (make-array java.nio.file.attribute.FileAttribute 0))
              (let [thrown (try
                             (verifier/copy-canonical-tree! source-root project-root)
                             nil
                             (catch clojure.lang.ExceptionInfo error
                               error))]
                (is (= {:source (str source-root)
                        :destination (str destination)
                        :cause (.getMessage (.getCause thrown))}
                       (ex-data thrown)))
                (is (string/includes? (.getMessage thrown) (str source-root)))
                (is (string/includes? (.getMessage thrown) (str destination)))
                (is (string/includes? (.getMessage thrown)
                                      (.getMessage (.getCause thrown))))))))))))

(deftest canonical-source-tree-test
  ;; Gives every canonical-source boundary an independently constructed tree.
  (testing "a canonical source-only tree succeeds"
    (with-canonical-source-tree
      (fn [root]
        (is (nil? (verifier/require-canonical-source-tree! root))))))
  (testing "a symbolic-link model root fails"
    (with-canonical-source-tree
      (fn [root]
        (with-temp-directory
          "architecture-source-link-root-"
          (fn [link-root]
            (let [linked-root (.resolve link-root "model-root-link")]
              (java.nio.file.Files/createSymbolicLink
               linked-root root
               (make-array java.nio.file.attribute.FileAttribute 0))
              (is (= "The canonical project model root must be a directory, not a symbolic link."
                     (exception-message
                      #(verifier/require-canonical-source-tree! linked-root))))))))))
  (testing "a missing manifest fails"
    (with-canonical-source-tree
      (fn [root]
        (java.nio.file.Files/delete (.resolve root "project-model.edn"))
        (is (= "The canonical project model must contain project-model.edn."
               (exception-message
                #(verifier/require-canonical-source-tree! root)))))))
  (testing "a missing transactions directory fails"
    (with-canonical-source-tree
      (fn [root]
        (verifier/delete-tree! (.resolve root "transactions"))
        (is (= "The canonical project model must contain a transactions directory."
               (exception-message
                #(verifier/require-canonical-source-tree! root)))))))
  (testing "a symbolic-link manifest fails"
    (with-canonical-source-tree
      (fn [root]
        (with-temp-directory
          "architecture-manifest-link-target-"
          (fn [target-root]
            (let [manifest (.resolve root "project-model.edn")
                  target (.resolve target-root "project-model.edn")]
              (java.nio.file.Files/delete manifest)
              (spit (.toFile target) "{}")
              (java.nio.file.Files/createSymbolicLink
               manifest target
               (make-array java.nio.file.attribute.FileAttribute 0))
              (is (= "The canonical project model must contain project-model.edn."
                     (exception-message
                      #(verifier/require-canonical-source-tree! root))))))))))
  (testing "a symbolic-link transactions directory fails"
    (with-canonical-source-tree
      (fn [root]
        (with-temp-directory
          "architecture-transactions-link-target-"
          (fn [target-root]
            (let [transactions (.resolve root "transactions")
                  target (.resolve target-root "transactions")]
              (verifier/delete-tree! transactions)
              (java.nio.file.Files/createDirectory
               target (make-array java.nio.file.attribute.FileAttribute 0))
              (java.nio.file.Files/createSymbolicLink
               transactions target
               (make-array java.nio.file.attribute.FileAttribute 0))
              (is (= "The canonical project model must contain a transactions directory."
                     (exception-message
                      #(verifier/require-canonical-source-tree! root))))))))))
  (testing "a symbolic-link transaction source fails"
    (with-canonical-source-tree
      (fn [root]
        (with-temp-directory
          "architecture-transaction-link-target-"
          (fn [target-root]
            (let [relative "transactions/11234567-89ab-7def-8123-456789abcdef.edn"
                  target (.resolve target-root "transaction.edn")]
              (spit (.toFile target) "{}")
              (java.nio.file.Files/createSymbolicLink
               (.resolve root relative) target
               (make-array java.nio.file.attribute.FileAttribute 0))
              (is (= (str "Non-canonical project-model artifact: " relative)
                     (exception-message
                      #(verifier/require-canonical-source-tree! root))))))))))
  (doseq [[description filename]
          [["a non-UUID transaction source fails"
            "transactions/not-a-uuid.edn"]
           ["a non-v7 UUID transaction source fails"
            "transactions/01234567-89ab-4def-8123-456789abcdef.edn"]
           ["an uppercase UUID-v7 transaction source fails"
            "transactions/11234567-89AB-7def-8123-456789abcdef.edn"]
           ["a UUID-v7 transaction source with a non-RFC variant fails"
            "transactions/01234567-89ab-7def-7123-456789abcdef.edn"]]]
    (testing description
      (with-canonical-source-tree
        (fn [root]
          (spit (.toFile (.resolve root filename)) "{}")
          (is (= (str "Non-canonical project-model artifact: " filename)
                 (exception-message
                  #(verifier/require-canonical-source-tree! root))))))))
  (testing "generated projection state fails"
    (with-canonical-source-tree
      (fn [root]
        (java.nio.file.Files/createDirectory
         (.resolve root "generated")
         (make-array java.nio.file.attribute.FileAttribute 0))
        (is (= "Non-canonical project-model artifact: generated"
               (exception-message
                #(verifier/require-canonical-source-tree! root)))))))
  (testing "other non-canonical artifacts fail"
    (with-canonical-source-tree
      (fn [root]
        (spit (.toFile (.resolve root "notes.edn")) "{}")
        (is (= "Non-canonical project-model artifact: notes.edn"
               (exception-message
                #(verifier/require-canonical-source-tree! root))))))))

(deftest canonical-evidence-id-encoding-test
  ;; Encodes repository paths byte-for-byte in stable project-owned identities.
  (testing "unreserved path characters remain literal"
    (is (= :psi.evidence/src%2FA_z-9.0.clj%40L1-L2
           (verifier/canonical-evidence-id "src/A_z-9.0.clj" 1 2))))
  (testing "reserved path punctuation is uppercase percent encoded"
    (is (= :psi.evidence/dir%20with%20space%2Fthing%3F%23%25.clj%40L3-L4
           (verifier/canonical-evidence-id "dir with space/thing?#%.clj" 3 4))))
  (testing "non-ASCII paths are encoded as UTF-8 octets"
    (is (= :psi.evidence/donn%C3%A9es%2F%E9%9B%AA.clj%40L5-L6
           (verifier/canonical-evidence-id "données/雪.clj" 5 6)))))
