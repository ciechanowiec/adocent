package eu.ciechanowiec.adocent.rule.prose;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.host.CarriedDirectory;
import eu.ciechanowiec.adocent.host.CarriedResource;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * What every corpus the JAR carries has to hold for the rules built on it to mean anything.
 *
 * <p>A corpus is data rather than code, so nothing about it is checked by the compiler. Three things
 * about one would go unnoticed until a document met them. A blank line joins the alternation as a
 * branch matching the empty string and objects to every line there is. An entry that is not a valid
 * expression fails the first time the rule reading it is built. A corpus with nothing in it matches
 * everything a rule was meant to leave alone.
 */
class ProseCorpusTest {

    private static final String DIRECTORY = "/rule/prose";

    private static final String SUFFIX = ".txt";

    private static final int CORPORA = 33;

    @Test
    void carriesNoBlankEntryInAnyCorpus() {
        assertEquals(List.of(), blank());
    }

    @Test
    void readsEveryCorpusAsAnExpressionThatCompiles() {
        names().forEach(name -> assertTrue(ProseCorpus.words(name).pattern().contains("|"), name));
    }

    @Test
    void readsEveryCorpusIntoAShapeOfItsOwnAndCaseForCase() {
        names().forEach(
            name -> {
                Pattern shaped = ProseCorpus.shaped("^(?:%s)$", name);
                assertTrue(shaped.pattern().startsWith(ProseCorpus.CASELESS + "^"), name);
                assertFalse(ProseCorpus.cased(name).pattern().isBlank(), name);
            }
        );
    }

    @Test
    void carriesEveryCorpusTheRulesOfTheGroupAskFor() {
        assertEquals(CORPORA, names().size());
        names().forEach(name -> assertFalse(new ProseCorpus(name).entries().isEmpty(), name));
    }

    private static List<String> blank() {
        return names().stream()
            .filter(name -> new ProseCorpus(name).entries().stream().anyMatch(String::isBlank))
            .toList();
    }

    private static List<String> names() {
        return new CarriedDirectory(DIRECTORY).files(SUFFIX).stream()
            .map(CarriedResource::path)
            .map(path -> path.substring(DIRECTORY.length() + 1, path.length() - SUFFIX.length()))
            .toList();
    }
}
