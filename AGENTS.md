<!-- BEGIN AIRNESS MANAGED: generic -->
## Airness harness

Follow the repository contract from general to specific:

1. Follow `README-guideline-software-project.adoc`.
2. Follow the complete Airness contract in `.airness/agent-guide.md`.
3. Follow each Airness stack layer below, where it applies.
4. Follow the project-owned instructions below the managed blocks.

Each step is binding, and a later step may strengthen but never weaken an earlier one. The inherited harness is the executable enforcement of this contract. Do not weaken, replace, duplicate, or version what Airness owns.
<!-- END AIRNESS MANAGED: generic -->

<!-- BEGIN AIRNESS MANAGED: java -->
## Airness Java layer

In every module that inherits `airness-parent-java`, also follow `.airness/agent-guide-java.md`.
<!-- END AIRNESS MANAGED: java -->

<!-- BEGIN AIRNESS MANAGED: node -->
## Airness node layer

Each directory a module lists in `airness.node.projects` is a node project. In it, also follow the Node projects domain of `.airness/agent-guide.md` and the sections that domain names.
<!-- END AIRNESS MANAGED: node -->

# adocent

`README.adoc`, together with the source resources it includes, is the authoritative usage specification. Do not add behavior that it does not define. The writing guideline governs the manual as well as documents produced with adocent.

## Usage contracts

- Keep writer-facing instructions and reference material in the manual. Keep maintainer guidance here.
- The files under `src/main/resources/reference/` are shared contracts, not copies of README tables. Change a contract at its source and update its consumers and conformance checks together.
- The JSON catalogs describe what adocent accepts and checks. Java implements their behavior. Do not introduce reflective command dispatch or project-configurable catalog replacement.
- `src/main/resources/reference/adocent.schema.json` is the canonical schema shared by the manual and runtime validation. Initialization does not copy the schema into a writing project's `.adocent/`.
- The project-file catalog declares the layout that lint requires. Change the layout there.
- Initialization templates remain under `src/main/resources/initialization/`. The starter README is a writer's document template, distinct from this repository's product manual.
- A catalog entry that references localized wording uses the stable identifiers from `wording.json`. Preserve their identity across languages. Keep source titles and quoted evidence untranslated.

## Runtime boundaries

- The installed host launcher runs the executable JAR, which carries every Java library and the recognition models without relocating any package. A library offered only under the GNU Lesser General Public License travels whole as its own archive under `adocent-lib/` and is never merged into the JAR, so whoever receives the JAR can replace it. The manifest names those archives on the class path. The installer and the runtime image unpack them beside the JAR, so the class loader of the application and the startup cache cover them. `Bootstrap` unpacks them into the run's temporary directory when nothing is beside the JAR. Lint, rule listing, HTML and PDF conversion, and the preview execute in the launcher's process. A conversion that includes DOCX executes whole in the matching container, which provides Pandoc. Only macOS on Apple Silicon and Linux on x64 or arm64 are supported, the platforms the JAR carries a native ONNX Runtime for, and the installer refuses a Java running on any other. The preview's server and the worker that renders and lints for it share that process and speak to each other over in-process pipes.
- The source installer builds a local image and pins the installed JAR to that image. Release publication supplies the immutable registry reference. Configuration cannot override this pairing. The installer trains the launcher's startup cache through the launcher itself, so the cache and every later run share their JVM options. The one exception is the compiler tier: a PDF conversion and the preview keep both tiers, the cache loads under either, and `TracedRun` starts the archive with the same choice.
- Git initialization, identity, hooks, signing, and opening the browser belong to the host account. Lint, host conversion, and container work must preserve repository path checks, reject symbolic links, and remain offline. A host lint, HTML and PDF conversion, or preview reads no file outside the repository apart from the application, Java, and its own temporary files, and `OfflineLintIT`, `OfflineConvertIT`, and `OfflineWatchIT` prove that from the packaged JAR. The entry point confines name lookups, and the document engine points JRuby's Java library lookup at the JAR before it starts the Ruby runtime. Flight Recorder does not see what JRuby reads through native calls, so those tests also judge a run by what it produced from a home directory set with traps.
- The preview's page, scripts, and stylesheets belong to the node project in `src/main/frontend/`. The build places them together in the archive's `watch/` directory, and the preview server answers for every module and stylesheet there.
- Keep source extraction and rendering algorithms beside their implementation. Public coverage, accepted formats, author actions, and observable limitations belong in the manual and catalogs.

## Verification evidence

- The conformance tests run the newly compiled application over isolated Git repositories. An installed launcher is not evidence that the current sources work.
- Documentation workspaces must carry every local include and preserve its relative path. An absent reference must fail verification rather than cause a test to omit the listing.
- The README and both writing guidelines must lint without findings, including warnings. Repair the writing instead of disabling checks to obtain a pass. Deliberate examples retain literal markup.
- Validate configuration examples and real JSON command answers against the included schemas. Keep the schema and catalog agreement checks for IDs, settings, categories, and supported formats.
- Existing fixture coverage proves every built-in rule and every declared archive suffix. Maintain those behavioral fixtures when reorganizing reference data.
- Every new or extended check has diverse failing, passing, and boundary examples in each supported language. Bilingual checks retain matching behavioral scenarios and equally deep English and Polish tests, including existing checks. Native grammatical cases supplement shared scenarios.
- Review counterpart coverage across built-in rules and LanguageTool. A language-specific rule needs a tested counterpart or a concrete linguistic or reliability limitation in the parity catalog.
- Render the manual to HTML, PDF, and DOCX for review. Use Chrome for interactive browser inspection. Keep generated review artifacts under `target/` rather than committing them.
- Run the writing guideline's evidence, paragraph, and terminology reviews, with an independent reviewer when available. A successful lint result does not replace editorial or visual review.

The Airness guides define the formatting and full verification commands. Preserve their ownership and requirements when changing the POM, toolchain, source packages, or distribution.
