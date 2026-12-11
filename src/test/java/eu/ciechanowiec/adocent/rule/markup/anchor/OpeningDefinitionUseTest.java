package eu.ciechanowiec.adocent.rule.markup.anchor;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * The case of a defined name whose definition opens its sentence, settled by the uses of the name.
 */
class OpeningDefinitionUseTest {

    private static final Vocabulary EMPTY = new Vocabulary(Set.of());

    @TempDir
    private Path root;

    /*
     * A definition opening its sentence leaves the case of its first letter to the uses of its name
     * inside sentences. The case they write more often is the name's, and lowercase wins a tie. A name
     * the dictionary knows only as a name and a definition inside its sentence keep their written case.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "POLISH|[[klient]]_Klient_ to osoba kupująca towar.|Klient,Klient,Klient|0",
            "POLISH|[[klient]]_Klient_ to osoba kupująca towar.|klient,klient|0",
            "POLISH|[[klient]]_Klient_ to osoba kupująca towar.|Klient,Klient,klient|1",
            "POLISH|[[klient]]_Klient_ to osoba kupująca towar.|klient,klient,Klient|1",
            "POLISH|[[klient]]_Klient_ to osoba kupująca towar.|Klient,klient|1",
            "POLISH|[[klient]]_Warszawa_ to miasto stołeczne.|warszawa,warszawa|2",
            "ENGLISH|A [[klient]]_customer_ is a person buying goods.|Customer,Customer|2",
            "ENGLISH|[[klient]]_Customer_ is a person buying goods.|Customer,Customer,Customer|0",
            "ENGLISH|[[klient]]_Customer_ is a person buying goods.|customer,customer|0",
            "ENGLISH|[[klient]]_Customer_ is a person buying goods.|Customer,Customer,customer|1",
            "ENGLISH|[[klient]]_Customer_ is a person buying goods.|Customer,customer|1"
        }
    )
    void settlesTheCaseOfADefinitionOpeningItsSentenceByItsUses(
        Language language, String definition, String uses, int expected
    ) {
        String sentence = language == Language.POLISH ? "Zamówienie składa xref:#klient[%s]."
            : "The order comes from the xref:#klient[%s].";
        String body = Stream.concat(Stream.of(definition), Stream.of(uses.split(",")).map(sentence::formatted))
            .collect(Collectors.joining("\n\n"));
        List<Finding> found = new DefinitionUse(EMPTY).findings(DefinitionUseTest.parsed(this.root, body, language));
        assertEquals(expected, found.size(), found.toString());
    }

    /*
     * A use opening its sentence shows the case of its position, so two of them written with a capital
     * leave a single lowercase use inside a sentence to settle the name.
     */
    @ParameterizedTest
    @CsvSource(
        delimiter = '|',
        value = {
            "POLISH|xref:#klient[Klient] płaci.|Zamówienie składa xref:#klient[klient].|0",
            "POLISH|Zamówienie składa xref:#klient[Klient].|Zamówienie składa xref:#klient[klient].|1",
            "ENGLISH|xref:#klient[Customer] pays.|The order comes from the xref:#klient[customer].|0",
            "ENGLISH|The order comes from the xref:#klient[Customer].|"
                + "The order comes from the xref:#klient[customer].|1"
        }
    )
    void countsNoUseOpeningItsSentence(
        Language language, String repeated, String inside, int expected
    ) {
        String definition = language == Language.POLISH ? "[[klient]]_Klient_ to osoba kupująca towar."
            : "[[klient]]_Customer_ is a person buying goods.";
        String body = String.join("\n\n", definition, repeated, repeated, inside);
        List<Finding> found = new DefinitionUse(EMPTY).findings(DefinitionUseTest.parsed(this.root, body, language));
        assertEquals(expected, found.size(), found.toString());
    }
}
