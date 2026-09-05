(ns psi.architecture-model-test-support
  (:require [psi.architecture-model-lifecycle :as lifecycle]))

(def run-with-cleanup!
  "Test-facing alias for the shared architecture-model lifecycle contract."
  lifecycle/run-with-cleanup!)
