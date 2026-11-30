(ns extensions.context-manager-test
  (:require
   [clojure.string :as str]
   [clojure.test :refer [deftest is testing use-fixtures]]
   [extensions.context-manager :as context-manager]
   [extensions.context-manager-test-support
    :refer [await-untracked base-tp fake-run-api stub]]
   [psi.extension-test-helpers.nullable-api :as nullable]))

(use-fixtures :each (fn [f]
                      (reset! context-manager/initialized? nil)
                      (reset! context-manager/helper-session-ids #{})
                      (reset! context-manager/entity-resolution-helper-session-ids #{})
                      (f)))

(defn- setup-api
  "Helper to create a nullable API and initialize the extension."
  []
  (let [{:keys [api state]} (nullable/create-nullable-extension-api
                             {:path "/test/context_manager.clj"})]
    (context-manager/init api)
    {:api api :state state}))

(deftest init-registers-turn-finished-handler-test
  (testing "init registers a session_turn_finished handler"
    (let [{:keys [state]} (setup-api)]
      (is (= 1 (count (get-in @state [:handlers "session_turn_finished"]))))
      (is (contains? (:turn-augmenters @state) "project-context")))))

(deftest turn-finished-handler-fires-and-logs-test
  (testing "handler fires on synthetic session_turn_finished event and logs session-id and turn-id"
    ;; (task 239) the handler also spawns a fire-and-forget friction-analysis
    ;; future that logs its own async diagnostic line via the same api/log;
    ;; assertions below check *membership* rather than the exact last log
    ;; line so they are not racy against that concurrent future.
    (let [{:keys [state]} (setup-api)
          handler (first (get-in @state [:handlers "session_turn_finished"]))]
      (testing "nominal case"
        (is (nil? (handler {:session-id "s1" :turn-id "t1"}))
            "handler must return nil as per design requirement")
        (is (some #{"context-manager: session_turn_finished session-id=s1 turn-id=t1"}
                  (:log-lines @state))
            "log output must match exact project standard prefix and format"))
      (testing "payload is an empty map"
        (is (nil? (handler {}))
            "handler returns nil")
        (is (some #{"context-manager: session_turn_finished session-id=nil turn-id=nil"}
                  (:log-lines @state))))
      (testing "payload is nil"
        (is (nil? (handler nil))
            "handler must return nil and not throw when payload is nil")
        (is (some #{"context-manager: session_turn_finished session-id=nil turn-id=nil"}
                  (:log-lines @state))))
      (testing "payload is not a map"
        (is (nil? (handler "not-a-map"))
            "handler must return nil and not throw when payload is not a map")
        (is (some #{"context-manager: session_turn_finished session-id=nil turn-id=nil"}
                  (:log-lines @state)))))))

(deftest init-reload-safety-test
  (testing "calling init twice does not register duplicate handlers"
    (let [{:keys [api state]} (nullable/create-nullable-extension-api
                               {:path "/test/context_manager.clj"})]
      (context-manager/init api)
      (context-manager/init api)
      (is (= 1 (count (get-in @state [:handlers "session_turn_finished"])))
          "init is idempotent: calling twice still registers only one handler"))))

(deftest init-registers-no-commands-tools-operations-or-prompts-test
  (testing "init registers no commands, tools, operations, or prompt contributions"
    (let [{:keys [api state]} (setup-api)]
      (is (empty? (:commands @state)) "no commands registered")
      (is (empty? (:tools @state)) "no tools registered")
      ;; Operations are not separately trackable in the nullable API — they
      ;; are dispatched through the same handler mechanism as other mutations,
      ;; so there is no :operations key on the nullable state map.
      ;; Prompt contributions live in :root-state, not directly on the state map;
      ;; use :list-prompt-contributions on the API to query them.
      (is (empty? ((:list-prompt-contributions api))) "no prompt contributions registered")
      (is (= ["entity-resolution" "project-context"] (-> @state :turn-augmenters keys sort vec))
          "both turn augmenters are registered"))))

(deftest handler-handles-missing-payload-keys-test
  (testing "handler logs gracefully when :session-id or :turn-id are missing"
    (let [{:keys [state]} (setup-api)
          handler         (first (get-in @state [:handlers "session_turn_finished"]))]
      (testing "missing only :turn-id"
        (is (nil? (handler {:session-id "s2"}))
            "handler returns nil")
        (is (some #{"context-manager: session_turn_finished session-id=s2 turn-id=nil"}
                  (:log-lines @state))))
      (testing "missing only :session-id"
        (is (nil? (handler {:turn-id "t2"}))
            "handler returns nil")
        (is (some #{"context-manager: session_turn_finished session-id=nil turn-id=t2"}
                  (:log-lines @state)))))))

(deftest init-robustness-test
  (testing "init handles non-standard api gracefully"
    (testing "missing :on key"
      (is (nil? (context-manager/init {:log (fn [_] nil)}))
          "should return nil and not throw NPE when :on is missing")
      (reset! context-manager/initialized? nil))
    (testing "api is nil"
      (is (nil? (context-manager/init nil))
          "should return nil and not throw NPE when api is nil"))
    (testing "api is not a map"
      (is (nil? (context-manager/init "not-a-map"))
          "should return nil and not throw NPE when api is not a map"))))

(deftest init-recovery-after-missing-on-key-test
  (testing "init recovers after a failed call due to missing :on key"
    (let [{:keys [api state]} (nullable/create-nullable-extension-api {:path "/test/context_manager.clj"})]
      (is (nil? (context-manager/init {:log (fn [_] nil)})) "first call fails")
      (is (true? (context-manager/init api)) "subsequent call with valid API succeeds")
      (is (= 1 (count (get-in @state [:handlers "session_turn_finished"]))))
      (reset! context-manager/initialized? nil))))

(deftest handler-works-without-log-key-test
  (testing "handler works correctly when :log is missing from API"
    (let [{:keys [api state]} (nullable/create-nullable-extension-api {:path "/test/context_manager.clj"})]
      (reset! context-manager/initialized? nil)
      (context-manager/init (dissoc api :log))
      (let [handler (first (get-in @state [:handlers "session_turn_finished"]))]
        (is (nil? (handler {:session-id "s1" :turn-id "t1"}))
            "handler should return nil and not throw NPE when log-fn is missing")
        (is (empty? (:log-lines @state))
            "handler should not log anything when :log is missing from API")))))

(deftest init-return-value-test
  (testing "init returns true on successful first-time initialization"
    (let [{:keys [api]} (nullable/create-nullable-extension-api {:path "/test/context_manager.clj"})]
      (is (true? (context-manager/init api))
          "init should return true on successful first-time initialization"))
    (testing "init returns nil on second call after successful initialization"
      (let [{:keys [api]} (nullable/create-nullable-extension-api {:path "/test/context_manager.clj"})]
        (context-manager/init api)
        (is (nil? (context-manager/init api))
            "init should return nil on subsequent calls after successful initialization")))))

(deftest init-registration-contract-test
  (testing "init registration contract"
    ;; Use a spy on :on to verify call arguments explicitly,
    ;; rather than inspecting the resulting state map.
    (let [call-args (atom nil)
          spy-on    (fn [event-name handler-fn]
                      (reset! call-args {:event-name event-name
                                         :handler-fn handler-fn})
                      handler-fn)
          base-api  (nullable/create-nullable-extension-api
                     {:path "/test/context_manager.clj"})]
      (reset! context-manager/initialized? nil)
      (context-manager/init (assoc (:api base-api) :on spy-on))
      (testing "registered with correct event name"
        (is (= "session_turn_finished" (:event-name @call-args))
            "(:on api) must be called with event name session_turn_finished"))
      (testing "handler is a function"
        (is (fn? (:handler-fn @call-args))
            "registered handler must be a function to be compatible with dispatch pipeline")))))

(deftest handler-purity-test
  (testing "handler does not mutate external state"
    (let [{:keys [state]} (setup-api)
          handler         (first (get-in @state [:handlers "session_turn_finished"]))
          before-state    @state]
      (handler {:session-id "s1" :turn-id "t1"})
      (is (= (dissoc before-state :log-lines) (dissoc @state :log-lines))
          "handler must not mutate the API state map; it should only use the provided log-fn"))))

(deftest handler-log-fn-throws-test
  (testing "handler does not throw when log-fn itself throws an exception"
    (let [throwing-log (fn [_] (throw (ex-info "deliberate" {})))
          {:keys [api state]} (nullable/create-nullable-extension-api
                               {:path "/test/context_manager.clj"})
          api-with-throwing-log (assoc api :log throwing-log)]
      (reset! context-manager/initialized? nil)
      (context-manager/init api-with-throwing-log)
      (let [handler (first (get-in @state [:handlers "session_turn_finished"]))]
        (is (nil? (handler {:session-id "s1" :turn-id "t1"}))
            "handler must return nil and not throw when log-fn throws")
        (is (empty? (:log-lines @state))
            "no log output produced when log-fn always throws")))))

(deftest handler-log-fn-throws-logs-error-test
  (testing "handler logs error message when log-fn throws during normal logging"
    (let [call-count (atom 0)
          {:keys [api state]} (nullable/create-nullable-extension-api
                               {:path "/test/context_manager.clj"})
          real-log (:log api)
          flaky-log  (fn [text]
                       (swap! call-count inc)
                       (if (= @call-count 1)
                         (throw (ex-info "first call fails" {}))
                         (real-log text)))
          api-with-flaky-log (assoc api :log flaky-log)]
      (reset! context-manager/initialized? nil)
      (context-manager/init api-with-flaky-log)
      (let [handler (first (get-in @state [:handlers "session_turn_finished"]))]
        (is (nil? (handler {:session-id "s1" :turn-id "t1"}))
            "handler must return nil and not throw")
        (is (some #{"context-manager: handler error: first call fails"}
                  (:log-lines @state))
            "error message with exact prefix and exception message is logged")))))

(deftest handler-log-fn-returns-non-nil-test
  (testing "handler returns nil even when log-fn returns a non-nil value"
    (let [returning-log (fn [text] (str "not-nil-" text))
          {:keys [api state]} (nullable/create-nullable-extension-api
                               {:path "/test/context_manager.clj"})
          api-with-returning-log (assoc api :log returning-log)]
      (reset! context-manager/initialized? nil)
      (context-manager/init api-with-returning-log)
      (let [handler (first (get-in @state [:handlers "session_turn_finished"]))]
        (is (nil? (handler {:session-id "s1" :turn-id "t1"}))
            "handler must return nil regardless of what log-fn returns")))))

(deftest project-context-augmentation-test
  (testing "returns working-directory append-context-block"
    (is (= {:turn-augmentation/status :success
            :turn-augmentation/operations
            [{:op :append-context-block
              :id "project-context"
              :title "Project context"
              :content "Working directory: /repo"}]
            :turn-augmentation/child-session-ids []}
           (context-manager/project-context-augmentation
            {:turn-augmentation/session-id "s1"
             :turn-augmentation/effective-cwd "/repo"}))))

  (testing "returns no-op when effective cwd is absent"
    (is (= {:turn-augmentation/status :no-op
            :turn-augmentation/operations []
            :turn-augmentation/child-session-ids []
            :turn-augmentation/diagnostic "no effective cwd"}
           (context-manager/project-context-augmentation
            {:turn-augmentation/session-id "s1"
             :turn-augmentation/effective-cwd ""}))))

  (testing "returns no-op for tracked helper sessions to avoid recursion"
    (swap! context-manager/helper-session-ids conj "helper-1")
    (is (= {:turn-augmentation/status :no-op
            :turn-augmentation/operations []
            :turn-augmentation/child-session-ids []}
           (context-manager/project-context-augmentation
            {:turn-augmentation/session-id "helper-1"
             :turn-augmentation/effective-cwd "/repo"})))))

(deftest init-registers-turn-augmenter-test
  (testing "init registers project-context with the dedicated augmentation API"
    (let [{:keys [state]} (setup-api)
          registration (get-in @state [:turn-augmenters "project-context"])]
      (is (= "project-context" (:augmenter-id registration)))
      (is (fn? (:handler registration)))
      (is (= :success
             (:turn-augmentation/status
              ((:handler registration)
               {:turn-augmentation/session-id "s"
                :turn-augmentation/effective-cwd "/repo"})))))))

;; ---------------------------------------------------------------------------
;; Entity-resolution augmenter (task 238)
;; ---------------------------------------------------------------------------

;; --- pure: prompt / parse / render ---------------------------------------

(deftest parse-mapping-lines-test
  (testing "accepts well-formed lines, discards everything else"
    (let [raw (str "Here are the mappings I found:\n"
                   "the resolver → components/pathom/resolver.clj (exact path; high)\n"
                   "some malformed line without arrow\n"
                   "that task → munera/open/238-x/ (git ls-files; medium)\n"
                   "Should I proceed? (question)\n")
          parsed (context-manager/parse-mapping-lines raw)]
      (is (= 2 (count parsed)))
      (is (= {:surface "the resolver"
              :canonical "components/pathom/resolver.clj"
              :evidence "exact path"
              :confidence "high"}
             (first parsed)))
      (is (= "that task" (:surface (second parsed))))))

  (testing "supports ascii arrow"
    (is (= 1 (count (context-manager/parse-mapping-lines
                     "foo -> bar (ev; conf)")))))

  (testing "canonical containing parentheses does not leak into evidence"
    (is (= [{:surface "the fn"
             :canonical "foo/bar (arity 2)"
             :evidence "exact path"
             :confidence "high"}]
           (context-manager/parse-mapping-lines
            "the fn → foo/bar (arity 2) (exact path; high)"))))

  (testing "evidence containing a semicolon is preserved (splits at last ;)"
    (is (= [{:surface "the term"
             :canonical "foo"
             :evidence "git grep; 3 hits"
             :confidence "medium"}]
           (context-manager/parse-mapping-lines
            "the term → foo (git grep; 3 hits; medium)"))))

  (testing "nested parens in evidence split at last ;, not leaking across boundary"
    (is (= [{:surface "the fn"
             :canonical "foo (bar)"
             :evidence "baz (qux)"
             :confidence "high"}]
           (context-manager/parse-mapping-lines
            "the fn → foo (bar) (baz (qux); high)"))))

  (testing "empty canonical is rejected, not emitted as a confident mapping"
    (is (= [] (context-manager/parse-mapping-lines "a →  (e; c)"))))

  (testing "incidental code-shaped line with unbalanced parens is rejected"
    (is (= [] (context-manager/parse-mapping-lines
               "(fn [x] -> (foo x)) (call; note)"))))

  (testing "arrow-bearing line lacking the required confidence token (no ;) is rejected"
    ;; Resolved decision 6: confidence is a *required* field of the line
    ;; format. A mapping-shaped line whose trailing (...) group carries no
    ;; `;` has no confidence token and must be dropped — isolating the
    ;; confidence-required reject boundary from the no-arrow / empty-field
    ;; rejects above.
    (is (= [] (context-manager/parse-mapping-lines
               "the fn → foo/bar (exact path)"))))

  (testing "leading list marker is stripped from surface (markdown-list model output)"
    ;; A local model told to "emit one line per confident mapping" routinely
    ;; emits a markdown list. The marker is list formatting, not part of the
    ;; referring expression, so it must not leak into :surface (which is
    ;; re-rendered verbatim into the parent-visible block).
    (is (= [{:surface "the resolver"
             :canonical "foo/bar.clj"
             :evidence "exact path"
             :confidence "high"}]
           (context-manager/parse-mapping-lines
            "- the resolver → foo/bar.clj (exact path; high)"))
        "unordered `- ` marker stripped")
    (is (= "the resolver"
           (:surface (first (context-manager/parse-mapping-lines
                             "1. the resolver → foo (exact; high)"))))
        "ordered `N. ` marker stripped")
    (is (= "the resolver"
           (:surface (first (context-manager/parse-mapping-lines
                             "2) the resolver → foo (exact; high)"))))
        "ordered `N) ` marker stripped")
    (is (= "the resolver"
           (:surface (first (context-manager/parse-mapping-lines
                             "* the resolver → foo (exact; high)"))))
        "unordered `* ` marker stripped"))

  (testing "zero well-formed lines yields empty vector"
    (is (= [] (context-manager/parse-mapping-lines "no lines here at all")))
    (is (= [] (context-manager/parse-mapping-lines nil)))))

(deftest build-entity-resolution-prompt-test
  (testing "prompt embeds method, safety, contract, user text, and history"
    (let [{:keys [system-prompt user-prompt]}
          (context-manager/build-entity-resolution-prompt
           (assoc base-tp
                  :turn-augmentation/history
                  ;; real 237 projection shape: {:message-count :tail [{:role :snippet ...}]}
                  {:message-count 3
                   :tail [{:index 0 :role "user" :snippet "look at the pathom resolver"}
                          {:index 1 :role "assistant" :snippet "which one?"}
                          {:index 2 :role "user" :snippet "/help"}]}))]
      (is (re-find #"Identify referring expressions" system-prompt))
      (is (re-find #"evidence gathering only" system-prompt))
      (is (re-find #"surface . canonical \(evidence; confidence\)" system-prompt))
      (testing "design-required capability-gap disclosure (Resolved decision 6)"
        (is (re-find #"cannot query the Psi runtime/session graph" system-prompt)
            "helper is told it cannot query the runtime/session graph")
        (is (re-find #"sessions are not a resolvable entity type" system-prompt)
            "sessions are explicitly not a resolvable entity type"))
      (testing "round-cap prompt instruction (the only representation of the bound)"
        (is (re-find #"at most 8 rounds" system-prompt)
            "system prompt states the max-helper-rounds round cap"))
      (testing "design-required exclusions (Resolved decision 6: Method 1–5 only)"
        ;; Step 6 'Act or ask' and the 'Output Shape' section of the skill are
        ;; deliberately excluded — they instruct interactive clarification /
        ;; reasoning-table framing that conflicts with the non-interactive,
        ;; parse-only contract (and 237's exclusion of interactive pre-turn
        ;; prompts). Pin the negative half so re-embedding the whole skill
        ;; file is caught.
        (is (not (re-find #"(?i)Act or ask" system-prompt))
            "skill step 6 'Act or ask' guidance is excluded")
        (is (not (re-find #"(?i)Output Shape" system-prompt))
            "skill 'Output Shape' section is excluded")
        (is (not (re-find #"(?i)ask a (focused )?clarification question" system-prompt))
            "no instruction to ask a clarification question")
        (is (not (re-find #"(?i)ask for the missing identifier" system-prompt))
            "no instruction to ask for a missing identifier"))
      (is (re-find #"please look at the resolver" user-prompt))
      (is (re-find #"look at the pathom resolver" user-prompt)
          "prior-turn user :snippet line is included for anaphora")
      (is (re-find #"which one\?" user-prompt))
      (testing "assistant-role lines render with an `Assistant:` prefix (anaphora attribution)"
        ;; The assistant's prior turn is exactly what "it"/"that"/"the former"
        ;; resolves against, so its role attribution is a behavioural contract,
        ;; not incidental formatting. Pin the non-`user` arm of history-line so
        ;; a role-collapsing (everything → User:), role-dropping, or mis-casing
        ;; regression fails.
        (is (re-find #"Assistant: which one\?" user-prompt)
            "assistant-role :snippet renders as `Assistant: <snippet>`")
        (let [excerpt (second (re-find #"(?s)Conversation history excerpt:\n\n(.*?)\n\nCurrent user request:"
                                       user-prompt))]
          (is (< (.indexOf ^String excerpt "User: look at the pathom resolver")
                 (.indexOf ^String excerpt "Assistant: which one?"))
              "User and Assistant lines coexist in projection order")))
      (is (not (re-find #"/help" user-prompt))
          "slash-command history lines are dropped")))
  (testing "map-shaped history :tail snippets appear in the user prompt"
    (let [{:keys [user-prompt]}
          (context-manager/build-entity-resolution-prompt
           (assoc base-tp
                  :turn-augmentation/history
                  {:message-count 1
                   :tail [{:index 0 :role "user" :snippet "the former one"}]}))]
      (is (re-find #"User: the former one" user-prompt)
          "map-shaped :tail snippet is rendered as a Role: text line")))
  (testing "a multi-line/multi-space snippet collapses to a single Role: line"
    ;; history-line normalizes each snippet's internal whitespace (\s+ → " ")
    ;; so a snippet with embedded newlines/tabs/runs renders as ONE Role: line,
    ;; never injecting a role-less continuation line into the excerpt (the same
    ;; corrupt-fragment class the line-boundary truncation invariant guards).
    (let [{:keys [user-prompt]}
          (context-manager/build-entity-resolution-prompt
           (assoc base-tp
                  :turn-augmentation/history
                  {:message-count 1
                   :tail [{:index 0 :role "user"
                           :snippet "look at\nthe\t pathom   resolver"}]}))
          excerpt (second (re-find #"(?s)Conversation history excerpt:\n\n(.*?)\n\nCurrent user request:"
                                   user-prompt))]
      (is (= "User: look at the pathom resolver" excerpt)
          "embedded newline/tab/multi-space run collapsed to single spaces on one Role: line")
      (is (= 1 (count (str/split-lines excerpt)))
          "no role-less continuation line — snippet renders as exactly one line")))
  (testing "nil / empty-tail / flat-vector history yields no excerpt"
    (doseq [history [nil
                     {:message-count 0 :tail []}
                     ;; a flat vector is NOT the real projection shape → no :tail → no excerpt
                     [{:role "user" :text "look at the resolver"}]]]
      (let [{:keys [user-prompt]}
            (context-manager/build-entity-resolution-prompt
             (assoc base-tp :turn-augmentation/history history))]
        (is (not (re-find #"Conversation history excerpt" user-prompt))
            (str "no excerpt for history=" (pr-str history)))))))

(deftest build-entity-resolution-prompt-tail-truncation-test
  (testing "an over-long history excerpt is length-bounded and keeps the tail"
    ;; Build a :tail long enough that the rendered excerpt exceeds
    ;; max-history-chars (4000). An OLD-marker in the earliest line must be
    ;; truncated away; a NEW-marker in the most-recent line must survive.
    (let [filler (apply str (repeat 200 "padding words here "))
          tail   (vec
                  (concat
                   [{:index 0 :role "user" :snippet (str "OLDMARKER " filler)}]
                   (for [i (range 1 30)]
                     {:index i :role "user" :snippet filler})
                   [{:index 30 :role "user" :snippet (str filler " NEWMARKER")}]))
          {:keys [user-prompt]}
          (context-manager/build-entity-resolution-prompt
           (assoc base-tp
                  :turn-augmentation/history {:message-count (count tail)
                                              :tail tail}))
          excerpt (second (re-find #"(?s)Conversation history excerpt:\n\n(.*?)\n\nCurrent user request:"
                                   user-prompt))]
      (is (some? excerpt) "an excerpt is present")
      ;; Multi-line case only: with ≥2 lines the char-bound holds because whole
      ;; leading lines are dropped. The single-line-over-limit exception is
      ;; pinned separately by the next test.
      (is (<= (count excerpt) 4000)
          "multi-line excerpt is bounded by max-history-chars")
      (is (re-find #"NEWMARKER" excerpt)
          "most-recent (tail) content is retained")
      (is (not (re-find #"OLDMARKER" excerpt))
          "earliest (head) content is truncated away, not the tail")
      ;; Truncation lands on a line boundary: every surviving line keeps its
      ;; `Role:` prefix — no corrupt, role-less mid-word fragment survives as
      ;; the first excerpt line.
      (is (every? #(re-matches #"[A-Z][a-z]*: .*" %)
                  (str/split-lines excerpt))
          "every surviving excerpt line keeps a `Role:` prefix (line-boundary truncation)"))))

(deftest build-entity-resolution-prompt-single-line-over-limit-test
  (testing "a single most-recent snippet whose rendered line alone exceeds
            max-history-chars is kept whole — a deliberate, documented
            exception to the char-bound (highest-value anaphora line preserved
            intact over the bound rather than mid-cut or emitted empty)"
    ;; One tail entry whose rendered `User: …` line exceeds max-history-chars
    ;; (4000). tail-lines-within seeds kept with (last lines) and only prepends
    ;; while <= limit, so the single over-limit line is returned intact.
    (let [snippet (apply str (repeat 300 "resolver words here "))
          _ (assert (> (count snippet) 4000))
          tail [{:index 0 :role "user" :snippet snippet}]
          {:keys [user-prompt]}
          (context-manager/build-entity-resolution-prompt
           (assoc base-tp
                  :turn-augmentation/history {:message-count 1
                                              :tail tail}))
          excerpt (second (re-find #"(?s)Conversation history excerpt:\n\n(.*?)\n\nCurrent user request:"
                                   user-prompt))]
      (is (some? excerpt) "an excerpt is present (not emitted empty)")
      ;; Deliberate exception to the multi-line <= 4000 bound: the single
      ;; over-limit line is kept whole rather than mid-cut or dropped.
      (is (> (count excerpt) 4000)
          "the single over-limit line is kept whole, exceeding max-history-chars")
      (is (= (str "User: " (str/replace snippet #"\s+$" "")) excerpt)
          "excerpt equals the one intact, whitespace-collapsed `Role:` line")
      (is (= 1 (count (str/split-lines excerpt)))
          "excerpt is exactly one line — no mid-word split, no role-less fragment")
      (is (str/starts-with? excerpt "User: ")
          "the retained line keeps its `Role:` prefix intact"))))

;; --- eligibility pre-filter no-ops ---------------------------------------

(deftest entity-resolution-helper-session-no-op-test
  (testing "tracked helper session yields no-op without creating a helper"
    (swap! context-manager/entity-resolution-helper-session-ids conj "s1")
    (let [calls (atom {})
          env (context-manager/entity-resolution-augmentation
               {} base-tp (stub {:text "x → y (e; c)" :calls calls}))]
      (is (= :no-op (:turn-augmentation/status env)))
      (is (= [] (:turn-augmentation/operations env)) "well-formed no-op: no operations")
      (is (not (contains? env :turn-augmentation/diagnostic))
          "recursion pre-filter emits a diagnostic-less no-op")
      (is (nil? (:select @calls)) "model selection not attempted")
      (is (nil? (:run @calls)) "helper session never created"))))

(deftest entity-resolution-blank-cwd-no-op-test
  (testing "blank effective-cwd yields no-op without helper"
    (let [calls (atom {})
          env (context-manager/entity-resolution-augmentation
               {} (assoc base-tp :turn-augmentation/effective-cwd "")
               (stub {:text "x → y (e; c)" :calls calls}))]
      (is (= :no-op (:turn-augmentation/status env)))
      (is (= [] (:turn-augmentation/operations env)) "well-formed no-op: no operations")
      (is (= "no effective cwd" (:turn-augmentation/diagnostic env))
          "blank-cwd no-op names its reason")
      (is (nil? (:run @calls))))))

(deftest entity-resolution-blank-user-text-no-op-test
  (testing "absent user text (non-textual user message) yields no-op without helper"
    ;; `first-user-text` returns nil when the submitted user message carries no
    ;; :text content part. Such a turn has nothing to resolve, so it must not
    ;; spend a local-model helper round-trip.
    (let [calls (atom {})
          env (context-manager/entity-resolution-augmentation
               {} (assoc base-tp :turn-augmentation/user-text nil)
               (stub {:text "x → y (e; c)" :calls calls}))]
      (is (= :no-op (:turn-augmentation/status env)))
      (is (= [] (:turn-augmentation/operations env)) "well-formed no-op: no operations")
      (is (= "no user text" (:turn-augmentation/diagnostic env))
          "blank-user-text no-op names its reason")
      (is (nil? (:select @calls)) "no model selected for textless turn")
      (is (nil? (:run @calls)) "helper session never created")))
  (testing "whitespace-only user text is pre-filtered on the same branch"
    (let [calls (atom {})
          env (context-manager/entity-resolution-augmentation
               {} (assoc base-tp :turn-augmentation/user-text "   \n  ")
               (stub {:text "x → y (e; c)" :calls calls}))]
      (is (= :no-op (:turn-augmentation/status env)))
      (is (= "no user text" (:turn-augmentation/diagnostic env)))
      (is (nil? (:run @calls)) "helper session never created"))))

(deftest entity-resolution-slash-command-only-no-op-test
  (testing "slash-command-only prompt is pre-filtered before any helper run"
    (let [calls (atom {})
          env (context-manager/entity-resolution-augmentation
               {} (assoc base-tp :turn-augmentation/user-text "/status")
               (stub {:text "x → y (e; c)" :calls calls}))]
      (is (= :no-op (:turn-augmentation/status env)))
      (is (= [] (:turn-augmentation/operations env)) "well-formed no-op: no operations")
      (is (= "slash-command-only prompt" (:turn-augmentation/diagnostic env))
          "slash-command pre-filter names its reason")
      (is (nil? (:select @calls)) "no model selected for slash-command-only turn")
      (is (nil? (:run @calls)) "helper session never created"))))

(deftest entity-resolution-slash-command-only-negative-boundary-test
  (testing "a prompt containing a mid-string `/` (a path-like reference) is
            NOT pre-filtered — the anchored predicate must let the augmenter's
            primary input class through to model selection / helper run"
    (let [calls (atom {})
          env (context-manager/entity-resolution-augmentation
               {} (assoc base-tp :turn-augmentation/user-text "fix components/pathom/resolver.clj")
               (stub {:text "" :calls calls}))]
      ;; mid-string `/` must not fire the slash pre-filter: the turn proceeds
      ;; to model selection and a helper run (a naive `includes?` predicate
      ;; would route every path-bearing prompt into the slash-command no-op).
      (is (= 1 (:select @calls)) "path-like prompt reaches model selection")
      (is (= 1 (:run @calls)) "path-like prompt reaches the helper run")
      (is (not= "slash-command-only prompt" (:turn-augmentation/diagnostic env))
          "path-like prompt is not diagnosed as slash-command-only")))
  (testing "leading whitespace before a slash still pre-filters (trim then anchor)"
    (let [calls (atom {})
          env (context-manager/entity-resolution-augmentation
               {} (assoc base-tp :turn-augmentation/user-text "  /help")
               (stub {:text "x → y (e; c)" :calls calls}))]
      (is (= :no-op (:turn-augmentation/status env)))
      (is (= "slash-command-only prompt" (:turn-augmentation/diagnostic env))
          "leading-whitespace slash-command pre-filters after trim")
      (is (nil? (:select @calls)) "no model selected for leading-whitespace slash turn")
      (is (nil? (:run @calls)) "helper session never created"))))

;; --- orchestration outcomes ----------------------------------------------

(deftest entity-resolution-confident-mapping-success-test
  (testing "one confident line becomes a success append-context-block"
    (let [env (context-manager/entity-resolution-augmentation
               {} base-tp
               (stub {:text "the resolver → components/pathom/resolver.clj (exact path; high)"
                      :child-id "helper-7"}))]
      (is (= :success (:turn-augmentation/status env)))
      (is (= [{:op :append-context-block
               :id "entity-resolution"
               :title "Resolved entities"
               :content "the resolver → components/pathom/resolver.clj (exact path)"}]
             (:turn-augmentation/operations env)))
      (is (= ["helper-7"] (:turn-augmentation/child-session-ids env))
          "helper child-session id reported as provenance")
      (is (not (contains? (first (:turn-augmentation/operations env)) :source))
          "augmenter omits :source; core injects provenance"))))

(deftest entity-resolution-multi-mapping-success-test
  (testing "multiple confident lines become a multi-line success block, in order"
    ;; The single-mapping success test only exercises a one-line block; this
    ;; drives the multi-mapping parse → render → block path so a dropped
    ;; newline join or reordered/omitted mapping is caught.
    (let [env (context-manager/entity-resolution-augmentation
               {} base-tp
               (stub {:text (str "the resolver → components/pathom/resolver.clj (exact path; high)\n"
                                 "that task → munera/open/238-x/ (git ls-files; medium)")
                      :child-id "helper-8"}))]
      (is (= :success (:turn-augmentation/status env)))
      (is (= [{:op :append-context-block
               :id "entity-resolution"
               :title "Resolved entities"
               :content (str "the resolver → components/pathom/resolver.clj (exact path)\n"
                             "that task → munera/open/238-x/ (git ls-files)")}]
             (:turn-augmentation/operations env))
          "both mappings present, newline-joined, in input order")
      (is (= ["helper-8"] (:turn-augmentation/child-session-ids env))
          "helper child-session id reported as provenance"))))

(deftest entity-resolution-empty-run-no-op-test
  (testing "helper run producing no parseable lines yields no-op"
    (let [env (context-manager/entity-resolution-augmentation
               {} base-tp
               (stub {:text "I could not find anything conclusive."
                      :child-id "helper-3"}))]
      (is (= :no-op (:turn-augmentation/status env)))
      (is (= [] (:turn-augmentation/operations env)) "well-formed no-op: no operations")
      (is (= "no confident mapping" (:turn-augmentation/diagnostic env))
          "empty run names the no-confident-mapping reason")
      (is (= ["helper-3"] (:turn-augmentation/child-session-ids env))
          "helper id still reported even on empty run"))))

(deftest entity-resolution-nil-run-no-op-test
  (testing "failed helper run (nil result) yields no-op"
    (let [env (context-manager/entity-resolution-augmentation
               {} base-tp
               {:select-model (fn [_] {:provider :ollama :id "q"})
                :run-helper   (fn [_] nil)})]
      (is (= :no-op (:turn-augmentation/status env)))
      (is (= [] (:turn-augmentation/operations env)) "well-formed no-op: no operations")
      (is (= "no confident mapping" (:turn-augmentation/diagnostic env))
          "failed (nil) run names the no-confident-mapping reason")
      (is (= [] (:turn-augmentation/child-session-ids env))))))

(deftest entity-resolution-throwing-helper-no-op-test
  (testing "a helper run that throws collapses to a well-formed :no-op"
    ;; Required behaviour item 5: a failed helper run yields a well-formed
    ;; :no-op. A collaborator (or future run-helper) that throws rather than
    ;; returning nil must not propagate onto 237's blocking pre-turn path.
    (let [env (context-manager/entity-resolution-augmentation
               {} base-tp (stub {:throw? true}))]
      (is (= :no-op (:turn-augmentation/status env)))
      (is (= [] (:turn-augmentation/operations env)) "well-formed no-op: no operations")
      (is (= "no confident mapping" (:turn-augmentation/diagnostic env))
          "throwing run collapses to the no-confident-mapping reason")
      (is (= [] (:turn-augmentation/child-session-ids env))
          "no child id reported when the run threw"))))

(deftest entity-resolution-throwing-select-model-no-op-test
  (testing "a select-model that throws collapses to a well-formed :no-op"
    ;; Symmetric with entity-resolution-throwing-helper-no-op-test: the
    ;; augmenter wraps select-model in the same defensive try/catch as
    ;; run-helper, so an injected :select-model collaborator that throws
    ;; (or any future non-default select fn) collapses to a well-formed
    ;; :no-op rather than propagating onto 237's blocking pre-turn path.
    ;; A thrown selection follows the no-model branch → "no local model".
    (let [env (context-manager/entity-resolution-augmentation
               {} base-tp
               {:select-model (fn [_parent] (throw (ex-info "boom" {})))
                :run-helper   (fn [_opts] {:child-session-id "x" :text "a → b (e; c)"})})]
      (is (= :no-op (:turn-augmentation/status env)))
      (is (= [] (:turn-augmentation/operations env)) "well-formed no-op: no operations")
      (is (= "no local model" (:turn-augmentation/diagnostic env))
          "thrown selection collapses to the no-local-model reason")
      (is (= [] (:turn-augmentation/child-session-ids env))
          "no child id reported when selection threw (helper never runs)"))))

(deftest entity-resolution-ambiguous-dropped-test
  (testing "ambiguous surface dropped while a confident one is kept"
    ;; The helper self-gates: it emits a confident line for the unambiguous
    ;; surface ("the resolver") and only prose (no mapping line) for the
    ;; ambiguous one ("that thing"). Distinct from the empty-run path — a
    ;; :success block is produced, but only for the confident surface, so the
    ;; ambiguous surface never appears in the rendered content.
    (let [env (context-manager/entity-resolution-augmentation
               {} (assoc base-tp
                         :turn-augmentation/user-text
                         "look at the resolver and fix that thing")
               (stub {:text (str "the resolver → components/pathom/resolver.clj "
                                 "(exact path; high)\n"
                                 "\"that thing\" is ambiguous — could be several "
                                 "files, so I am not resolving it.")
                      :child-id "helper-9"}))
          content (-> env :turn-augmentation/operations first :content)]
      (is (= :success (:turn-augmentation/status env)))
      (is (= ["helper-9"] (:turn-augmentation/child-session-ids env))
          "helper child-session id reported as provenance")
      (is (re-find #"the resolver" content)
          "confident surface is rendered in the block")
      (is (not (re-find #"that thing" content))
          "ambiguous surface (no mapping line parsed) is absent from the block"))))

(deftest entity-resolution-recursion-loop-end-to-end-test
  (testing "the real default-run-helper producer and the augmenter pre-filter
            consumer share the tracking atom: a child id tracked by a real run
            makes the augmenter no-op for that same id"
    ;; The two halves of the recursion guarantee live in different code paths
    ;; sharing `entity-resolution-helper-session-ids`: default-run-helper
    ;; `conj`s the real child id, and the augmenter pre-filter reads it. Other
    ;; tests seed the atom manually or stub :run-helper (never touching it);
    ;; this links producer → consumer in one flow. A blocking run keeps the
    ;; child tracked while the augmenter checks it.
    (let [release   (atom false)
          run-began (promise)
          api (fake-run-api
               {:block-until release
                :run-began run-began
                :run-result {:psi.agent-session/agent-run-ok? true
                             :psi.agent-session/agent-run-text ""}})]
      ;; Drive the real producer: it tracks "child-1" before the (blocking)
      ;; run and returns on the injected timeout while the orphan runs on.
      (#'context-manager/default-run-helper
       api {:parent-session-id "s1"
            :system-prompt "sys"
            :user-prompt "usr"
            :wall-clock-ms 20})
      @run-began
      (is (contains? @context-manager/entity-resolution-helper-session-ids
                     "child-1")
          "real run tracked the child id")
      ;; Now the real consumer: an augmenter turn *for that tracked child id*
      ;; must pre-filter to :no-op — the recursion guarantee, end to end.
      (let [env (context-manager/entity-resolution-augmentation
                 {} (assoc base-tp :turn-augmentation/session-id "child-1"))]
        (is (= :no-op (:turn-augmentation/status env))
            "augmenter no-ops for a session id the real run is tracking"))
      ;; Release the orphan and let it untrack, keeping the fixture clean.
      (reset! release true)
      (await-untracked "child-1"))))

(deftest init-registers-entity-resolution-augmenter-test
  (testing "init registers entity-resolution with a handler"
    (let [{:keys [state]} (setup-api)
          registration (get-in @state [:turn-augmenters "entity-resolution"])]
      (is (= "entity-resolution" (:augmenter-id registration)))
      (is (fn? (:handler registration))))))

