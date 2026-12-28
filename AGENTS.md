<!-- BEGIN AIRNESS MANAGED: generic -->
## Airness harness

Follow the repository contract from general to specific:

1. Follow `README-guideline-software-project.adoc`.
2. Follow the complete Airness contract in `.airness/agent-guide.md`.
3. Follow each Airness stack layer below, where it applies.
4. Follow the project-owned instructions below the managed blocks.

Each step is binding, and a later step may strengthen but never weaken an earlier one. The inherited harness is the executable enforcement of this contract. Do not weaken, replace, duplicate, or version what Airness owns.

Before you report an assignment as complete, run the scouts that the section Scout Scopes of the guideline requires, as `.agents/skills/scout/SKILL.md` describes.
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

## Modules

- `adocent` is the application. Its JAR carries no library and names every one in `META-INF/adocent/libraries.lock`, which the build writes from the libraries it resolved.
- `adocent-models` holds the text recognition models. They change apart from the code, so the module has a version of its own and only the profile `adocent-models` builds it. Every other build takes the published archive from Maven Central.
- `adocent-standalone` is the one executable JAR that carries every library. The installer installs it.
- `adocent-maven-plugin` lints and exports documents within a Maven build and initializes a project without the installed launcher. It fetches the files the lock names and never resolves them through the project files of the libraries, because LanguageTool declares a repository of its own there that every build would then ask.

A release sends `adocent` and `adocent-maven-plugin` to Maven Central and offers the standalone JAR as a GitHub Release. The models have a release of their own through the same workflow. After changing them, raise the version in `adocent-models/pom.xml` and `adocent-models.version` in `adocent/pom.xml` together, run `mvn clean verify -Pextended -Padocent-models`, which tests adocent with models that are not published yet, and publish them. Until then a build without the profile fails. Maven Central counts every file and byte of a release against a monthly limit, so the workflow leaves the standalone module out, and `adocent-models` leaves the models out of its sources.

The directory `site/` is a node project of the root module. It builds what the default document fragments load from `https://www.ciechanowiec.eu/adocent/`: the style sheets, the footer script, the favicon, and the fonts. The Pages workflow publishes it after every push to `main`, without a release, and every HTML page that exists loads it. Keep the names of the published files, and keep them working for pages exported earlier.

## Usage contracts

- Keep writer-facing instructions and reference material in the manual. Keep maintainer guidance here.
- The files under `adocent/src/main/resources/reference/` are shared contracts, not copies of README tables. Change a contract at its source and update its consumers and conformance checks together.
- The JSON catalogs describe what adocent accepts and checks. Java implements their behavior. Do not introduce reflective command dispatch or project-configurable catalog replacement.
- `adocent/src/main/resources/reference/adocent.schema.json` is the canonical schema shared by the manual and runtime validation. Initialization does not copy the schema into a writing project's `.adocent/`.
- The project-file catalog declares the layout that lint requires. Change the layout there. Airness pins `.editorconfig` and `.gitattributes` byte for byte, so the settings the catalog requires of them must stay ones that the pinned files have.
- Initialization templates remain under `adocent/src/main/resources/initialization/`. The starter README is a writer's document template, distinct from this repository's product manual, and is stored as `README.adoc.asset` so that a search for every `README.adoc` doesn't find it.
- A catalog entry that references localized wording uses the stable identifiers from `wording.json`. Preserve their identity across languages. Keep source titles and quoted evidence untranslated.

## Runtime boundaries

- The installed host launcher runs the executable JAR, which carries every Java library and the recognition models without relocating any package. A library offered only under the GNU Lesser General Public License travels whole as its own archive under `adocent-lib/` and is never merged into the JAR, so whoever receives the JAR can replace it. The manifest names those archives on the class path. The installer unpacks them beside the JAR, so the class loader of the application and the startup cache cover them. `Bootstrap` unpacks them into the run's temporary directory when nothing is beside the JAR. Every command, DOCX conversion included, executes in the launcher's process. Only macOS on Apple Silicon and Linux on x64 or arm64 are supported, the platforms the JAR carries a native ONNX Runtime for, and the installer refuses a Java running on any other. The preview's server and the worker that renders and lints for it share that process and speak to each other over in-process pipes.
- The installer trains the launcher's startup cache through the launcher itself, so the cache and every later run share their JVM options. The options include no limit on the compiler tiers: a cache trained with the first tier alone doubled the time of a PDF conversion, and `TracedRun` starts the archive with the same options. `ApplicationProcess` in `adocent-maven-plugin` repeats the heap limit and the access to `sun.misc.Unsafe`, but uses no cache.
- Git initialization, identity, hooks, signing, and opening the browser belong to the host account. Lint, conversion, and the preview must preserve repository path checks, reject symbolic links other than those the project-file catalog declares, and remain offline. A lint, a conversion, or a preview reads no file outside the repository apart from the application, Java, and its own temporary files, and `OfflineLintIT`, `OfflineConvertIT`, and `OfflineWatchIT` prove that from the packaged JAR. The entry point confines name lookups, and the document engine points JRuby's Java library lookup at the JAR before it starts the Ruby runtime. Flight Recorder does not see what JRuby reads through native calls, so those tests also judge a run by what it produced from a home directory set with traps.
- The declarations under `adocent-standalone/src/main/embedded/` name the Ruby gems that AsciidoctorJ, AsciidoctorJ PDF and JRuby embed without a license file, at the versions those libraries carry, so an upgrade of one of them rewrites the affected declarations from the license files of the new gem releases.
- The third-party notices of the standalone JAR name what that module declares. A font, a model or another third-party file of a sibling module instead travels with its own declaration beside it and the text of its license under `META-INF/licenses/`.
- The preview's page, scripts, and stylesheets belong to the node project in `adocent/src/main/frontend/`. The build places them together in the archive's `watch/` directory, and the preview server answers for every module and stylesheet there.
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
- Run the `guideline-review` skill, or follow its steps by hand, only when the user asks for it by name. The reviews named above do not call for it.

The Airness guides define the formatting and full verification commands. Preserve their ownership and requirements when changing the POM, toolchain, source packages, or distribution.
