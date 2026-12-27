package eu.ciechanowiec.adocent.languagetool.scenario.english;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.RuleId;
import java.nio.file.Files;
import java.nio.file.Path;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Possessive {@code its} wording and contraction errors around the upstream rule's boundaries.
 */
class PossessiveItsTest {

    private static final RuleId RULE = RuleId.of("LanguageTool", "ITS_TO_IT_S");

    private static final RuleId CONTRACTION = RuleId.of("LanguageTool", "IT_IS");

    /*
     * The reading room's header from the report. The chunker the upstream rule follows reads a whole
     * sentence, so whether it fires depends on words far from its, and the report's lines are kept
     * whole.
     */
    private static final Path ROOM = Path.of("src/test/resources/reading-room/header.en.adoc");

    @Test
    void acceptsThePossessiveBeforeALongList(@TempDir Path workspace) {
        assertEquals(0, findings(workspace, "The club puts its long list into the portal."));
        assertEquals(0, findings(workspace, "The club puts its long\nlist into the portal."));
        assertEquals(0, findings(workspace, "The club puts its data into the portal."));
    }

    @Test
    void omitsAPossessiveBeforeANounSubtype(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                "With its vulnerability scanner off, the plugin establishes no active check."
            )
        );
    }

    @Test
    void omitsItsOwnEvenWhenFootnoteMarkupChangesTheChunk(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                "The server keeps a schedule of its own.footnote:evidence[Supporting evidence.]"
            )
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "The parse binds each candidate to an outer item and its directly attached description list.",
            "The rule reads the record or its attached description list.",
            "The package carries the notice in its clearly named notice zone."
        }
    )
    void omitsACoordinatedOrAdverbModifiedPossessive(String prose, @TempDir Path workspace) {
        assertEquals(0, findings(workspace, prose));
    }

    @ParameterizedTest
    @ValueSource(strings = "The run stopped and its directly finished.")
    void retainsAContractionNoNounFollows(String prose, @TempDir Path workspace) {
        assertEquals(1, findings(workspace, prose));
    }

    /*
     * The engine reads this one sentence as several, so a place given in the checked text has to be
     * moved into the engine's sentence before it finds the token after its.
     */
    @Test
    void omitsItsOwnInALaterSentenceOfTheCheckedText(@TempDir Path workspace) {
        assertEquals(
            0,
            findings(
                workspace,
                "In a Polish document, `Prose.BuriedVerb` checks a light verb followed directly by the "
                    + "noun that names its action: [.lang-pl]_dokonać_ or [.lang-pl]_dokonywać_, "
                    + "[.lang-pl]_przeprowadzić_ or [.lang-pl]_przeprowadzać_, [.lang-pl]_podjąć_ or "
                    + "[.lang-pl]_podejmować_, and [.lang-pl]_wykonać_ or [.lang-pl]_wykonywać_, each paired "
                    + "with its own nouns, as in [.lang-pl]_dokonać analizy_ for [.lang-pl]_przeanalizować_ and "
                    + "[.lang-pl]_podjąć decyzję_ for [.lang-pl]_zdecydować_."
            )
        );
    }

    @Test
    void retainsTheGenuineContractionPatterns(@TempDir Path workspace) {
        assertEquals(
            4,
            findings(
                workspace,
                """
                    If you don't understand it, its because you missed the context.

                    I have to do laundry while its still sunny.

                    In a village its impossible.

                    I enjoy skiing, but its just not my cup of tea.
                    """
            )
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            ". The back button then leads to `/en/atlas`. Its recorded shelf matches the reader.",
            ". The back button then leads to `/en/atlas`. Its recorded shelf, `none`, and its branch segment, `en`,"
                + " both differ from `tr`.",
            ". The back button then leads to `/en/atlas`. Its xref:#shelf-mark[recorded shelf], `none`, and its"
                + " branch segment, `en`, both differ from `tr`.",
            ". To correct the entry, the Catalog uses `location.replace()` to load the address with the content"
                + " language of the language cookie as its content-language segment, so the corrected page takes the"
                + " place of the entry.",
            ". To correct the entry, the Website uses `location.replace()` to load the address with the content"
                + " language of the reader card as its content-language segment, so the corrected page takes the place"
                + " of the entry.",
            ". To correct the record, the Website uses `location.replace()` to load the address with the content"
                + " language of the language cookie as its content-language segment, so the corrected page takes the"
                + " place of the record.",
            ". To correct the entry, the Website uses `swap()` to load the address with the content language of the"
                + " language cookie as its content-language segment, so the corrected page takes the place of the"
                + " entry.",
            ". To correct the entry, the Website loads the address with the content language of the language cookie"
                + " as its content-language segment."
        }
    )
    void acceptsThePossessiveBeforeANounPhraseInTheReadingRoom(String line, @TempDir Path workspace) {
        assertEquals(0, room(workspace, RULE, line));
    }

    @ParameterizedTest
    @ValueSource(strings = {". Its a quiet room.", ". Its been a week."})
    void retainsAContractionInTheReadingRoom(String line, @TempDir Path workspace) {
        assertEquals(1, room(workspace, CONTRACTION, line));
    }

    /*
     * A noun phrase followed directly by its finite verb: a plural head, a compound head before a
     * modal verb, and a hyphenated modifier.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "Its recorded shelves match the reader.",
            "Its stored shelf mark can match the reader.",
            "Its recorded content-language segment matches the reader.",
            "Its branch-code segment differs from the shelf."
        }
    )
    void acceptsAPossessivePhraseItsFiniteVerbFollows(String prose, @TempDir Path workspace) {
        assertEquals(0, findings(workspace, prose));
    }

    /*
     * A proper noun after a participle names what the participle reports, and a participle no noun
     * follows leaves the contraction possible.
     */
    @ParameterizedTest
    @ValueSource(strings = {"Its called Atlas by the readers.", "Its finished now."})
    void retainsAContractionBeforeAParticipleNoCommonNounFollows(String prose, @TempDir Path workspace) {
        assertEquals(1, findings(workspace, prose));
    }

    /*
     * The tagger gives a comparative a tag of its own and often the reading of an adverb or a verb as
     * well. The sentence before each phrase is part of the case, because the chunker reads it too.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "Its lower part shows the shelves.",
            "Its higher part shows the shelves.",
            "Its earlier part shows the shelves.",
            "Its later shelves match the reader.",
            "Its further limit applies here.",
            "Its left section holds the books.",
            "Its right end reaches the wall.",
            "Its first part shows the shelves.",
            "The label stands in its further limit.",
            "The pump rests on its lower right side.",
            "The label stands on its right part.",
            "Its late part shows the shelves."
        }
    )
    void acceptsAPossessiveBeforeAComparedOrPlacedNoun(String prose, @TempDir Path workspace) {
        assertEquals(0, findings(workspace, "The drawing shows both cabinets. " + prose));
    }

    /*
     * An adverb after the comparative leaves only the contraction, also where the word can be a noun.
     */
    @ParameterizedTest
    @ValueSource(
        strings = {
            "Its higher now.",
            "The pump stopped, and its higher now.",
            "The pump stopped, and its slow now.",
            "Its left open.",
            "Its right now.",
            "Its left marks on the wall.",
            "Its left lock files on the disk.",
            "Its left files open.",
            "Its right time to leave.",
            "The pump is old, and its less work.",
            "The pump is old, and its just part of the job."
        }
    )
    void retainsAContractionBeforeAComparedOrPlacedWord(String prose, @TempDir Path workspace) {
        assertEquals(1, findings(workspace, "The drawing shows both cabinets. " + prose));
    }

    /*
     * Another upstream rule reads the comparison, and it stays in force.
     */
    @ParameterizedTest
    @ValueSource(strings = {"Its lower than the limit.", "Its later than noon.", "Its larger than the box."})
    void retainsAContractionBeforeAComparison(String prose, @TempDir Path workspace) {
        RuleId comparison = RuleId.of("LanguageTool", "IT_IS_2");
        assertEquals(1, new EnglishFindings(workspace, comparison).count("The drawing shows both cabinets. " + prose));
    }

    @SneakyThrows
    private static long room(Path workspace, RuleId rule, String line) {
        return new EnglishFindings(workspace, rule).countWhole(Files.readString(ROOM) + line + "\n");
    }

    private static long findings(Path workspace, String prose) {
        return new EnglishFindings(workspace, RULE).count(prose);
    }
}
