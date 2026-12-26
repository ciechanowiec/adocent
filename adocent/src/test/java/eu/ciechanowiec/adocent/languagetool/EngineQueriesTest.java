package eu.ciechanowiec.adocent.languagetool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.host.FailedRunException;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A question to a lent engine answers as the engine does, and an engine that cannot read a file the
 * answer needs stops the run with a report of what it was asked about.
 */
class EngineQueriesTest {

    private static final String REPORT = "The engine stopped";

    @Test
    void givesTheAnswerOfTheEngine() {
        assertEquals("answered", EngineQueries.answered(() -> "answered", () -> REPORT));
    }

    @Test
    void stopsTheRunWithTheReportAndTheCauseWhenTheEngineCannotRead() {
        IOException unreadable = new IOException("dictionary missing");
        FailedRunException failed = assertThrows(
            FailedRunException.class, () -> EngineQueries.answered(
                () -> {
                    throw unreadable;
                }, () -> REPORT
            )
        );
        assertEquals(REPORT, failed.getMessage());
        assertSame(unreadable, failed.getCause());
    }

    @Test
    void namesTheLineAndTheFileOfASentenceTheEngineCannotRead() {
        String text = "The gate is open.";
        Sentence sentence = new Sentence(text, new SourceSpan(Path.of("guide.adoc"), 7, 1, 7, text.length()));
        assertEquals(
            "LanguageTool cannot read the sentence at line 7 of guide.adoc", EngineQueries.unread(sentence)
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"recieve", "najemcas"})
    void namesTheWordTheSpellingRuleCannotCheck(String term) {
        assertEquals("LanguageTool cannot check the spelling of " + term, EngineQueries.unchecked(term));
    }
}
