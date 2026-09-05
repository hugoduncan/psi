(ns psi.architecture-model-source-test
  (:require [clojure.string :as string]
            [clojure.test :refer [deftest is testing]]
            [psi.architecture-model-source :as source]
            [psi.architecture-model-test-support :as support]))

(def statement-id :psi.architecture.statement/test)

(deftest inclusive-line-range-test
  ;; Recognizes exactly one-based inclusive ranges within the source line count.
  (testing "valid inclusive ranges"
    (is (true? (source/inclusive-line-range? 2 1 2))))
  (testing "lower, inverted, and upper boundaries"
    (doseq [[start end] [[0 1] [2 1] [3 4]]]
      (is (false? (source/inclusive-line-range? 2 start end))))))

(deftest evidence-range-revision-resolution-test
  ;; Enforces inclusive source ranges against an actual committed Git revision.
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "architecture-evidence-range-"
                       (make-array java.nio.file.attribute.FileAttribute 0)))]
    (support/run-with-cleanup!
     (fn []
       (spit (java.io.File. root "source.clj") "one\ntwo\nthree\n")
       (support/run-git! root "init" "--quiet")
       (support/run-git! root "add" "source.clj")
       (support/run-git! root "commit" "--quiet" "-m" "fixture")
       (let [revision (string/trim (:out (support/run-git! root
                                                           "rev-parse" "HEAD")))
             entries (fn [start end]
                       [{:id statement-id
                         :evidence [{:path "source.clj" :start start :end end}]}])]
         (testing "a valid inclusive range succeeds"
           (is (nil? (source/require-evidence-ranges-at-revision!
                      (.getPath root) revision (entries 2 3)))))
         (testing "an invalid committed source range fails"
           (is (= (str "Ledger evidence range is invalid at " revision
                       ":source.clj:L3-L4 for " statement-id)
                  (support/exception-message
                   #(source/require-evidence-ranges-at-revision!
                     (.getPath root) revision (entries 3 4))))))
         (testing "an unavailable immutable revision fails"
           (let [unavailable-revision "ffffffffffffffffffffffffffffffffffffffff"]
             (is (string/starts-with?
                  (support/exception-message
                   #(source/require-evidence-ranges-at-revision!
                     (.getPath root) unavailable-revision (entries 1 1)))
                  (str "Ledger evidence is unavailable at " unavailable-revision
                       ":source.clj:")))))
         (testing "a missing path at a valid revision fails"
           (is (string/starts-with?
                (support/exception-message
                 #(source/require-evidence-ranges-at-revision!
                   (.getPath root) revision
                   [{:id statement-id
                     :evidence [{:path "missing.clj" :start 1 :end 1}]}]))
                (str "Ledger evidence is unavailable at " revision
                     ":missing.clj:"))))))
     [#(support/delete-tree! (.toPath root))])))

(def canonical-transaction-id "01234567-89ab-7def-8123-456789abcdef")

(defn with-temp-directory
  ([prefix f]
   (with-temp-directory prefix f support/delete-tree!))
  ([prefix f delete!]
   (let [root (java.nio.file.Files/createTempDirectory
               prefix
               (make-array java.nio.file.attribute.FileAttribute 0))]
     (support/run-with-cleanup! #(f root) [#(delete! root)]))))

(deftest temp-directory-cleanup-failure-reporting-test
  ;; Preserves body failures while retaining cleanup diagnostics.
  (testing "cleanup-only failures are surfaced"
    (let [cleanup-error (ex-info "cleanup failed" {})
          thrown (support/capture-exception
                  #(with-temp-directory
                     "architecture-cleanup-only-"
                     identity
                     (fn [root]
                       (support/delete-tree! root)
                       (throw cleanup-error))))]
      (is (identical? cleanup-error thrown))))
  (testing "cleanup failures are attached to primary failures"
    (let [primary-error (ex-info "body failed" {})
          cleanup-error (ex-info "cleanup failed" {})
          thrown (support/capture-exception
                  #(with-temp-directory
                     "architecture-primary-cleanup-"
                     (fn [_root]
                       (throw primary-error))
                     (fn [root]
                       (support/delete-tree! root)
                       (throw cleanup-error))))]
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
            (let [destination (source/copy-canonical-tree! source-root project-root)]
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
              (let [thrown (support/capture-exception
                            #(source/copy-canonical-tree! source-root project-root))]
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
        (is (nil? (source/require-canonical-source-tree! root))))))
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
                     (support/exception-message
                      #(source/require-canonical-source-tree! linked-root))))))))))
  (testing "a missing manifest fails"
    (with-canonical-source-tree
      (fn [root]
        (java.nio.file.Files/delete (.resolve root "project-model.edn"))
        (is (= "The canonical project model must contain project-model.edn."
               (support/exception-message
                #(source/require-canonical-source-tree! root)))))))
  (testing "a missing transactions directory fails"
    (with-canonical-source-tree
      (fn [root]
        (support/delete-tree! (.resolve root "transactions"))
        (is (= "The canonical project model must contain a transactions directory."
               (support/exception-message
                #(source/require-canonical-source-tree! root)))))))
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
                     (support/exception-message
                      #(source/require-canonical-source-tree! root))))))))))
  (testing "a symbolic-link transactions directory fails"
    (with-canonical-source-tree
      (fn [root]
        (with-temp-directory
          "architecture-transactions-link-target-"
          (fn [target-root]
            (let [transactions (.resolve root "transactions")
                  target (.resolve target-root "transactions")]
              (support/delete-tree! transactions)
              (java.nio.file.Files/createDirectory
               target (make-array java.nio.file.attribute.FileAttribute 0))
              (java.nio.file.Files/createSymbolicLink
               transactions target
               (make-array java.nio.file.attribute.FileAttribute 0))
              (is (= "The canonical project model must contain a transactions directory."
                     (support/exception-message
                      #(source/require-canonical-source-tree! root))))))))))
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
                     (support/exception-message
                      #(source/require-canonical-source-tree! root))))))))))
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
                 (support/exception-message
                  #(source/require-canonical-source-tree! root))))))))
  (testing "generated projection state fails"
    (with-canonical-source-tree
      (fn [root]
        (java.nio.file.Files/createDirectory
         (.resolve root "generated")
         (make-array java.nio.file.attribute.FileAttribute 0))
        (is (= "Non-canonical project-model artifact: generated"
               (support/exception-message
                #(source/require-canonical-source-tree! root)))))))
  (testing "other non-canonical artifacts fail"
    (with-canonical-source-tree
      (fn [root]
        (spit (.toFile (.resolve root "notes.edn")) "{}")
        (is (= "Non-canonical project-model artifact: notes.edn"
               (support/exception-message
                #(source/require-canonical-source-tree! root))))))))
