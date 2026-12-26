package eu.ciechanowiec.adocent.rule.wording;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Shared word analysis retains old lemmas and reads complete technical noun paradigms.
 */
class SupplementedWordReadingsTest {

    private static final WordReadings POLISH = new WordReadings(Language.POLISH);

    @ParameterizedTest
    @CsvSource(
        {
            "HOST, subst:sg:nom:m3, host",
            "host, subst:sg:acc:m3, host",
            "Hosta, subst:sg:gen:m3, host",
            "hosta, subst:sg:acc:m2, host",
            "hostowi, subst:sg:dat:m3, host",
            "hostem, subst:sg:inst:m3, host",
            "hoście, subst:sg:loc:m3, host",
            "hoście, subst:sg:voc:m3, host",
            "hosty, subst:pl:nom:m3, host",
            "hostów, subst:pl:gen:m3, host",
            "hostom, subst:pl:dat:m3, host",
            "hosty, subst:pl:acc:m3, host",
            "hostami, subst:pl:inst:m3, host",
            "hostach, subst:pl:loc:m3, host",
            "hosty, subst:pl:voc:m3, host",
            "Subdomena, subst:sg:nom:f, subdomena",
            "subdomeny, subst:sg:gen:f, subdomena",
            "subdomenie, subst:sg:dat:f, subdomena",
            "subdomenę, subst:sg:acc:f, subdomena",
            "subdomeną, subst:sg:inst:f, subdomena",
            "subdomenie, subst:sg:loc:f, subdomena",
            "subdomeno, subst:sg:voc:f, subdomena",
            "subdomeny, subst:pl:nom:f, subdomena",
            "subdomen, subst:pl:gen:f, subdomena",
            "subdomenom, subst:pl:dat:f, subdomena",
            "subdomeny, subst:pl:acc:f, subdomena",
            "subdomenami, subst:pl:inst:f, subdomena",
            "subdomenach, subst:pl:loc:f, subdomena",
            "subdomeny, subst:pl:voc:f, subdomena",
            "hosta, subst:sg:nom:f, hosta",
            "host, subst:pl:gen:f, hosta",
            "hosty, subst:sg:gen:f, hosta"
        }
    )
    void readsTheCaseNumberGenderAndLemma(String word, String tag, String lemma) {
        assertTrue(POLISH.reads(word, tag, lemma), word);
    }

    @ParameterizedTest
    @ValueSource(strings = {"hostamią", "subdomenowi", "subdomenów", "qxzvbn"})
    void inventsNoReadingsForUnknownForms(String word) {
        assertEquals(List.of(), POLISH.of(word));
    }

    @ParameterizedTest
    @CsvSource(
        {
            "host, subst:sg:gen, host",
            "hosta, subst:sg:nom:m3, host",
            "hostem, subst:sg:gen, host",
            "subdomeny, subst:sg:nom:f, subdomena",
            "subdomenę, subst:sg:gen:f, subdomena"
        }
    )
    void rejectsIncompatibleCasesForKnownForms(String word, String tag, String lemma) {
        assertFalse(POLISH.reads(word, tag, lemma), word);
    }

    @ParameterizedTest
    @ValueSource(strings = {"host", "hosts", "subdomain", "subdomains", "hosta", "hoście"})
    void addsNoPolishNounReadingsToEnglish(String word) {
        assertTrue(
            new WordReadings(Language.ENGLISH).of(word).stream()
                .noneMatch(reading -> WordReadings.tagged(reading, "subst:"))
        );
    }
}
