(ns psi.architecture-model-launcher-test
  (:require [clojure.java.shell :as shell]
            [clojure.string :as string]
            [clojure.test :refer [deftest is testing]]
            [psi.architecture-model-launcher :as launcher]
            [psi.architecture-model-test-support :as support]))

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

(defn with-clean-checkout [f]
  (let [root (java.nio.file.Files/createTempDirectory
              "architecture-launcher-checkout-"
              (make-array java.nio.file.attribute.FileAttribute 0))]
    (support/run-with-cleanup!
     (fn []
       (spit (.toFile (.resolve root "tracked.clj")) "committed\n")
       (run-git! root "init" "--quiet")
       (run-git! root "add" "tracked.clj")
       (run-git! root "commit" "--quiet" "-m" "fixture")
       (f root))
     [#(delete-tree! root)])))

(defn run-launcher-cli [environment & arguments]
  (apply shell/sh
         (concat ["bb" "dev/run-architecture-model.clj"]
                 arguments
                 [:dir (System/getProperty "user.dir")
                  :env environment])))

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
    (testing "fast contract-test operation"
      (is (= (into prefix
                   ["-M:architecture-model:test-paths"
                    "-m"
                    "scry.cli"
                    "--namespace"
                    "psi.architecture-model-launcher-test"
                    "--namespace"
                    "psi.architecture-model-test-support-test"
                    "--namespace"
                    "psi.architecture-model-verifier-test"])
             (launcher/clojure-command coordinate "test"))))
    (testing "slow subprocess-smoke operation"
      (is (= (into prefix
                   ["-M:architecture-model:test-paths"
                    "-m"
                    "scry.cli"
                    "--namespace"
                    "psi.architecture-model-launcher-smoke-test"])
             (launcher/clojure-command coordinate "smoke"))))))

(deftest launcher-cli-contract-test
  ;; Exercises configuration and usage failures through the real public script.
  (let [environment (into {} (System/getenv))]
    (testing "unsupported operation reports usage and exits non-zero"
      (let [{:keys [exit err]} (run-launcher-cli environment "unsupported")]
        (is (pos? exit))
        (is (string/includes?
             err
             "Usage: bb dev/run-architecture-model.clj [verify|test|smoke]"))))
    (testing "missing METARA_ROOT reports its diagnostic and exits non-zero"
      (let [{:keys [exit err]} (run-launcher-cli
                                (dissoc environment "METARA_ROOT")
                                "verify")]
        (is (pos? exit))
        (is (string/includes?
             err
             "Set METARA_ROOT to a local Metara Git checkout."))))))

(deftest checkout-status-reporting-test
  ;; Gives every checkout-status partition an independent committed repository.
  (testing "clean checkout"
    (with-clean-checkout
      (fn [root]
        (is (= {:tracked [] :untracked []}
               (launcher/inspect-checkout! (str root)))))))
  (testing "untracked-only checkout is reported but allowed"
    (with-clean-checkout
      (fn [root]
        (spit (.toFile (.resolve root "untracked.clj")) "not pinned\n")
        (let [writer (java.io.StringWriter.)
              status (binding [*err* writer]
                       (launcher/inspect-checkout! (str root)))
              output (str writer)]
          (is (= {:tracked [] :untracked ["?? untracked.clj"]} status))
          (is (string/includes? output
                                "METARA_ROOT has untracked files excluded from the pinned dependency:"))
          (is (string/includes? output "?? untracked.clj"))))))
  (testing "unstaged tracked changes are blocked"
    (with-clean-checkout
      (fn [root]
        (spit (.toFile (.resolve root "tracked.clj")) "changed\n")
        (is (= "METARA_ROOT has staged or unstaged tracked changes."
               (exception-message #(launcher/inspect-checkout! (str root))))))))
  (testing "staged tracked changes are blocked"
    (with-clean-checkout
      (fn [root]
        (spit (.toFile (.resolve root "tracked.clj")) "changed\n")
        (run-git! root "add" "tracked.clj")
        (is (= "METARA_ROOT has staged or unstaged tracked changes."
               (exception-message #(launcher/inspect-checkout! (str root)))))))))
