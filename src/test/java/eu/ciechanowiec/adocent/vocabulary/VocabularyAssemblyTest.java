package eu.ciechanowiec.adocent.vocabulary;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/*
 * The vocabularies read here are the ones the JAR really carries, so what these tests hold is the
 * migrated content rather than a sample written for the occasion.
 */
class VocabularyAssemblyTest {

    private static final String NAME = "vocabulary.txt";

    private static final String META = "?*+\\|(){}.^$[]";

    @ParameterizedTest
    @EnumSource(Language.class)
    void carriesTheInternalVocabularyOfEveryLanguage(Language language) {
        assertTrue(new VocabularyAssembly(language, Path.of(NAME)).embedded().contains("OSGi"));
    }

    @Test
    void carriesBothFormsOfTheGeneralNginxArticlePhrase() {
        Set<String> embedded = new VocabularyAssembly(Language.ENGLISH, Path.of(NAME)).embedded();
        assertTrue(embedded.contains("An Nginx"));
        assertTrue(embedded.contains("an Nginx"));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "nonblank", "Nonblank", "multiword", "Multiword", "passthrough", "Passthrough",
            "nonbreaking", "Nonbreaking", "nonfinal", "Nonfinal", "nonquoted", "Nonquoted",
            "requiredness", "Requiredness", "promisor", "Promisor"
        }
    )
    void carriesEnglishTechnicalWordsWithoutFixingTheirCase(String word) {
        Vocabulary embedded = new Vocabulary(new VocabularyAssembly(Language.ENGLISH, Path.of(NAME)).embedded());
        assertTrue(embedded.accepts(word));
        assertFalse(embedded.fixes(word));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "nonblank", "Nonblank", "multiword", "Multiword", "passthrough", "Passthrough",
            "nonbreaking", "Nonbreaking", "nonfinal", "Nonfinal", "nonquoted", "Nonquoted",
            "requiredness", "Requiredness", "promisor", "Promisor"
        }
    )
    void leavesEnglishTechnicalWordsOutOfThePolishVocabulary(String word) {
        Set<String> embedded = new VocabularyAssembly(Language.POLISH, Path.of(NAME)).embedded();
        assertFalse(embedded.contains(word));
    }

    @ParameterizedTest
    @ValueSource(
        strings = {
            "i-węzeł", "i-węzła", "i-węzłowi", "i-węzłem", "i-węźle",
            "i-węzły", "i-węzłów", "i-węzłom", "i-węzłami", "i-węzłach",
            "I-węzeł", "I-węzła", "I-węzłowi", "I-węzłem", "I-węźle",
            "I-węzły", "I-węzłów", "I-węzłom", "I-węzłami", "I-węzłach"
        }
    )
    void acceptsPolishFilesystemInflectionsWithoutFixingTheirCase(String word) {
        Vocabulary embedded = new Vocabulary(new VocabularyAssembly(Language.POLISH, Path.of(NAME)).embedded());
        assertTrue(embedded.accepts(word));
        assertFalse(embedded.fixes(word));
        assertFalse(new VocabularyAssembly(Language.ENGLISH, Path.of(NAME)).embedded().contains(word));
    }

    @ParameterizedTest
    @ValueSource(strings = {"i-węźła", "i-węzełów", "i-węzłamiq", "qxzvbn"})
    void leavesMalformedFilesystemTermsOutsideTheVocabulary(String word) {
        Vocabulary embedded = new Vocabulary(new VocabularyAssembly(Language.POLISH, Path.of(NAME)).embedded());
        assertFalse(embedded.accepts(word));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void carriesTheMebibyteSymbolWithFixedCaseInEveryLanguage(Language language) {
        Vocabulary embedded = new Vocabulary(new VocabularyAssembly(language, Path.of(NAME)).embedded());
        assertTrue(embedded.accepts("MiB"));
        assertTrue(embedded.fixes("MiB"));
        assertFalse(embedded.accepts("miB"));
    }

    @ParameterizedTest
    @EnumSource(Language.class)
    void carriesTheOperatingSystemNameWithItsFixedCaseInEveryLanguage(Language language) {
        Vocabulary embedded = new Vocabulary(new VocabularyAssembly(language, Path.of(NAME)).embedded());
        assertTrue(embedded.accepts("macOS"));
        assertTrue(embedded.fixes("macOS"));
        assertFalse(embedded.accepts("macos"));
        assertFalse(embedded.accepts("MacOS"));
    }

    @Test
    void addsTheTermsTheProjectVocabularyWrites(@TempDir Path workspace) {
        Vocabulary assembled = new VocabularyAssembly(
            Language.ENGLISH, written(workspace, "Morfologik\n")
        ).assembled();
        assertTrue(assembled.accepts("Morfologik"));
        assertTrue(assembled.accepts("OSGi"));
    }

    @Test
    void addsBothCasesOfABracketedTerm(@TempDir Path workspace) {
        Vocabulary assembled = new VocabularyAssembly(
            Language.ENGLISH, written(workspace, "[Ss]ubcommand\n")
        ).assembled();
        assertTrue(assembled.accepts("Subcommand"));
        assertTrue(assembled.accepts("subcommand"));
    }

    @Test
    void addsAnExactMultiwordProjectName(@TempDir Path workspace) {
        Vocabulary assembled = new VocabularyAssembly(
            Language.ENGLISH, written(workspace, "Really Simple Security\n")
        ).assembled();
        assertTrue(assembled.names().contains("Really Simple Security"));
    }

    /*
     * A vocabulary is compared by equality, so a term left in the regular expression syntax the
     * files were migrated from would accept the characters it is written in and no word at all.
     * The syntax admits such a term, which is why the carried files are held to the narrower rule
     * here: the migration is something the build checks rather than something a reader trusts.
     */
    @ParameterizedTest
    @EnumSource(Language.class)
    void leavesNoTermInTheSyntaxTheFilesWereMigratedFrom(Language language) {
        Set<String> carried = new VocabularyAssembly(language, Path.of(NAME)).embedded();
        assertFalse(carried.isEmpty());
        assertTrue(
            carried.stream()
                .flatMapToInt(String::chars)
                .noneMatch(character -> META.indexOf(character) >= 0),
            carried::toString
        );
    }

    @SneakyThrows
    private static Path written(Path workspace, CharSequence content) {
        return Files.writeString(workspace.resolve(NAME), content);
    }
}
