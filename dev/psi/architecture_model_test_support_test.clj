(ns psi.architecture-model-test-support-test
  (:require [clojure.test :refer [deftest is testing]]
            [psi.architecture-model-test-support :as support]))

(deftest cleanup-failure-reporting-test
  ;; Reports cleanup-only failures and retains cleanup diagnostics on primary failures.
  (testing "cleanup failure is surfaced when the body succeeds"
    (let [cleanup-error (ex-info "cleanup failed" {})
          cleanup (fn [] (throw cleanup-error))
          thrown (support/capture-exception
                  #(support/run-with-cleanup! (constantly :complete)
                                              [cleanup]))]
      (is (identical? cleanup-error thrown))))
  (testing "cleanup failure is attached to an existing primary failure"
    (let [primary-error (ex-info "body failed" {})
          cleanup-error (ex-info "cleanup failed" {})
          body (fn [] (throw primary-error))
          cleanup (fn [] (throw cleanup-error))
          thrown (support/capture-exception
                  #(support/run-with-cleanup! body [cleanup]))]
      (is (identical? primary-error thrown))
      (is (= [cleanup-error]
             (vec (.getSuppressed ^Throwable thrown))))))
  (testing "all cleanups run and later failures attach to the first cleanup failure"
    (let [attempts (atom [])
          first-error (ex-info "first cleanup failed" {})
          later-error (ex-info "later cleanup failed" {})
          cleanups [(fn []
                      (swap! attempts conj :first)
                      (throw first-error))
                    (fn [] (swap! attempts conj :second))
                    (fn []
                      (swap! attempts conj :third)
                      (throw later-error))]
          thrown (support/capture-exception
                  #(support/run-with-cleanup! (constantly :complete) cleanups))]
      (is (= [:first :second :third] @attempts))
      (is (identical? first-error thrown))
      (is (= [later-error]
             (vec (.getSuppressed ^Throwable thrown))))))
  (testing "a cleanup rethrowing the primary failure does not stop later cleanup"
    (let [attempts (atom [])
          primary-error (ex-info "body and cleanup failed" {})
          body (fn [] (throw primary-error))
          cleanups [(fn []
                      (swap! attempts conj :same-error)
                      (throw primary-error))
                    (fn [] (swap! attempts conj :later))]
          thrown (support/capture-exception
                  #(support/run-with-cleanup! body cleanups))]
      (is (= [:same-error :later] @attempts))
      (is (identical? primary-error thrown))
      (is (empty? (.getSuppressed ^Throwable thrown))))))
