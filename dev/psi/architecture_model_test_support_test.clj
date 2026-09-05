(ns psi.architecture-model-test-support-test
  (:require [clojure.test :refer [deftest is testing]]
            [psi.architecture-model-test-support :as support]))

(deftest cleanup-failure-reporting-test
  ;; Reports cleanup-only failures and retains cleanup diagnostics on primary failures.
  (testing "cleanup failure is surfaced when the body succeeds"
    (let [cleanup-error (ex-info "cleanup failed" {})
          thrown (try
                   (support/run-with-cleanup! (constantly :complete)
                                              [#(throw cleanup-error)])
                   nil
                   (catch Throwable error
                     error))]
      (is (identical? cleanup-error thrown))))
  (testing "cleanup failure is attached to an existing primary failure"
    (let [primary-error (ex-info "body failed" {})
          cleanup-error (ex-info "cleanup failed" {})
          thrown (try
                   (support/run-with-cleanup! #(throw primary-error)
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
                   (support/run-with-cleanup!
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
