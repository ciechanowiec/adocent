<!-- BEGIN AIRNESS MANAGED INSTRUCTIONS -->
## Airness harness

Follow the repository contract from general to specific:

1. Follow `README-guideline-software-project.adoc`.
2. Follow the complete Airness contract in `.airness/agent-guide.md`.
3. Follow the project-owned instructions below this managed block.

Every layer is binding, and a later layer may strengthen but never weaken an earlier one. The inherited harness is
the executable enforcement of this contract. Do not weaken, replace, duplicate, or version what Airness owns. Use
only the write commands declared by the guide, review their edits, and complete its required verification before
finishing.
<!-- END AIRNESS MANAGED INSTRUCTIONS -->

# adocent

`README.adoc` is the authoritative product specification. The repository is currently a scaffold for the first
implementation, so do not infer behavior that the specification does not define.

Until the first implementation passes the Implementation Conformance section of `README.adoc`, follow its complete
Initial Implementation Details section:

- Preserve the permanent public contracts when adapting the installer or the legacy conversion pipeline.
- Replicate the previous documentation project's behavior according to the Vale Rule Traceability and Structural Rule
  Traceability ledgers. A ledger entry is a test obligation, not merely migration documentation.
- Keep comparison fixtures capable of exercising the legacy and new implementations over the same documents.
- Cover every specified behavior and failure, both document languages, source locations, path and atomicity boundaries,
  custom rules, output formats, schema-to-registry consistency, and end-to-end conversion.

Remove these temporary instructions only together with the Initial Implementation Details section, after the complete
conformance suite passes.
