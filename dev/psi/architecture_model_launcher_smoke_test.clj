(ns psi.architecture-model-launcher-smoke-test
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

(defn require-metara-root!
  "Returns the configured Metara checkout or fails before Git fixture setup."
  []
  (let [root (System/getenv "METARA_ROOT")]
    (when (string/blank? root)
      (throw (ex-info
              "Architecture-model smoke tests require a non-blank METARA_ROOT."
              {})))
    root))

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

(defn exception-message [f]
  (try
    (f)
    nil
    (catch clojure.lang.ExceptionInfo error
      (.getMessage error))))

(defn- run-with-cleanup! [body cleanups]
  (let [result (volatile! nil)
        primary-error (volatile! nil)]
    (try
      (vreset! result (body))
      (catch Throwable error
        (vreset! primary-error error)))
    (doseq [cleanup cleanups]
      (try
        (cleanup)
        (catch Throwable cleanup-error
          (if-let [error @primary-error]
            (.addSuppressed ^Throwable error cleanup-error)
            (vreset! primary-error cleanup-error)))))
    (if-let [error @primary-error]
      (throw error)
      @result)))

(deftest cleanup-failure-reporting-test
  ;; Reports cleanup-only failures and retains cleanup diagnostics on primary failures.
  (testing "cleanup failure is surfaced when the body succeeds"
    (let [cleanup-error (ex-info "cleanup failed" {})
          thrown (try
                   (run-with-cleanup! (constantly :complete)
                                      [#(throw cleanup-error)])
                   nil
                   (catch Throwable error
                     error))]
      (is (identical? cleanup-error thrown))))
  (testing "cleanup failure is attached to an existing primary failure"
    (let [primary-error (ex-info "body failed" {})
          cleanup-error (ex-info "cleanup failed" {})
          thrown (try
                   (run-with-cleanup! #(throw primary-error)
                                      [#(throw cleanup-error)])
                   nil
                   (catch Throwable error
                     error))]
      (is (identical? primary-error thrown))
      (is (= [cleanup-error]
             (vec (.getSuppressed ^Throwable thrown))))))
  (testing "all cleanups run and later failures attach to the first cleanup failure"
    (let [attempts (atom [])
          first-error (ex-info "first cleanup failed" {})
          later-error (ex-info "later cleanup failed" {})
          thrown (try
                   (run-with-cleanup!
                    (constantly :complete)
                    [#(do (swap! attempts conj :first)
                          (throw first-error))
                     #(swap! attempts conj :second)
                     #(do (swap! attempts conj :third)
                          (throw later-error))])
                   nil
                   (catch Throwable error
                     error))]
      (is (= [:first :second :third] @attempts))
      (is (identical? first-error thrown))
      (is (= [later-error]
             (vec (.getSuppressed ^Throwable thrown)))))))

(deftest pinned-coordinate-test
  ;; Requires the immutable commit and emits its exact portable tools.deps coordinate.
  (let [source-root (require-metara-root!)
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

(deftest launcher-verify-smoke-test
  ;; Runs the public verify operation through a real clean pinned checkout.
  (let [source-root (require-metara-root!)
        checkout-root (java.nio.file.Files/createTempDirectory
                       "architecture-launcher-verify-"
                       (make-array java.nio.file.attribute.FileAttribute 0))]
    (try
      (run-git! checkout-root "init" "--quiet")
      (run-git! checkout-root "fetch" "--quiet" source-root launcher/metara-sha)
      (run-git! checkout-root "checkout" "--quiet" "--detach" "FETCH_HEAD")
      (let [environment (assoc (into {} (System/getenv))
                               "METARA_ROOT" (str checkout-root))
            {:keys [exit err]} (run-launcher-cli-in
                                (System/getProperty "user.dir")
                                environment "verify")]
        (is (zero? exit)
            (str "Public architecture-model verification failed: " err)))
      (finally
        (delete-tree! checkout-root)))))

(deftest launcher-child-failure-propagation-test
  ;; Propagates the exact status of a distinguishable real Clojure child failure.
  (let [project-root (System/getProperty "user.dir")
        source-root (require-metara-root!)
        fixture-root (java.nio.file.Files/createTempDirectory
                      "architecture-launcher-child-failure-"
                      (make-array java.nio.file.attribute.FileAttribute 0))
        checkout-root (.resolve fixture-root "project")
        worktree-created? (atom false)]
    (run-with-cleanup!
     (fn []
       (run-git! project-root "worktree" "add" "--quiet" "--detach"
                 (str checkout-root) "HEAD")
       (reset! worktree-created? true)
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
             "The launcher must return the real child's exact exit status")))
     [#(when @worktree-created?
         (run-git! project-root "worktree" "remove" "--force"
                   (str checkout-root)))
      #(delete-tree! fixture-root)])))
