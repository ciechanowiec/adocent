package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.notation.LegalSourceCatalog;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.List;
import java.util.Locale;
import java.util.regex.MatchResult;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * One catalogued form or proper title head, matched through dictionary lemmas.
 *
 * @param lemma  the form's dictionary wording
 * @param proper whether its opening word keeps a capital
 */
record ActHead(String lemma, boolean proper) {

    static List<ActHead> all() {
        Stream<ActHead> forms = LegalSourceCatalog.forms().stream()
            .filter(form -> List.of("source.type.polishAct", "source.type.euAct").contains(form.type()))
            .map(form -> new ActHead(form.lemma(), "proper".equals(form.letterCase())));
        return Stream.concat(forms, LegalSourceCatalog.titleHeads().stream().map(head -> new ActHead(head, true)))
            .distinct().toList();
    }

    boolean matches(List<MatchResult> words, int at) {
        List<String> lemmas = this.words();
        return at + lemmas.size() <= words.size() && IntStream.range(0, lemmas.size())
            .allMatch(index -> same(words.get(at + index).group(), lemmas.get(index)));
    }

    List<String> words() {
        return List.of(this.lemma().split(" "));
    }

    private static boolean same(String written, String expected) {
        String lowered = expected.toLowerCase(Locale.ROOT);
        WordReadings readings = new WordReadings(Language.POLISH);
        List<String> expectedLemmas = readings.of(expected).stream().map(WordReadings::lemma).toList();
        return written.equalsIgnoreCase(expected) || readings.of(written).stream()
            .map(WordReadings::lemma).anyMatch(
                lemma -> lemma.equalsIgnoreCase(lowered) || expectedLemmas.contains(lemma)
            );
    }
}
