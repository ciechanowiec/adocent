package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LanguageToolCheckTest {

    private static final String MISSPELLED = "Zzzxqq";

    private static final RuleId SPELLING = RuleId.of("LanguageTool", "MORFOLOGIK_RULE_EN_US");

    private static final RuleId OPENING = RuleId.of("LanguageTool", "UPPERCASE_SENTENCE_START");

    private static final RuleId SUBJECT = RuleId.of("LanguageTool", "ARTICLE_MISSING");

    private static final RuleId REPEATED = RuleId.of("LanguageTool", "DT_DT");

    private static final String MISTYPED = "initializaton";

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    @Test
    void raisesTheFindingOfTheRuleThatObjected(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(workspace, "= Title%n%nThe %s report arrived.%n".formatted(MISSPELLED)), NOTHING
        ).raised();
        assertEquals(List.of(SPELLING), raised.stream().map(LanguageToolFinding::rule).toList());
        assertFalse(raised.getFirst().finding().message().isEmpty());
    }

    @Test
    void placesTheFindingAtTheWordItObjectedTo(@TempDir Path workspace) {
        SourceSpan where = new LanguageToolCheck(
            parsed(workspace, "= Title%n%nThe %s report arrived.%n".formatted(MISSPELLED)), NOTHING
        ).raised().getFirst().finding().span();
        assertEquals(3, where.startLine());
        assertEquals(3, where.endLine());
        assertEquals(5, where.startColumn());
        assertEquals(4 + MISSPELLED.length(), where.endColumn());
    }

    /*
     * A sentence written over two source lines reaches LanguageTool as one folded line, so an
     * offset into it places nothing. The finding is then put at the whole sentence, which is the
     * narrowest place in the sources that is still where the word really is.
     */
    @Test
    void placesTheFindingAtTheWholeSentenceWhenItSpansTwoLines(@TempDir Path workspace) {
        SourceSpan where = new LanguageToolCheck(
            parsed(workspace, "= Title%n%nThe %s report%narrived today.%n".formatted(MISSPELLED)),
            NOTHING
        ).raised().getFirst().finding().span();
        assertEquals(3, where.startLine());
        assertEquals(4, where.endLine());
    }

    @Test
    void raisesNoSpellingFindingForAWordTheVocabularyAccepts(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            new LanguageToolCheck(
                parsed(workspace, "= Title%n%nThe %s report arrived.%n".formatted(MISSPELLED)),
                new Vocabulary(Set.of(MISSPELLED))
            ).raised()
        );
    }

    /*
     * The vocabulary reaches the spelling rule and no other, so a word it accepts is still repeated
     * at the document's peril.
     */
    @Test
    void raisesTheFindingsOfEveryOtherRuleWhateverTheVocabularyAccepts(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(workspace, "= Title%n%nThe %s %s report arrived.%n".formatted(MISSPELLED, MISSPELLED)),
            new Vocabulary(Set.of(MISSPELLED))
        ).raised();
        assertFalse(raised.isEmpty());
        assertTrue(raised.stream().noneMatch(finding -> SPELLING.equals(finding.rule())));
    }

    @Test
    void raisesNothingWhenTheDocumentSaysNothingAnyRuleObjectsTo(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            new LanguageToolCheck(parsed(workspace, "= Title%n%nThe report arrived.%n"), NOTHING)
                .raised()
        );
    }

    /*
     * These rules judge the author's own wording, and monospaced type is not wording the author wrote
     * as prose. The sentence still reaches the engine whole, because a hole where a noun belongs is a
     * fault of the sentence around it, so what the engine says about the markup is dropped afterwards.
     */
    @Test
    void raisesNothingForAWordTheAuthorShowedInMonospacedType(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            new LanguageToolCheck(
                parsed(workspace, "= Title%n%nThe `%s` report arrived.%n".formatted(MISSPELLED)), NOTHING
            ).raised()
        );
    }

    @Test
    void raisesTheFindingOfTheProseAroundTheMarkupItLeftAlone(@TempDir Path workspace) {
        assertEquals(
            List.of(SPELLING),
            new LanguageToolCheck(
                parsed(workspace, "= Title%n%nThe `mvn` %s arrived.%n".formatted(MISSPELLED)), NOTHING
            ).raised().stream().map(LanguageToolFinding::rule).toList()
        );
    }

    /*
     * Text written on the line of a list item continues the wording that introduces it, so how it
     * opens and how it ends are the wording of the list rather than of a sentence of its own.
     */
    @Test
    void raisesNothingAboutHowASentenceOnTheLineOfAListItemOpensOrEnds(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            new LanguageToolCheck(parsed(workspace, "= Title%n%n* the report arrived%n"), NOTHING)
                .raised()
        );
    }

    @Test
    void raisesNothingAboutHowASentenceInATableCellOpensOrEnds(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            new LanguageToolCheck(
                parsed(workspace, "= Title%n%n|===%n|the report arrived%n|===%n"), NOTHING
            ).raised()
        );
    }

    /*
     * Only the shape of the sentence is left unjudged inside a list item. The wording itself is read
     * there as it is read anywhere else.
     */
    @Test
    void raisesTheFindingsOfEveryOtherRuleInsideAListItem(@TempDir Path workspace) {
        assertEquals(
            List.of(SPELLING),
            new LanguageToolCheck(
                parsed(workspace, "= Title%n%n* the %s report arrived%n".formatted(MISSPELLED)), NOTHING
            ).raised().stream().map(LanguageToolFinding::rule).toList()
        );
    }

    /*
     * A subject is what the wording introducing a fragment gives it, so a rule asking the fragment
     * for one of its own asks after a sentence the author never set out to write.
     */
    @Test
    void raisesNothingAboutTheSubjectASentenceInATableCellStates(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            new LanguageToolCheck(
                parsed(workspace, "= Title%n%n|===%n|Worn phrase carrying no information%n|===%n"),
                NOTHING
            ).raised()
        );
    }

    /*
     * A numbered paragraph is written on the line of a list item and opens with a capital letter and
     * ends with a termination mark, which is the shape of a sentence, so it stands on its own too.
     */
    @ParameterizedTest
    @ValueSource(strings = {"Worn phrase carrying no information.", ". Worn phrase carrying no information."})
    void raisesTheSubjectASentenceStatesWhenItsParagraphStandsOnItsOwn(String prose, @TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(workspace, "= Title%n%n%s%n".formatted(prose)), NOTHING
        ).raised();
        assertTrue(raised.stream().anyMatch(finding -> SUBJECT.equals(finding.rule())));
    }

    @Test
    void raisesHowASentenceOpensWhenItsParagraphStandsOnItsOwn(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(workspace, "= Title%n%nthe report arrived.%n"), NOTHING
        ).raised();
        assertTrue(raised.stream().anyMatch(finding -> OPENING.equals(finding.rule())));
    }

    /*
     * A paragraph attached below the line of a list item is a paragraph of its own rather than the
     * wording of the item, so nothing about it is left unjudged.
     */
    @Test
    void raisesHowASentenceOpensInAParagraphAttachedBelowAListItem(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(workspace, "= Title%n%n* one report arrived%n+%nthe second report arrived.%n"),
            NOTHING
        ).raised();
        assertTrue(raised.stream().anyMatch(finding -> OPENING.equals(finding.rule())));
    }

    /*
     * A reference showing no wording of its own shows a reader the words its anchor supplies, so the
     * sentence is read with those words standing in it. A fault lying wholly inside them belongs to
     * the anchor and is reported where the anchor is written rather than once at every reference to
     * it, while a fault reaching into the sentence around them belongs to the reference.
     */
    @Test
    void readsAReferenceShowingNoWordingOfItsOwnAsTheWordsItsAnchorSupplies(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(
                workspace,
                """
                    = Title

                    Consider [[init-resource,an %s resource]] once more.

                    An xref:#init-resource[] matters here.
                    """.formatted(MISTYPED)
            ),
            NOTHING
        ).raised();
        assertEquals(
            Map.of(SPELLING, 3, REPEATED, 5),
            raised.stream()
                .collect(
                    Collectors.toMap(LanguageToolFinding::rule, found -> found.finding().span().startLine())
                )
        );
    }

    /*
     * An anchor renders nothing at the place it is written at, so the wording it declares is neither
     * read as a second statement of the term written after it nor run together with the word that
     * follows it.
     */
    @Test
    void readsPastAnAnchorWrittenInTheMiddleOfASentence(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            new LanguageToolCheck(
                parsed(
                    workspace,
                    """
                        = Title

                        A [[review-step,the review step]]_review step_ reads the sources.

                        . [[numeric-settings,numeric settings]]Every setting takes a positive integer.
                        """
                ),
                NOTHING
            ).raised()
        );
    }

    @Test
    void raisesTheFindingOfTheRuleThatObjectedToAHeading(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(
                workspace,
                "= Title%n%n== The %s Run%n%nThe report arrived.%n".formatted(MISSPELLED)
            ),
            NOTHING
        ).raised();
        SourceSpan where = raised.getFirst().finding().span();
        assertEquals(List.of(SPELLING), raised.stream().map(LanguageToolFinding::rule).toList());
        assertEquals(3, where.startLine());
        assertEquals("== The ".length() + 1, where.startColumn());
        assertEquals("== The ".length() + MISSPELLED.length(), where.endColumn());
    }

    /*
     * A heading names what follows it rather than stating a sentence of its own, so how it opens and
     * how it ends are the wording of a heading and no rule asking after the shape of a sentence is
     * asked of it.
     */
    @Test
    void raisesNothingAboutHowAHeadingOpensOrEnds(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            new LanguageToolCheck(
                parsed(workspace, "= Title%n%n== the report%n%nThe report arrived.%n"), NOTHING
            ).raised()
        );
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path workspace, String prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, prose.formatted());
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
