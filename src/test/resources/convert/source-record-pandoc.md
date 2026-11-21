# Source-record Pandoc fixture

`source-record-pandoc.docx` is the unformatted output of real Pandoc 3.10, generated from `source-record.adoc` on 22 September 2026. Adocent `c7d592b` parsed the source with `DocumentParse`, prepared it with `DocxSource`, and rendered it with `DocbookText`. Pandoc received that actual DocBook, with `--from docbook --to docx` and `--reference-doc` pointing to the bundled `embedded/conversion/reference.docx`. No recording executable produced this archive.

The complete record identifies the UTF-8 archive bytes `The gate is open.` with no terminating newline. The example also carries adjacent prose, an ordinary horizontal list and a displayed AsciiDoc listing. `DocxFormattingTest` applies the current formatter to this real archive and checks the resulting cells, text, direct size and inherited monospace font. This test does not execute Pandoc.

| Input or output | SHA-256 |
| --- | --- |
| AsciiDoc source | `c52ef71b0b532e394ebd82c71ca6f73783f56d517cfd1ba9af622ffcae06f384` |
| Bundled reference | `7331a40b134c3a65b0ab7398c88092a1de1bc33a82de3eadfcfdf0789b760235` |
| Raw Pandoc archive | `cd30aa3290bc6553454f8770a815c7c5a5b353e9c17a3401e1e6ddeec3f8ab99` |

A separately retained full `ConversionRun` invoked real Pandoc and produced all three formats from the same source. Its evidence is under `logs/b04b-2026-09-22/004-real-export/` and `logs/b04b-2026-09-22/real-export/` in the implementation workspace. Those ignored logs are execution evidence, not inputs to the maintained tests.
