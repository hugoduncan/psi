(ns psi.architecture-model-verifier-test
  (:require [clojure.java.shell :as shell]
            [clojure.string :as string]
            [clojure.test :refer [deftest is]]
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
                         "  (catch clojure.lang.ExceptionInfo error "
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
     [#(support/delete-tree! workspace)])))
