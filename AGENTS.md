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

`README.adoc`, together with the source resources it includes, is the authoritative usage
specification. Do not add behavior that it does not define. The writing guideline governs the
manual as well as documents produced with adocent.

## Usage contracts

- Keep writer-facing instructions and reference material in the manual. Keep maintainer guidance here.
- The files under `src/main/resources/reference/` are shared contracts, not copies of README tables.
  Change a contract at its source and update its consumers and conformance checks together.
- The JSON catalogs describe command syntax, file policies, rule metadata, source records, source
  formats, and LanguageTool policy. Java implements their behavior. Do not introduce reflective
  command dispatch or project-configurable catalog replacement.
- `src/main/resources/reference/adocent.schema.json` is the canonical schema shared by the manual
  and runtime validation. Initialization does not copy the schema into a writing project's `.adocent/`.
- Lint requires the project-file catalog's layout. Closed directories reject unlisted children;
  the resource directories and optional `.adocent/cache/` allow additional contents. Required
  `.gitkeep` files are initialized files: retain their presence while preserving edited contents.
- Initialization templates remain under `src/main/resources/initialization/`. The starter README is
  a writer's document template, distinct from this repository's product manual.
- A catalog entry that references localized wording uses the stable identifiers from `wording.json`.
  Preserve their identity across languages. Keep source titles and quoted evidence untranslated.

## Runtime boundaries

- The installed host launcher runs the executable JAR. Lint, conversion, and rule listing execute in
  the matching container. Preview owns a host server and a persistent container process.
- The source installer builds a local image and pins the installed JAR to that image. Release
  publication supplies the immutable registry reference. Configuration cannot override this pairing.
- Git initialization, identity, hooks, signing, and opening the browser belong to the host account.
  Container work must preserve repository path checks, reject symbolic links, and remain offline.
- The preview's scripts and stylesheets belong to the node project in `src/main/frontend/`. Its build
  compiles the TypeScript into the archive's `watch/` directory beside the page that loads it, and the
  preview server answers for every module and stylesheet there.
- Keep source extraction and rendering algorithms beside their implementation. Public coverage,
  accepted formats, author actions, and observable limitations belong in the manual and catalogs.
- DOCX finishing numbers ordinary note identifiers consecutively in body-reference order, starting
  after the highest separator identifier. Unreferenced notes follow in their notes-part order.
  Preserve separator identifiers, note content, placement, and displayed numbering. Internal note
  and bookmark identifiers may change; bookmark names, ranges, and internal links remain intact.

## Verification evidence

- The conformance tests run the newly compiled application over isolated Git repositories. An
  installed launcher is not evidence that the current sources work.
- Documentation workspaces must carry every local include and preserve its relative path. An absent
  reference must fail verification rather than cause a test to omit the listing.
- The README and both writing guidelines must lint without findings, including warnings. Repair the
  writing instead of disabling checks to obtain a pass. Deliberate examples retain literal markup.
- Validate configuration examples and real JSON command answers against the included schemas. Keep
  the schema and catalog agreement checks for IDs, settings, categories, and supported formats.
- Existing fixture coverage proves every built-in rule and every declared archive suffix. Maintain
  those behavioral fixtures when reorganizing reference data.
- Every new or extended check has diverse failing, passing, and boundary examples in each supported
  language. Bilingual checks retain matching behavioral scenarios and equally deep English and Polish
  tests, including existing checks. Native grammatical cases supplement shared scenarios.
- Review counterpart coverage across built-in rules and LanguageTool. A language-specific rule needs
  a tested counterpart or a concrete linguistic or reliability limitation in the parity catalog.
- Render the manual to HTML, PDF, and DOCX for review. Use Chrome for interactive browser inspection.
  Keep generated review artifacts under `target/` rather than committing them.
- Run the writing guideline's evidence, paragraph, and terminology reviews, with an independent
  reviewer when available. A successful lint result does not replace editorial or visual review.

The Airness guides define the formatting and full verification commands. Preserve their ownership and
requirements when changing the POM, toolchain, source packages, or distribution.
