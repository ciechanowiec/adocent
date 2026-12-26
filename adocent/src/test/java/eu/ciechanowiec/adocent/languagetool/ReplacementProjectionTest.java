package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.document.DocumentParse;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ReplacementProjectionTest {

    private static final Vocabulary NOTHING = new Vocabulary(Set.of());

    private static final String GENERAL = "EN_SIMPLE_REPLACE";

    private static final String AMERICAN = "EN_US_SIMPLE_REPLACE";

    private static final int WORD_COLUMN = 5;

    @ParameterizedTest
    @CsvSource(
        {
            "bussines,business", "bussiness,business", "add-ob,add-on", "add-obs,add-ons",
            "add-om,add-on", "add-oms,add-ons", "aerogrammes,aerograms"
        }
    )
    void projectsEachReviewedGeneralFormAndRetainsItsUpstreamCorrection(
        String written, String corrected, @TempDir Path workspace
    ) {
        assertCorrection(workspace, written, corrected, GENERAL);
    }

    @ParameterizedTest
    @CsvSource({"aeroplane,airplane", "aeroplanes,airplanes"})
    void projectsEachReviewedAmericanFormAndRetainsItsUpstreamCorrection(
        String written, String corrected, @TempDir Path workspace
    ) {
        assertCorrection(workspace, written, corrected, AMERICAN);
    }

    @ParameterizedTest
    @CsvSource({"Bussiness,Business,EN_SIMPLE_REPLACE", "AEROPLANE,AIRPLANE,EN_US_SIMPLE_REPLACE"})
    void retainsUpstreamCaseHandling(String written, String corrected, String parent, @TempDir Path workspace) {
        assertCorrection(workspace, written, corrected, parent);
    }

    @ParameterizedTest
    @CsvSource(
        {
            "conversation rate,EN_SIMPLE_REPLACE_CONVERSATION_RATE",
            "Capital Hill,EN_SIMPLE_REPLACE_CAPITAL_HILL",
            "washing powder,EN_US_SIMPLE_REPLACE_WASHING_POWDER",
            "Sellotape,EN_US_SIMPLE_REPLACE_SELLOTAPE",
            "aide-memoire,EN_DIACRITICS_REPLACE_ORTHOGRAPHY_AIDE_MEMOIRE",
            "part time,EN_COMPOUNDS_PART_TIME"
        }
    )
    @SneakyThrows
    void leavesUnreviewedChildrenUnprojectedEvenWhenTheDefaultEngineMatchesThem(
        String written, String emittedId, @TempDir Path workspace
    ) {
        String sentence = "The " + written + " is ready.";
        assertTrue(
            LanguageToolEngine.startedFor(Language.ENGLISH).check(sentence).stream()
                .anyMatch(match -> match.getRule().getId().equals(emittedId))
        );
        assertEquals(List.of(), replacements(workspace, sentence));
    }

    @Test
    void leavesUnknownAndOrdinaryIdentifiersUnchanged() {
        String future = "EN_SIMPLE_REPLACE_BUSSINESS_NEW";
        assertEquals(future, new ReplacementProjection(future).declaredId());
        assertFalse(new ReplacementProjection(future).selected());
        assertEquals("EN_A_VS_AN", new ReplacementProjection("EN_A_VS_AN").declaredId());
    }

    private static void assertCorrection(Path workspace, String written, String corrected, String parent) {
        List<LanguageToolFinding> mutation = replacements(workspace, "The " + written + " is ready.");
        assertEquals(1, mutation.size());
        LanguageToolFinding finding = mutation.getFirst();
        assertEquals(RuleId.of("LanguageTool", parent), finding.rule());
        assertEquals(corrected, finding.finding().replacement().orElseThrow());
        assertEquals(WORD_COLUMN, finding.finding().span().startColumn());
        assertEquals(WORD_COLUMN + written.length() - 1, finding.finding().span().endColumn());
        assertEquals(List.of(), replacements(workspace, "The " + corrected + " is ready."));
    }

    @SneakyThrows
    private static List<LanguageToolFinding> replacements(Path workspace, String sentence) {
        Path input = workspace.resolve("notes.adoc");
        Files.writeString(input, "= Notes\n\n" + sentence);
        ProjectRepository repository = new ProjectRepository(workspace);
        ParsedDocument document = new DocumentParse(repository, repository.required(input), Language.ENGLISH).parsed();
        return new LanguageToolCheck(document, NOTHING).raised().stream()
            .filter(
                finding -> Set.of(GENERAL, AMERICAN, "EN_DIACRITICS_REPLACE_ORTHOGRAPHY", "EN_COMPOUNDS")
                    .contains(finding.rule().name())
            ).toList();
    }
}
