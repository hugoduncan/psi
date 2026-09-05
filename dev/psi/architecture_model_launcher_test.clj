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

(defn run-launcher-cli-in [root environment & arguments]
  (apply shell/sh
         (concat ["bb" "dev/run-architecture-model.clj"]
                 arguments
                 [:dir (str root)
                  :env environment])))

(defn run-launcher-cli [environment & arguments]
  (apply run-launcher-cli-in
         (System/getProperty "user.dir") environment arguments))

(deftest launcher-command-test
  ;; Defines operation routing as pure command data before process execution.
  (let [coordinate {'org.hugoduncan/metara
                    {:git/url "file:///metara/"
                     :git/sha launcher/metara-sha
                     :deps/root "projects/model-platform-api"}}
        prefix ["clojure" "-Srepro" "-Sdeps"
                (pr-str {:deps coordinate})]]
    (testing "verify operation"
      (is (= (into prefix
                   ["-M:architecture-model"
                    "dev/verify-architecture-model.clj"])
             (launcher/clojure-command coordinate "verify"))))
    (testing "test operation"
      (is (= (into prefix
                   ["-M:architecture-model:test-paths"
                    "-m"
                    "scry.cli"
                    "--namespace"
                    "psi.architecture-model-launcher-test"
                    "--namespace"
                    "psi.architecture-model-verifier-test"])
             (launcher/clojure-command coordinate "test"))))))

(deftest launcher-cli-contract-test
  ;; Exercises configuration and usage failures through the real public script.
  (let [environment (into {} (System/getenv))]
    (testing "unsupported operation reports usage and exits non-zero"
      (let [{:keys [exit err]} (run-launcher-cli environment "unsupported")]
        (is (pos? exit))
        (is (string/includes?
             err
             "Usage: bb dev/run-architecture-model.clj [verify|test]"))))
    (testing "missing METARA_ROOT reports its diagnostic and exits non-zero"
      (let [{:keys [exit err]} (run-launcher-cli
                                (dissoc environment "METARA_ROOT")
                                "verify")]
        (is (pos? exit))
        (is (string/includes?
             err
             "Set METARA_ROOT to a local Metara Git checkout."))))))

(deftest launcher-verify-smoke-test
  ;; Runs the public verify operation through a real clean pinned checkout.
  (let [source-root (System/getenv "METARA_ROOT")
        checkout-root (java.nio.file.Files/createTempDirectory
                       "architecture-launcher-verify-"
                       (make-array java.nio.file.attribute.FileAttribute 0))]
    (try
      (is (not (string/blank? source-root))
          "METARA_ROOT must identify a checkout containing the pinned commit")
      (run-git! checkout-root "init" "--quiet")
      (run-git! checkout-root "fetch" "--quiet" source-root launcher/metara-sha)
      (run-git! checkout-root "checkout" "--quiet" "--detach" "FETCH_HEAD")
      (let [environment (assoc (into {} (System/getenv))
                               "METARA_ROOT" (str checkout-root))
            {:keys [exit err]} (run-launcher-cli environment "verify")]
        (is (zero? exit)
            (str "Public architecture-model verification failed: " err)))
      (finally
        (delete-tree! checkout-root)))))

(deftest launcher-child-failure-propagation-test
  ;; Propagates the exact status of a distinguishable real Clojure child failure.
  (let [project-root (System/getProperty "user.dir")
        source-root (System/getenv "METARA_ROOT")
        fixture-root (java.nio.file.Files/createTempDirectory
                      "architecture-launcher-child-failure-"
                      (make-array java.nio.file.attribute.FileAttribute 0))
        checkout-root (.resolve fixture-root "project")]
    (try
      (is (not (string/blank? source-root))
          "METARA_ROOT must identify a checkout containing the pinned commit")
      (run-git! project-root "worktree" "add" "--quiet" "--detach"
                (str checkout-root) "HEAD")
      (let [coordinate (launcher/metara-coordinate-for-root source-root)
            environment (assoc (into {} (System/getenv))
                               "METARA_ROOT" source-root
                               "JAVA_TOOL_OPTIONS"
                               "-Xmx8m -XX:+CrashOnOutOfMemoryError")
            child-result (apply shell/sh
                                (concat
                                 (launcher/clojure-command coordinate "verify")
                                 [:dir (str checkout-root)
                                  :env environment]))
            launcher-result (run-launcher-cli-in
                             checkout-root environment "verify")]
        (is (pos? (:exit child-result))
            "The independently run real child must fail")
        (is (not= 1 (:exit child-result))
            "The real child failure must distinguish propagation from exit 1")
        (is (= (:exit child-result) (:exit launcher-result))
            "The launcher must return the real child's exact exit status"))
      (finally
        (run-git! project-root "worktree" "remove" "--force"
                  (str checkout-root))
        (delete-tree! fixture-root)))))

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
                {:git/url (str (.toUri (.toRealPath
                                        accepted-root
                                        (make-array
                                         java.nio.file.LinkOption 0))))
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
