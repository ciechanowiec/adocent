package eu.ciechanowiec.adocent.rule.source;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.rule.source.entry.SourceWorkspace;
import eu.ciechanowiec.adocent.rule.source.section.HeadedDocument;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A section locator of a quote found in an archived word-processed document or open-format text must
 * name a section, by the name or the typed number of its native heading, that carries the quote, and
 * every other locator, format and outcome is left to the rules that already own it.
 */
class QuoteLocatedSectionTest {

    private static final String DOCX = ".docx";

    private static final String ODT = ".odt";

    private static final String OPENING = "The gate is open.footnote:report[<<report>>, ";

    private static final String GATE = "The gate is open.";

    /*
     * The opening and closing quotation marks a Polish text writes, given by their code points.
     */
    private static final char LOW = 0x201E;

    private static final char HIGH = 0x201D;

    private static final String KEPT = "Records are kept for ten years.";

    private static final String PARAGRAPH = "p";

    private static final String FIRST = "h1";

    private static final String SECOND = "h2";

    private static final String INTRODUCTION = "section \"Introduction\"";

    private static final String INTRODUCED = "section Introduction";

    private static final String RETENTION = "section \"2.1 Retention\"";

    private static final String ELSEWHERE
        = "The quote is not in the section the locator \"%s\" names in \"%s\", but in %s";

    private static final String WHOLE
        = "The quote is not in the section the locator \"%s\" names in \"%s\", and no one section carries it whole";

    private static final String NOWHERE
        = "The locator \"%s\" names no section of \"%s\", which has no heading \"%s\" and does not mention it";

    /*
     * A heading whose word is parted by a change of format, whose words are parted by a space element,
     * and which carries a note.
     */
    private static final String NOTED = "Pay<text:span>ment</text:span><text:s/>terms<text:note><text:note-citation>1"
        + "</text:note-citation><text:note-body><text:p>A note.</text:p></text:note-body></text:note>";

    /*
     * A contract heading clause 9.3 and its sub-clauses 9.3(a) and 9.3.1 at one level, so it cites the
     * clause for a sub-clause of it, while clause 9.4A and clause 9.30 are clauses of their own. A label
     * such as 9.3(a) is no typed number, so a locator naming it is not read.
     */
    private static final HeadedDocument CONTRACT = new HeadedDocument(
        List.of(
            Map.entry(FIRST, "9 Services and fees"), Map.entry(SECOND, "9.3 Services"),
            Map.entry(PARAGRAPH, "The supplier provides the services."), Map.entry(SECOND, "9.3(a) Hosting"),
            Map.entry(PARAGRAPH, "Hosting runs in two regions."), Map.entry(SECOND, "9.3(b) Support"),
            Map.entry(PARAGRAPH, "Support answers within a day."), Map.entry(SECOND, "9.3.1 Backups"),
            Map.entry(PARAGRAPH, "Backups are daily."), Map.entry(SECOND, "9.4 Fees"),
            Map.entry(PARAGRAPH, "Fees are due monthly."), Map.entry(SECOND, "9.4A Late fees"),
            Map.entry(PARAGRAPH, "Late fees accrue monthly."), Map.entry(SECOND, "9.30 Other"),
            Map.entry(PARAGRAPH, "Other terms apply.")
        )
    );

    /*
     * A report opening with a line before its first heading, then an introduction, a scope numbered 2
     * with two subsections numbered 2.1 and 2.2, and payment terms.
     */
    private static final HeadedDocument REPORT = new HeadedDocument(
        List.of(
            Map.entry(PARAGRAPH, "Front matter says nothing."), Map.entry(FIRST, "Introduction"),
            Map.entry(PARAGRAPH, GATE), Map.entry(FIRST, "2 Scope"), Map.entry(PARAGRAPH, "The review covers storage."),
            Map.entry(SECOND, "2.1 Retention"), Map.entry(PARAGRAPH, KEPT), Map.entry(SECOND, "2.2. Deletion"),
            Map.entry(PARAGRAPH, "Deleted records are gone."), Map.entry(FIRST, "Payment terms"),
            Map.entry(PARAGRAPH, "Invoices are due in 30 days.")
        )
    );

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            ".docx|section Introduction", ".odt|section Introduction", ".docx|sekcja Introduction",
            ".odt|sekcja introduction", ".docx|section INTRODUCTION", ".docx|report.docx, section Introduction",
            ".odt|.adocent/resources/sources/report.odt, sekcja Introduction", ".docx|Section Payment terms",
            ".docx|rozdział 2",
            ".docx|chapter Payment terms", ".docx|section 9", ".odt|sekcja 3.4", ".docx|section 2, page 4",
            ".docx|section 4 of the contract", ".docx|other.docx, section Payment terms", ".docx|page 4",
            ".docx|section  Payment terms", ".odt|section (Payment terms)", ".docx|section Payment terms, page 4"
        }
    )
    void acceptsTheSectionCarryingTheQuoteAndLeavesOtherLocatorsUnread(
        String suffix, String locator, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, new Cited(suffix, REPORT), locator, GATE));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"section \"Payment terms\"", "section 'Payment terms'", "sekcja " + LOW + "Payment terms" + HIGH}
    )
    void leavesANameWrittenInQuotationMarksUnread(String locator, @TempDir Path root) {
        assertEquals(List.of(), findings(root, new Cited(DOCX, REPORT), locator, GATE));
        assertEquals(List.of(), findings(root, new Cited(ODT, REPORT), locator, GATE));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            ".docx|section Payment terms", ".odt|section Payment terms", ".docx|sekcja 2", ".odt|section 2.1",
            ".docx|section Scope", ".odt|sekcja Retention", ".docx|section 2.2.", ".docx|report.docx, section 2",
            ".odt|section payment TERMS"
        }
    )
    void rejectsASectionThatDoesNotCarryAQuoteTheDocumentCarriesElsewhere(
        String suffix, String locator, @TempDir Path root
    ) {
        List<Finding> found = findings(root, new Cited(suffix, REPORT), locator, GATE);
        assertEquals(1, found.size());
        assertEquals(ELSEWHERE.formatted(locator, path(suffix), INTRODUCTION), found.getFirst().message());
        assertEquals(3, found.getFirst().span().startLine());
        assertEquals(OPENING.length() + 1, found.getFirst().span().startColumn());
        assertEquals(OPENING.length() + locator.length(), found.getFirst().span().endColumn());
    }

    /*
     * A section holds the sections below it, so the parent of a subsection carries its quote too, and
     * the sibling does not.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "section 2", "section Scope", "section 2 Scope", "sekcja 2.1", "section Retention", "section 2.1.",
            "section 2.1 Retention"
        }
    )
    void acceptsANestedSectionAndEveryHeadingAboveIt(String locator, @TempDir Path root) {
        assertEquals(List.of(), findings(root, new Cited(DOCX, REPORT), locator, KEPT));
        assertEquals(List.of(), findings(root, new Cited(ODT, REPORT), locator, KEPT));
    }

    @ParameterizedTest
    @ValueSource(strings = {DOCX, ODT})
    void namesTheInnermostSectionOfTheQuote(String suffix, @TempDir Path root) {
        assertEquals(
            List.of(ELSEWHERE.formatted("section 2.2", path(suffix), RETENTION)),
            messages(root, new Cited(suffix, REPORT), "section 2.2", KEPT)
        );
        assertEquals(
            List.of(ELSEWHERE.formatted(INTRODUCED, path(suffix), RETENTION)),
            messages(root, new Cited(suffix, REPORT), INTRODUCED, KEPT)
        );
    }

    /*
     * A quote before the first heading or running from one section into the next stands in no one
     * section.
     */
    @ParameterizedTest
    @ValueSource(strings = {DOCX, ODT})
    void saysWhenNoOneSectionCarriesTheQuote(String suffix, @TempDir Path root) {
        assertEquals(
            List.of(WHOLE.formatted(INTRODUCED, path(suffix))),
            messages(root, new Cited(suffix, REPORT), INTRODUCED, "Front matter says nothing.")
        );
        assertEquals(
            List.of(WHOLE.formatted(INTRODUCED, path(suffix))),
            messages(root, new Cited(suffix, REPORT), INTRODUCED, "The gate is open. 2 Scope")
        );
        assertEquals(List.of(), findings(root, new Cited(suffix, REPORT), INTRODUCED, "Introduction The gate"));
    }

    /*
     * Only a plain name that the document neither heads a section with nor mentions is said to name
     * no section, since a name the text does mention may head a section formatted by hand.
     */
    @ParameterizedTest
    @ValueSource(strings = {DOCX, ODT})
    void rejectsANameTheDocumentNeitherHeadsNorMentions(String suffix, @TempDir Path root) {
        assertEquals(
            List.of(NOWHERE.formatted("section Warranty", path(suffix), "Warranty")),
            messages(root, new Cited(suffix, REPORT), "section Warranty", GATE)
        );
        assertEquals(
            List.of(NOWHERE.formatted("sekcja Retention policy", path(suffix), "Retention policy")),
            messages(root, new Cited(suffix, REPORT), "sekcja Retention policy", GATE)
        );
        List.of("section Front matter", "section front MATTER", "section Deleted records", "section 7").forEach(
            locator -> assertEquals(List.of(), findings(root, new Cited(suffix, REPORT), locator, GATE), locator)
        );
    }

    /*
     * Headings named the same lead to every section they head, and the locator passes when any of them
     * carries the quote.
     */
    @Test
    void acceptsAnyOfTheSectionsANameHeads(@TempDir Path root) {
        HeadedDocument repeated = new HeadedDocument(
            List.of(
                Map.entry(FIRST, "Part A"), Map.entry(SECOND, "Summary"), Map.entry(PARAGRAPH, "Alpha."),
                Map.entry(FIRST, "Part B"), Map.entry(SECOND, "Summary"), Map.entry(PARAGRAPH, GATE),
                Map.entry(FIRST, "Part C"), Map.entry(PARAGRAPH, GATE), Map.entry(FIRST, "Part D"),
                Map.entry(PARAGRAPH, GATE), Map.entry(FIRST, "Part E"), Map.entry(PARAGRAPH, GATE)
            )
        );
        assertEquals(List.of(), findings(root, new Cited(DOCX, repeated), "section Summary", GATE));
        assertEquals(
            List.of(
                ELSEWHERE.formatted(
                    "section Part A", path(DOCX), "section \"Summary\", section \"Part C\" and section \"Part D\""
                )
            ),
            messages(root, new Cited(DOCX, repeated), "section Part A", GATE)
        );
    }

    /*
     * A word-processed paragraph is a heading by the outline level it or its style names, by a style
     * based on a heading style, or by the built-in name of its style, and a title or a heading style
     * overridden to body text is no heading.
     */
    @Test
    void readsTheHeadingsAWordProcessedDocumentMarks(@TempDir Path root) {
        HeadedDocument styled = new HeadedDocument(
            List.of(
                Map.entry("t", "Title page"), Map.entry(PARAGRAPH, "Before."), Map.entry("d1", "Direct"),
                Map.entry(PARAGRAPH, "Alpha."), Map.entry("h2", "Named"), Map.entry(PARAGRAPH, "Beta."),
                Map.entry("c1", "Chapter one"), Map.entry(PARAGRAPH, "Gamma."), Map.entry("b", "Plain heading"),
                Map.entry(PARAGRAPH, "Delta."), Map.entry("l", "Looped"), Map.entry(PARAGRAPH, "Epsilon."),
                Map.entry("q", "Quiet heading"), Map.entry(PARAGRAPH, "Eta."),
                Map.entry("h3", "Deep"), Map.entry(PARAGRAPH, "Zeta.")
            )
        );
        assertEquals(List.of(), findings(root, new Cited(DOCX, styled), "section Direct", "Beta."));
        assertEquals(List.of(), findings(root, new Cited(DOCX, styled), "section Named", "Beta."));
        assertEquals(List.of(), findings(root, new Cited(DOCX, styled), "section Chapter one", "Epsilon."));
        assertEquals(List.of(), findings(root, new Cited(DOCX, styled), "section Deep", "Zeta."));
        assertEquals(
            List.of(ELSEWHERE.formatted("section Chapter one", path(DOCX), "section \"Named\"")),
            messages(root, new Cited(DOCX, styled), "section Chapter one", "Beta.")
        );
        assertEquals(
            List.of(WHOLE.formatted("section Direct", path(DOCX))),
            messages(root, new Cited(DOCX, styled), "section Direct", "Before.")
        );
        assertEquals(List.of(), findings(root, new Cited(DOCX, styled), "section Title page", "Before."));
        assertEquals(List.of(), findings(root, new Cited(DOCX, styled), "section Plain heading", "Beta."));
        assertEquals(List.of(), findings(root, new Cited(DOCX, styled), "section Chapter one", "Eta."));
        assertEquals(List.of(), findings(root, new Cited(DOCX, styled), "section Quiet heading", "Beta."));
    }

    /*
     * The name of an open-format heading is its text as shown, with no space where a change of format
     * parts a word, and without a note it carries.
     */
    @Test
    void readsTheNameOfAnOpenFormatHeadingAsItIsShown(@TempDir Path root) {
        HeadedDocument formatted = new HeadedDocument(
            List.of(
                Map.entry(FIRST, NOTED),
                Map.entry(PARAGRAPH, GATE), Map.entry(FIRST, "Other"), Map.entry(PARAGRAPH, "Alpha."),
                Map.entry(PARAGRAPH, "Pay<text:span>able</text:span> costs")
            )
        );
        assertEquals(List.of(), findings(root, new Cited(ODT, formatted), "section Payment terms", GATE));
        assertEquals(
            List.of(ELSEWHERE.formatted("section Other", path(ODT), "section \"Payment terms\"")),
            messages(root, new Cited(ODT, formatted), "section Other", GATE)
        );
        assertEquals(List.of(), findings(root, new Cited(ODT, formatted), "section Payable costs", GATE));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            ".docx|section 9.3|Hosting runs in two regions.", ".odt|section 9.3|Hosting runs in two regions.",
            ".docx|section Services|Support answers within a day.", ".docx|sekcja 9.3.|Backups are daily.",
            ".docx|section 9.3(a)|Support answers within a day."
        }
    )
    void readsAClauseTypedAsAPartOfTheNamedOneAsPartOfIt(
        String suffix, String locator, String quote, @TempDir Path root
    ) {
        assertEquals(List.of(), findings(root, new Cited(suffix, CONTRACT), locator, quote));
    }

    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            ".docx|section 9.4|Late fees accrue monthly.", ".odt|section 9.3|Other terms apply.",
            ".docx|section 9.4|Hosting runs in two regions.", ".docx|section 9.3|Fees are due monthly.",
            ".docx|section Fees|Hosting runs in two regions."
        }
    )
    void reportsAClauseOfItsOwnBesideTheNamedOne(String suffix, String locator, String quote, @TempDir Path root) {
        assertEquals(1, findings(root, new Cited(suffix, CONTRACT), locator, quote).size(), locator);
    }

    /*
     * A quote standing both in a sub-clause of the named clause and in another clause is reported.
     */
    @Test
    void reportsAQuoteThatAlsoStandsOutsideTheSubClauses(@TempDir Path root) {
        HeadedDocument contract = new HeadedDocument(
            List.of(
                Map.entry(SECOND, "9.3 Services"), Map.entry(PARAGRAPH, "Alpha."), Map.entry(SECOND, "9.3(a) Hosting"),
                Map.entry(PARAGRAPH, GATE), Map.entry(SECOND, "9.4 Fees"), Map.entry(PARAGRAPH, GATE)
            )
        );
        assertEquals(
            List.of(
                ELSEWHERE.formatted("section 9.3", path(DOCX), "section \"9.3(a) Hosting\" and section \"9.4 Fees\"")
            ),
            messages(root, new Cited(DOCX, contract), "section 9.3", GATE)
        );
    }

    /*
     * The style a tracked change records as the one a paragraph had before is not the paragraph's own.
     */
    @Test
    void readsTheCurrentStyleOfAParagraphWithATrackedStyleChange(@TempDir Path root) {
        HeadedDocument redlined = new HeadedDocument(
            List.of(
                Map.entry(FIRST, "Governing law"), Map.entry(PARAGRAPH, "The law of Poland applies."),
                Map.entry("x", "Former heading text"), Map.entry(PARAGRAPH, "Body after the former heading."),
                Map.entry("y", "New heading"), Map.entry(PARAGRAPH, "Body under the new heading.")
            )
        );
        Cited cited = new Cited(DOCX, redlined);
        assertEquals(List.of(), findings(root, cited, "section Governing law", "Body after the former heading."));
        assertEquals(List.of(), findings(root, cited, "section New heading", "Body under the new heading."));
        assertEquals(
            List.of(ELSEWHERE.formatted("section Governing law", path(DOCX), "section \"New heading\"")),
            messages(root, cited, "section Governing law", "Body under the new heading.")
        );
        assertEquals(List.of(), findings(root, cited, "section Former heading text", "The law of Poland applies."));
    }

    /*
     * A note of an open-format text is written where it is anchored, so it stands in the section of its
     * anchor.
     */
    @Test
    void readsAnOpenFormatNoteInTheSectionOfItsAnchor(@TempDir Path root) {
        HeadedDocument noted = new HeadedDocument(
            List.of(
                Map.entry(FIRST, "Scope"), Map.entry(PARAGRAPH, GATE), Map.entry(FIRST, "Liability"),
                Map.entry(
                    PARAGRAPH, "Liability is capped.<text:note><text:note-citation>1</text:note-citation>"
                        + "<text:note-body><text:p>As amended.</text:p></text:note-body></text:note>"
                )
            )
        );
        Cited cited = new Cited(ODT, noted);
        assertEquals(List.of(), findings(root, cited, "section Liability", "As amended."));
        assertEquals(
            List.of(ELSEWHERE.formatted("section Scope", path(ODT), "section \"Liability\"")),
            messages(root, cited, "section Scope", "As amended.")
        );
    }

    @Test
    void leavesAQuoteInANoteAMissingQuoteAndOtherFormatsToTheirOwnRules(@TempDir Path root) {
        String noting = "The footnote records the gate.";
        String terms = "section Payment terms";
        Cited noted = new Cited(DOCX, new HeadedDocument(REPORT.paragraphs(), noting));
        assertEquals(List.of(), findings(root, noted, terms, noting));
        assertEquals(List.of(), findings(root, new Cited(DOCX, REPORT), terms, "The gate is closed."));
        assertEquals(List.of(), findings(root, new Cited(".odp", REPORT), terms, GATE));
        assertEquals(List.of(), findings(root, new Cited(".odp", REPORT), "section Warranty", GATE));
        String text = QuoteLocatedPdfTest.archived(root, "report.txt", REPORT.word());
        assertEquals(List.of(), QuoteLocatedPdfTest.located(new SourceWorkspace(root), text, "section Warranty", GATE));
    }

    private static List<String> messages(Path root, Cited cited, String locator, String quote) {
        return findings(root, cited, locator, quote).stream().map(Finding::message).toList();
    }

    private static List<Finding> findings(Path root, Cited cited, String locator, String quote) {
        byte[] bytes = DOCX.equals(cited.suffix()) ? cited.document().word() : cited.document().open();
        String archived = QuoteLocatedPdfTest.archived(root, "report" + cited.suffix(), bytes);
        return QuoteLocatedPdfTest.located(new SourceWorkspace(root), archived, locator, quote);
    }

    private static String path(String suffix) {
        return ".adocent/resources/sources/report" + suffix;
    }

    /*
     * A document archived under the name the suffix gives it.
     */
    private record Cited(String suffix, HeadedDocument document) {
    }
}
