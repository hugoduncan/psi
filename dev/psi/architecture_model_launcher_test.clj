(ns psi.architecture-model-launcher-test
  (:require [clojure.java.shell :as shell]
            [clojure.string :as string]
            [clojure.test :refer [deftest is testing]]
            [psi.architecture-model-launcher :as launcher]))

(defn run-git!
  "Runs a Git fixture command with isolated policy."
  [root & arguments]
  (let [{:keys [exit out err] :as result}
        (apply shell/sh
               (concat ["git"
                        "-c" "commit.gpgsign=false"
                        "-c" "core.hooksPath=disabled-hooks"
                        "-c" "user.email=test@example.com"
                        "-c" "user.name=Test"]
                       arguments
                       [:dir (str root)]))]
    (when-not (zero? exit)
      (throw (ex-info (str "Git fixture setup failed: " err out)
                      {:arguments arguments :exit exit})))
    result))

(defn exception-message [f]
  (try
    (f)
    nil
    (catch clojure.lang.ExceptionInfo error
      (.getMessage error))))

(defn delete-tree! [root]
  (when (java.nio.file.Files/exists
         root (make-array java.nio.file.LinkOption 0))
    (with-open [paths (java.nio.file.Files/walk
                       root (make-array java.nio.file.FileVisitOption 0))]
      (run! java.nio.file.Files/deleteIfExists
            (sort-by #(.getNameCount ^java.nio.file.Path %) >
                     (iterator-seq (.iterator paths)))))))

(deftest pinned-coordinate-test
  ;; Requires the immutable commit and emits its exact portable tools.deps coordinate.
  (let [source-root (System/getenv "METARA_ROOT")
        missing-root (java.nio.file.Files/createTempDirectory
                      "architecture-launcher-missing-commit-"
                      (make-array java.nio.file.attribute.FileAttribute 0))
        accepted-root (java.nio.file.Files/createTempDirectory
                       "architecture-launcher-pinned-commit-"
                       (make-array java.nio.file.attribute.FileAttribute 0))]
    (try
      (run-git! missing-root "init" "--quiet")
      (spit (.toFile (.resolve missing-root "README.md")) "fixture\n")
      (run-git! missing-root "add" "README.md")
      (run-git! missing-root "commit" "--quiet" "-m" "unpinned fixture")
      (testing "clean checkout without the pinned commit is rejected"
        (is (string/starts-with?
             (exception-message
              #(launcher/metara-coordinate-for-root (str missing-root)))
             "Metara checkout inspection failed:")))
      (testing "accepted checkout produces the exact pinned portable coordinate"
        (is (not (string/blank? source-root))
            "METARA_ROOT must identify the source checkout used by the launcher")
        (run-git! accepted-root "init" "--quiet")
        (run-git! accepted-root "fetch" "--quiet" source-root launcher/metara-sha)
        (run-git! accepted-root "checkout" "--quiet" "--detach" "FETCH_HEAD")
        (is (= {'org.hugoduncan/metara
                {:git/url (str (.toURI ^java.io.File
                                (.getCanonicalFile
                                 (.toFile accepted-root))))
                 :git/sha launcher/metara-sha
                 :deps/root "projects/model-platform-api"}}
               (launcher/metara-coordinate-for-root (str accepted-root)))))
      (finally
        (delete-tree! missing-root)
        (delete-tree! accepted-root)))))

(deftest checkout-status-reporting-test
  ;; Allows clean and untracked-only checkouts while blocking tracked changes.
  (let [root (java.nio.file.Files/createTempDirectory
              "architecture-launcher-checkout-"
              (make-array java.nio.file.attribute.FileAttribute 0))]
    (try
      (spit (.toFile (.resolve root "tracked.clj")) "committed\n")
      (run-git! root "init" "--quiet")
      (run-git! root "add" "tracked.clj")
      (run-git! root "commit" "--quiet" "-m" "fixture")
      (testing "clean checkout"
        (is (= {:tracked [] :untracked []}
               (launcher/inspect-checkout! (str root)))))
      (testing "untracked-only checkout is reported but allowed"
        (spit (.toFile (.resolve root "untracked.clj")) "not pinned\n")
        (let [writer (java.io.StringWriter.)
              status (binding [*err* writer]
                       (launcher/inspect-checkout! (str root)))
              output (str writer)]
          (is (= {:tracked [] :untracked ["?? untracked.clj"]} status))
          (is (string/includes? output
                                "METARA_ROOT has untracked files excluded from the pinned dependency:"))
          (is (string/includes? output "?? untracked.clj"))))
      (testing "unstaged and staged tracked changes are blocked"
        (java.nio.file.Files/delete (.resolve root "untracked.clj"))
        (spit (.toFile (.resolve root "tracked.clj")) "changed\n")
        (is (= "METARA_ROOT has staged or unstaged tracked changes."
               (exception-message #(launcher/inspect-checkout! (str root)))))
        (run-git! root "add" "tracked.clj")
        (is (= "METARA_ROOT has staged or unstaged tracked changes."
               (exception-message #(launcher/inspect-checkout! (str root))))))
      (finally
        (delete-tree! root)))))
