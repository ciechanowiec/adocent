package eu.ciechanowiec.adocent.languagetool.scenario.spelling;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.languagetool.LanguageToolCheck;
import eu.ciechanowiec.adocent.languagetool.LanguageToolFinding;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * A single-word spelling the vocabulary accepts is accepted exactly as written, whether the engine
 * was told it or the finding was dropped afterwards, and every other case of it is still reported.
 * A match carried over a link is checked one shown word at a time, against the vocabulary and the
 * acronyms the document expands.
 */
class VocabularySpellingTest {

    private static final String CAPITALIZED = "Zzzxqq";

    private static final String LOWERCASE = CAPITALIZED.toLowerCase(Locale.ROOT);

    private static final String EXPANDED = "Quick Query Queue (QQQ)";

    private static final String ACRONYM = "QQQ";

    private static final String LINKED = "https://example.com[%s]";

    private static final RuleId SPELLING = RuleId.of("LanguageTool", "MORFOLOGIK_RULE_EN_US");

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    /*
     * A spelling holding an upper-case letter is told to the engine, which skips it as written and
     * objects to it in any other case.
     */
    @Test
    void raisesOnlyTheLowercaseFormOfAWordTheVocabularyAcceptsCapitalized(@TempDir Path workspace) {
        String prefix = "The %s report and the ".formatted(CAPITALIZED);
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(workspace, prefix + LOWERCASE + " report arrived."), new Vocabulary(Set.of(CAPITALIZED))
        ).raised();
        assertEquals(List.of(SPELLING), raised.stream().map(LanguageToolFinding::rule).toList());
        assertEquals(prefix.length() + 1, raised.getFirst().finding().span().startColumn());
    }

    /*
     * An all-lowercase spelling is not told to the engine, so the finding the engine raises about it
     * is dropped afterwards, on the exact comparison.
     */
    @Test
    void raisesNoSpellingFindingForALowercaseWordTheVocabularyAccepts(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            new LanguageToolCheck(
                parsed(workspace, "The %s report arrived.".formatted(LOWERCASE)), new Vocabulary(Set.of(LOWERCASE))
            ).raised()
        );
    }

    /*
     * The engine reads a hyphen as part of a word, so a word a link shows that is joined by a hyphen
     * to the word after the link is matched together with it, and a match reaching out of the words
     * a link shows is carried back over the whole link, address and all. The match then covers masked
     * markup as well as wording, and the wording alone is what is checked against the vocabulary and
     * the expanded acronyms, one word at a time.
     */
    @Test
    void raisesNoSpellingFindingForAnAcceptedWordMatchedOverTheLinkThatShowsIt(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            new LanguageToolCheck(
                parsed(workspace, "The %s-based report arrived.".formatted(LINKED.formatted(LOWERCASE))),
                new Vocabulary(Set.of(LOWERCASE))
            ).raised()
        );
    }

    @Test
    void raisesTheSpellingFindingForAnUnacceptedWordMatchedOverTheLinkThatShowsIt(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(workspace, "The %s-based report arrived.".formatted(LINKED.formatted(LOWERCASE))), NOTHING
        ).raised();
        assertEquals(List.of(SPELLING), raised.stream().map(LanguageToolFinding::rule).toList());
    }

    /*
     * The engine objects to no word written in capitals alone, so an acronym reaches the check only
     * joined to a word the engine objected to, and the expanded acronym is accepted while the
     * unexpanded one is not.
     */
    @Test
    void raisesNoSpellingFindingForAnExpandedAcronymJoinedToAnAcceptedWordALinkShows(@TempDir Path workspace) {
        assertEquals(
            List.of(),
            new LanguageToolCheck(
                parsed(
                    workspace,
                    "The %s arrived.%n%nThe %s-%s report arrived."
                        .formatted(EXPANDED, LINKED.formatted(LOWERCASE), ACRONYM)
                ),
                new Vocabulary(Set.of(LOWERCASE))
            ).raised()
        );
    }

    @Test
    void raisesTheSpellingFindingForAnUnexpandedAcronymJoinedToAnAcceptedWordALinkShows(@TempDir Path workspace) {
        List<LanguageToolFinding> raised = new LanguageToolCheck(
            parsed(workspace, "The %s-%s report arrived.".formatted(LINKED.formatted(LOWERCASE), ACRONYM)),
            new Vocabulary(Set.of(LOWERCASE))
        ).raised();
        assertEquals(List.of(SPELLING), raised.stream().map(LanguageToolFinding::rule).toList());
    }

    @SneakyThrows
    private static ParsedDocument parsed(Path workspace, String prose) {
        Path input = workspace.resolve("README.adoc");
        Files.writeString(input, "= Title%n%n%s%n".formatted(prose));
        ProjectRepository repository = new ProjectRepository(workspace);
        return new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
    }
}
