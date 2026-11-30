(ns psi.prompt-assets.skills-discovery-test
  "Tests for multi-source skill discovery, nested discovery, built-in
   materialization, and end-to-end discover/format/invoke."
  (:require
   [clojure.test :refer [deftest testing is]]
   [clojure.java.io :as io]
   [clojure.string :as str]
   [psi.prompt-assets.skills :as skills]))

;; ============================================================
;; Test helpers — temp directories with skill files
;; ============================================================

(defn- make-temp-dir
  "Create a temporary directory with a unique name."
  [prefix]
  (let [d (io/file (System/getProperty "java.io.tmpdir")
                   (str prefix "-" (System/nanoTime)))]
    (.mkdirs d)
    d))

(defn- write-skill!
  "Write a SKILL.md file into `dir`/`skill-name`/SKILL.md."
  [dir skill-name content]
  (let [skill-dir (io/file dir skill-name)]
    (.mkdirs skill-dir)
    (spit (io/file skill-dir "SKILL.md") content)))

(defn- cleanup-dir!
  "Recursively delete directory and all contents. Symlinks are deleted
   without being followed, so cleanup never escapes the temp tree."
  [dir]
  (when (and (.isDirectory dir)
             (not (java.nio.file.Files/isSymbolicLink (.toPath dir))))
    (doseq [f (.listFiles dir)]
      (cleanup-dir! f)))
  (.delete dir))

(defn with-temp-skills*
  "Create a temp dir, write skill files, call (f dir), clean up.
   `skill-map` is {\"name\" \"SKILL.md content\" ...} for SKILL.md in subdirs."
  [skill-map f]
  (let [dir (make-temp-dir "psi-skill-test")]
    (doseq [[n c] skill-map]
      (write-skill! dir n c))
    (try (f dir)
         (finally (cleanup-dir! dir)))))

;; ============================================================
;; Multi-source discovery
;; ============================================================

(deftest discover-skills-test
  (testing "discovers from global and project dirs"
    (with-temp-skills*
      {"global-skill" "---\nname: global-skill\ndescription: Global\n---\nBody"}
      (fn [global-dir]
        (with-temp-skills*
          {"project-skill" "---\nname: project-skill\ndescription: Project\n---\nBody"}
          (fn [project-dir]
            (let [{:keys [skills]}
                  (skills/discover-skills
                   {:global-skills-dirs  [(str global-dir)]
                    :project-skills-dirs [(str project-dir)]
                    :config {:built-in-resource-root "psi/test-built-in-skills"}})]
              (is (= 4 (count skills)))
              (is (some #(= "global-skill" (:name %)) skills))
              (is (some #(= "project-skill" (:name %)) skills))
              (is (some #(= "packaged-test-skill" (:name %)) skills))))))))

  (testing "project wins over user on cross-source name collision"
    (with-temp-skills*
      {"shared" "---\nname: shared\ndescription: Global version\n---\nGlobal"}
      (fn [global-dir]
        (with-temp-skills*
          {"shared" "---\nname: shared\ndescription: Project version\n---\nProject"}
          (fn [project-dir]
            (let [{:keys [skills diagnostics]}
                  (skills/discover-skills
                   {:global-skills-dirs  [(str global-dir)]
                    :project-skills-dirs [(str project-dir)]})]
              (is (some #(= "shared" (:name %)) skills))
              (is (= "Project version"
                     (:description (some #(when (= "shared" (:name %)) %) skills))))
              (is (some #(= :collision (:type %)) diagnostics))))))))

  (testing "extra path wins over project, user, and built-in"
    (with-temp-skills*
      {"built-in-shared" "---\nname: built-in-shared\ndescription: Override\n---\nOverride body"}
      (fn [extra-dir]
        (let [{:keys [skills diagnostics]}
              (skills/discover-skills
               {:global-skills-dirs  ["/nonexistent"]
                :project-skills-dirs ["/nonexistent"]
                :extra-paths         [(str extra-dir)]
                :config {:built-in-resource-root "psi/test-built-in-skills"}})
              selected (some #(when (= "built-in-shared" (:name %)) %) skills)]
          (is (= :path (:source selected)))
          (is (= "Override" (:description selected)))
          (is (some #(= :collision (:type %)) diagnostics))))))

  (testing "same-source ties prefer earlier configured container order"
    (with-temp-skills*
      {"shared" "---\nname: shared\ndescription: Earlier global\n---\nEarlier"}
      (fn [earlier-global-dir]
        (with-temp-skills*
          {"shared" "---\nname: shared\ndescription: Later global\n---\nLater"}
          (fn [later-global-dir]
            (let [{:keys [skills diagnostics]}
                  (skills/discover-skills
                   {:global-skills-dirs  [(str earlier-global-dir) (str later-global-dir)]
                    :project-skills-dirs ["/nonexistent"]})
                  selected (some #(when (= "shared" (:name %)) %) skills)
                  collision (some #(when (= :collision (:type %)) %) diagnostics)]
              (is (= :user (:source selected)))
              (is (= "Earlier global" (:description selected)))
              (is (= (str earlier-global-dir "/shared/SKILL.md") (:file-path selected)))
              (is (= {:name "shared"
                      :source :user
                      :path (str later-global-dir "/shared/SKILL.md")}
                     (:shadowed collision)))))))))

  (testing "same-source ties within one container prefer lexicographically earlier canonical skill path"
    (let [dir (make-temp-dir "psi-same-source-tie")
          aaa-dir (io/file dir "aaa-shared")
          zzz-dir (io/file dir "zzz-shared")]
      (.mkdirs aaa-dir)
      (.mkdirs zzz-dir)
      (spit (io/file aaa-dir "SKILL.md")
            "---\nname: shared\ndescription: Earlier canonical path\n---\nAlpha")
      (spit (io/file zzz-dir "SKILL.md")
            "---\nname: shared\ndescription: Later canonical path\n---\nZeta")
      (try
        (let [{:keys [skills diagnostics]}
              (skills/discover-skills
               {:global-skills-dirs  [(str dir)]
                :project-skills-dirs ["/nonexistent"]})
              selected (some #(when (= "shared" (:name %)) %) skills)
              collision (some #(when (= :collision (:type %)) %) diagnostics)]
          (is (= :user (:source selected)))
          (is (= "Earlier canonical path" (:description selected)))
          (is (= (-> (io/file aaa-dir "SKILL.md") .getAbsolutePath io/file .getCanonicalPath)
                 (-> (:file-path selected) io/file .getCanonicalPath)))
          (is (= {:name "shared"
                  :source :user
                  :path (-> (io/file zzz-dir "SKILL.md") .getAbsolutePath io/file .getCanonicalPath)}
                 (update (:shadowed collision) :path #(some-> % io/file .getCanonicalPath)))))
        (finally
          (cleanup-dir! dir)))))

  (testing "disabled flag skips built-in, global, and project, keeps extra-paths"
    (with-temp-skills*
      {"global-skill" "---\nname: global-skill\ndescription: Global\n---\nBody"}
      (fn [global-dir]
        (with-temp-skills*
          {"extra" "---\nname: extra\ndescription: Extra\n---\nBody"}
          (fn [extra-dir]
            (let [{:keys [skills]}
                  (skills/discover-skills
                   {:global-skills-dirs [(str global-dir)]
                    :project-skills-dirs ["/nonexistent"]
                    :extra-paths        [(str extra-dir)]
                    :disabled           true})]
              (is (some #(= "extra" (:name %)) skills))
              (is (= "extra" (:name (first skills))))
              (is (= :path (:source (first skills))))))))))

  (testing "extra-paths are loaded"
    (with-temp-skills*
      {"extra" "---\nname: extra\ndescription: Extra skill\n---\nBody"}
      (fn [extra-dir]
        (let [{:keys [skills]}
              (skills/discover-skills
               {:global-skills-dirs  ["/nonexistent"]
                :project-skills-dirs ["/nonexistent"]
                :extra-paths         [(str extra-dir)]})]
          (is (some #(= "extra" (:name %)) skills))
          (is (= :path (:source (some #(when (= "extra" (:name %)) %) skills))))))))

  (testing "non-existent extra path produces warning"
    (let [{:keys [diagnostics]}
          (skills/discover-skills
           {:global-skills-dirs  ["/nonexistent"]
            :project-skills-dirs ["/nonexistent"]
            :extra-paths         ["/no/such/path"]})]
      (is (some #(str/includes? (:message %) "does not exist") diagnostics)))))

;; ============================================================
;; Progressive Disclosure — system prompt formatting

(deftest nested-skill-discovery-test
  (testing "discovers nested skills in subdirectories"
    (let [dir (make-temp-dir "psi-nested-skill-test")
          ;; Create parent/child skill structure
          parent-dir (io/file dir "parent-skill")
          child-dir  (io/file parent-dir "skills" "child-skill")]
      (.mkdirs parent-dir)
      (.mkdirs child-dir)
      (spit (io/file parent-dir "SKILL.md")
            "---\nname: parent-skill\ndescription: Parent\n---\nParent body")
      (spit (io/file child-dir "SKILL.md")
            "---\nname: child-skill\ndescription: Child\n---\nChild body")
      (try
        (let [{:keys [skills]} (skills/load-skills-from-dir (str dir) :user)]
          (is (= 2 (count skills)))
          (is (some #(= "parent-skill" (:name %)) skills))
          (is (some #(= "child-skill" (:name %)) skills)))
        (finally (cleanup-dir! dir))))))

;; ============================================================
;; End-to-end: discover + format + invoke
;; ============================================================

(deftest built-in-skill-materialization-test
  (testing "packaged built-in skills materialize to a readable deterministic snapshot"
    (let [opts {:config {:built-in-resource-root "psi/test-built-in-skills"}}
          {:keys [dir resource-paths reused?]} (skills/materialize-built-in-skills! opts)
          skill-path (str dir "/packaged-test-skill/SKILL.md")]
      (is (seq resource-paths))
      (is (.exists (io/file skill-path)))
      (is (str/includes? skill-path "/.psi/agent/built-in-skills/"))
      (is (str/includes? (slurp skill-path) "packaged-test-skill"))
      (is (contains? #{true false} reused?))))

  (testing "production built-in skill packaging includes extension-development with readable file semantics"
    (let [source-path "bases/main/resources/psi/skills/extension-development/SKILL.md"
          resource-path "psi/skills/extension-development/SKILL.md"
          opts {:config {:built-in-resource-root "psi/skills"}}
          {:keys [dir resource-paths]} (skills/materialize-built-in-skills! opts)
          built-in-path (str dir "/extension-development/SKILL.md")
          {:keys [skills materialization]} (skills/built-in-skills-discovery opts)
          built-in (some #(when (= "extension-development" (:name %)) %) skills)
          invocation (skills/invoke-skill skills "/skill:extension-development verify")]
      (is (.exists (io/file source-path)))
      (is (some #(= resource-path %) resource-paths))
      (is (.exists (io/file built-in-path)))
      (is (= :built-in (:source built-in)))
      (is (= "extension-development" (:name built-in)))
      (is (str/starts-with? (:file-path built-in) (:dir materialization)))
      (is (str/includes? (slurp (:file-path built-in)) "https://github.com/hugoduncan/psi/blob/main/doc/extension-api.md"))
      (is (some? invocation))
      (is (str/includes? (:content invocation) "Extension development"))))

  (testing "production built-in skill packaging includes workflow with readable file semantics"
    (let [source-path "bases/main/resources/psi/skills/workflow/SKILL.md"
          resource-path "psi/skills/workflow/SKILL.md"
          opts {:config {:built-in-resource-root "psi/skills"}}
          {:keys [dir resource-paths]} (skills/materialize-built-in-skills! opts)
          built-in-path (str dir "/workflow/SKILL.md")
          {:keys [skills materialization]} (skills/built-in-skills-discovery opts)
          built-in (some #(when (= "workflow" (:name %)) %) skills)
          invocation (skills/invoke-skill skills "/skill:workflow update delegate workflow")]
      (is (.exists (io/file source-path)))
      (is (some #(= resource-path %) resource-paths))
      (is (.exists (io/file built-in-path)))
      (is (= :built-in (:source built-in)))
      (is (= "workflow" (:name built-in)))
      (is (str/starts-with? (:file-path built-in) (:dir materialization)))
      (is (str/includes? (slurp (:file-path built-in)) "doc/workflow-grammar.md"))
      (is (str/includes? (slurp (:file-path built-in)) ".psi/workflows/create-task-plan.edn"))
      (is (some? invocation))
      (is (str/includes? (:content invocation) "Workflow"))))

  (testing "snapshot id changes when the packaged resource set changes"
    (let [base-dir (skills/built-in-snapshot-dir {:config {:built-in-resource-root "psi/test-built-in-skills"}})
          changed-dir (skills/built-in-snapshot-dir
                       {:config {:built-in-resource-root "psi/test-built-in-skills"}
                        :resource-paths-override ["psi/test-built-in-skills/packaged-test-skill/SKILL.md"]})]
      (is (not= base-dir changed-dir))))

  (testing "built-in discovery loads materialized packaged skills as ordinary file-backed skills"
    (let [{:keys [skills materialization]} (skills/built-in-skills-discovery {:config {:built-in-resource-root "psi/test-built-in-skills"}})
          built-in (some #(when (= "packaged-test-skill" (:name %)) %) skills)]
      (is (= :built-in (:source built-in)))
      (is (.exists (io/file (:file-path built-in))))
      (is (str/starts-with? (:file-path built-in) (:dir materialization))))))

(deftest end-to-end-discover-format-invoke-test
  (testing "discover skills, format for prompt, then invoke one"
    (with-temp-skills*
      {"coding" (str "---\nname: coding\ndescription: Coding best practices\n---\n"
                     "# Coding Standards\n\nFollow these practices.")}
      (fn [dir]
        (let [{:keys [skills]} (skills/discover-skills
                                {:global-skills-dirs  [(str dir)]
                                 :project-skills-dirs ["/nonexistent"]})
              prompt-section (skills/format-skills-for-prompt skills)]
          ;; Progressive disclosure: only name + description in prompt
          (is (str/includes? prompt-section "<name>coding</name>"))
          (is (str/includes? prompt-section "Coding best practices"))
          (is (not (str/includes? prompt-section "Follow these practices")))

          ;; Full invocation: loads entire content
          (let [result (skills/invoke-skill skills "/skill:coding apply to my project")]
            (is (str/includes? (:content result) "Follow these practices"))
            (is (str/includes? (:content result) "apply to my project"))))))))

;; ============================================================
;; .agents/skills discovery (task 270)
;; ============================================================

(defn- skill-md [n desc]
  (str "---\nname: " n "\ndescription: " desc "\n---\nBody"))

(defn- by-name [skills n]
  (some #(when (= n (:name %)) %) skills))

(defn- collisions-for [diagnostics n]
  (filter #(and (= :collision (:type %)) (= n (get-in % [:winner :name])))
          diagnostics))

(def ^:dynamic *built-in-cache-dir*
  "Temp built-in cache dir bound by `with-dirs*`."
  nil)

(defn- isolated-opts
  "Merge `opts` with config routing built-in discovery to the test
   resource root and a temp cache dir, so tests never touch the real
   home directory or production built-in skills."
  [opts]
  (assoc opts :config {:built-in-resource-root "psi/test-built-in-skills"
                       :built-in-cache-dir     (str *built-in-cache-dir*)}))

(defn- with-dirs*
  "Call (f d1 d2 ...) with `n` fresh temp dirs, cleaning up afterwards.
   Also binds `*built-in-cache-dir*` to a fresh temp dir."
  [n f]
  (let [dirs  (vec (repeatedly n #(make-temp-dir "psi-agents-skills")))
        cache (make-temp-dir "psi-agents-cache")]
    (try (binding [*built-in-cache-dir* cache]
           (apply f dirs))
         (finally (run! cleanup-dir! (conj dirs cache))))))

(deftest agents-skills-dirs-discovery-test
  (testing "skills only in second project/global dirs are discovered"
    (with-dirs* 4
      (fn [p1 p2 g1 g2]
        (write-skill! p2 "proj-agents" (skill-md "proj-agents" "P"))
        (write-skill! g2 "glob-agents" (skill-md "glob-agents" "G"))
        (let [{:keys [skills diagnostics]}
              (skills/discover-skills
               (isolated-opts
                {:global-skills-dirs  [(str g1) (str g2)]
                 :project-skills-dirs [(str p1) (str p2)]}))]
          (is (= :project (:source (by-name skills "proj-agents"))))
          (is (= :user (:source (by-name skills "glob-agents"))))
          (is (empty? (filter #(= :collision (:type %)) diagnostics)))))))

  (testing "first dir wins within a class, with one collision diagnostic"
    (with-dirs* 4
      (fn [p1 p2 g1 g2]
        (write-skill! p1 "ps" (skill-md "ps" "first-project"))
        (write-skill! p2 "ps" (skill-md "ps" "second-project"))
        (write-skill! g1 "gs" (skill-md "gs" "first-global"))
        (write-skill! g2 "gs" (skill-md "gs" "second-global"))
        (let [{:keys [skills diagnostics]}
              (skills/discover-skills
               (isolated-opts
                {:global-skills-dirs  [(str g1) (str g2)]
                 :project-skills-dirs [(str p1) (str p2)]}))
              [pc :as pcs] (collisions-for diagnostics "ps")
              [gc :as gcs] (collisions-for diagnostics "gs")]
          (is (= "first-project" (:description (by-name skills "ps"))))
          (is (= "first-global" (:description (by-name skills "gs"))))
          (is (= 1 (count pcs)))
          (is (= 1 (count gcs)))
          (is (= [(str p1 "/ps/SKILL.md") (str p2 "/ps/SKILL.md")]
                 [(get-in pc [:winner :path]) (get-in pc [:shadowed :path])]))
          (is (= [(str g1 "/gs/SKILL.md") (str g2 "/gs/SKILL.md")]
                 [(get-in gc [:winner :path]) (get-in gc [:shadowed :path])]))))))

  (testing "project skill in second project dir beats same-name global skill"
    (with-dirs* 3
      (fn [p1 p2 g1]
        (write-skill! p2 "s" (skill-md "s" "project"))
        (write-skill! g1 "s" (skill-md "s" "global"))
        (let [{:keys [skills]}
              (skills/discover-skills
               (isolated-opts
                {:global-skills-dirs  [(str g1)]
                 :project-skills-dirs [(str p1) (str p2)]}))]
          (is (= :project (:source (by-name skills "s"))))
          (is (= "project" (:description (by-name skills "s"))))))))

  (testing ":disabled loads nothing from either dir"
    (with-dirs* 2
      (fn [project-dir global-dir]
        (write-skill! project-dir "a" (skill-md "a" "A"))
        (write-skill! global-dir "b" (skill-md "b" "B"))
        (let [opts     {:global-skills-dirs  [(str global-dir)]
                        :project-skills-dirs [(str project-dir)]}
              enabled  (skills/discover-skills (isolated-opts opts))
              disabled (skills/discover-skills
                        (isolated-opts (assoc opts :disabled true)))]
          ;; positive control: same dirs load when not disabled
          (is (= :project (:source (by-name (:skills enabled) "a"))))
          (is (= :user (:source (by-name (:skills enabled) "b"))))
          (is (empty? (filter #(#{:user :project} (:source %))
                              (:skills disabled))))))))

  (testing "missing dirs are silent"
    (with-dirs* 2
      (fn [project-dir global-dir]
        (let [{:keys [skills diagnostics]}
              (skills/discover-skills
               (isolated-opts
                {:global-skills-dirs  [(str global-dir "/missing/.agents/skills")]
                 :project-skills-dirs [(str project-dir "/missing/.agents/skills")]}))]
          (is (empty? (filter #(#{:user :project} (:source %)) skills)))
          (is (empty? diagnostics))))))

  (testing "default-config dirs match spec lists in order"
    (let [home (System/getProperty "user.home")]
      (is (= [(str home "/.psi/agent/skills") (str home "/.agents/skills")]
             (:global-skills-dirs skills/default-config)))
      (is (= [".psi/skills" ".agents/skills"]
             (:project-skills-dirs skills/default-config))))))

(defn- symlink! [link target]
  (.mkdirs (.getParentFile (io/file link)))
  (java.nio.file.Files/createSymbolicLink
   (.toPath (io/file link)) (.toPath (io/file target))
   (make-array java.nio.file.attribute.FileAttribute 0)))

(deftest symlinked-duplicate-dedupe-test
  (testing "symlinked skill dir in second project dir is dropped silently"
    (with-dirs* 2
      (fn [p1 p2]
        (write-skill! p1 "linked" (skill-md "linked" "L"))
        (symlink! (io/file p2 "linked") (io/file p1 "linked"))
        (let [{:keys [skills diagnostics]}
              (skills/discover-skills
               (isolated-opts
                {:global-skills-dirs  []
                 :project-skills-dirs [(str p1) (str p2)]}))]
          (is (= 1 (count (filter #(= "linked" (:name %)) skills))))
          (is (= (str p1 "/linked/SKILL.md") (:file-path (by-name skills "linked"))))
          (is (empty? (collisions-for diagnostics "linked")))))))

  (testing "symlinked duplicate across source classes is dropped silently"
    (with-dirs* 2
      (fn [p1 g1]
        (write-skill! p1 "x" (skill-md "x" "X"))
        (symlink! (io/file g1 "x") (io/file p1 "x"))
        (let [{:keys [skills diagnostics]}
              (skills/discover-skills
               (isolated-opts
                {:global-skills-dirs  [(str g1)]
                 :project-skills-dirs [(str p1)]}))]
          (is (= :project (:source (by-name skills "x"))))
          (is (empty? (collisions-for diagnostics "x")))))))

  (testing "winner is the symlink: file-path stays the raw symlink path"
    (with-dirs* 2
      (fn [p1 p2]
        (write-skill! p2 "w" (skill-md "w" "W"))
        (symlink! (io/file p1 "w") (io/file p2 "w"))
        (let [{:keys [skills diagnostics]}
              (skills/discover-skills
               (isolated-opts
                {:global-skills-dirs  []
                 :project-skills-dirs [(str p1) (str p2)]}))]
          (is (= 1 (count (filter #(= "w" (:name %)) skills))))
          (is (= (str p1 "/w/SKILL.md") (:file-path (by-name skills "w"))))
          (is (empty? (collisions-for diagnostics "w")))))))

  (testing "winner + symlink to winner + distinct file: one collision naming the distinct file"
    (with-dirs* 3
      (fn [p1 p2 p3]
        (write-skill! p1 "t" (skill-md "t" "real"))
        (symlink! (io/file p2 "t") (io/file p1 "t"))
        (write-skill! p3 "t" (skill-md "t" "other"))
        (let [{:keys [skills diagnostics]}
              (skills/discover-skills
               (isolated-opts
                {:global-skills-dirs  []
                 :project-skills-dirs [(str p1) (str p2) (str p3)]}))
              cs (collisions-for diagnostics "t")]
          (is (= "real" (:description (by-name skills "t"))))
          (is (= 1 (count cs)))
          (is (= (str p1 "/t/SKILL.md") (get-in (first cs) [:winner :path])))
          (is (= (str p3 "/t/SKILL.md") (get-in (first cs) [:shadowed :path])))))))

  (testing ":path (extra-paths) winner with symlinked project/user candidates: dropped silently"
    (with-dirs* 3
      (fn [e p g]
        (write-skill! e "ep" (skill-md "ep" "extra"))
        (symlink! (io/file p "ep") (io/file e "ep"))
        (symlink! (io/file g "ep") (io/file e "ep"))
        (let [{:keys [skills diagnostics]}
              (skills/discover-skills
               (isolated-opts
                {:global-skills-dirs  [(str g)]
                 :project-skills-dirs [(str p)]
                 :extra-paths         [(str e)]}))
              s (by-name skills "ep")]
          (is (= 1 (count (filter #(= "ep" (:name %)) skills))))
          (is (= :path (:source s)))
          (is (= (str e "/ep/SKILL.md") (:file-path s)))
          (is (empty? (collisions-for diagnostics "ep"))))))))
