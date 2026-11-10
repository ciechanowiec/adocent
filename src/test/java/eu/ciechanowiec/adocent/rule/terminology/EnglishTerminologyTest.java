package eu.ciechanowiec.adocent.rule.terminology;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.rule.LanguageText;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * How the abbreviation and word-list rules read an English document.
 *
 * <p>A clipping is matched as a whole word, so the full word and a longer word beginning with the
 * clipping, such as {@code configuration} after {@code config}, stay out of the finding.
 *
 * <p>The word-list entries for software verbs object to the verb only before the software object it
 * acts on, after an optional article or {@code this}: a process, task, job or signal is killed, and a
 * screen or an interface is touched. The same verbs in everyday prose, such as soap that kills germs
 * or a bin with a no-touch lid, stay out of the finding, and so do plural data and a cell phone.
 */
class EnglishTerminologyTest {

    @TempDir
    private Path root;

    @ParameterizedTest
    @ValueSource(strings = {"Change the config before the start.", "Open the conf file.", "Edit the cfg first."})
    void objectsToAClippedWord(String text) {
        assertEquals(
            1, new LanguageText(this.root, Language.ENGLISH).checked(new Abbreviations(new Vocabulary(Set.of())), text)
                .size(), text
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Open the configuration file in the text editor.", "The configurable limit is 40.",
            "The conference starts at noon."
        }
    )
    void acceptsTheFullWord(String text) {
        assertEquals(
            List.of(), new LanguageText(this.root, Language.ENGLISH).checked(
                new Abbreviations(new Vocabulary(Set.of())), text
            ), text
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Start the init container first.", "The init containers run before the app.",
            "Each pod lists its init containers in order."
        }
    )
    void acceptsAClippingInsideADeclaredTerm(String text) {
        Abbreviations rule = new Abbreviations(new Vocabulary(Set.of("init container")));
        assertEquals(List.of(), new LanguageText(this.root, Language.ENGLISH).checked(rule, text), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Run init before the start.", "The init step runs first.", "Init container logs are kept.",
            "Start the init-container first.", "The init step starts the init containers.",
            "The init containers run before init ends."
        }
    )
    void objectsToAClippingOutsideADeclaredTerm(String text) {
        Abbreviations rule = new Abbreviations(new Vocabulary(Set.of("init container")));
        assertEquals(1, new LanguageText(this.root, Language.ENGLISH).checked(rule, text).size(), text);
    }

    /*
     * A file included into the document is read at the lines it was written at, so the term protects
     * its clipping there exactly as in the document itself.
     */
    @Test
    @SneakyThrows
    void readsADeclaredTermInAnIncludedFile() {
        Files.writeString(
            this.root.resolve("part.adoc"), "The init containers run before the app.\n\nThe init step runs first.\n"
        );
        Abbreviations rule = new Abbreviations(new Vocabulary(Set.of("init container")));
        List<Finding> found = new LanguageText(this.root, Language.ENGLISH).checked(
            rule, "The guide opens here.\n\ninclude::part.adoc[]"
        );
        assertEquals(1, found.size());
        assertEquals(Path.of("part.adoc"), found.getFirst().span().path().getFileName());
        assertEquals(3, found.getFirst().span().startLine());
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "To stop the server, kill the process.", "Terminate this job before the upgrade.",
            "The script can abort a task that hangs.", "Send the kill signal to the worker.",
            "Kill the process at once.", "Touch the screen to continue.", "To open the menu, touch a screen icon.",
            "Users touch the interface with one finger.", "Install the app on your smartphone."
        }
    )
    void objectsToASoftwareVerbBeforeWhatItActsOn(String text) {
        WordList rule = new WordList(new Vocabulary(Set.of()));
        assertEquals(1, new LanguageText(this.root, Language.ENGLISH).checked(rule, text).size(), text);
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "Water does not kill germs unless it is hot enough to scald your hands.",
            "Soap and water kill germs on your hands.", "The weeds kill the lawn.",
            "The court may terminate the contract.", "Kill the main process only as a last resort.",
            "The bin has a no-touch lid.", "Do not touch your face.", "Touch the button to continue.",
            "The personal data are processed lawfully.", "Alerts arrive as cell phone text messages."
        }
    )
    void leavesTheSameWordsOutsideSoftwareAlone(String text) {
        WordList rule = new WordList(new Vocabulary(Set.of()));
        assertEquals(List.of(), new LanguageText(this.root, Language.ENGLISH).checked(rule, text), text);
    }
}
