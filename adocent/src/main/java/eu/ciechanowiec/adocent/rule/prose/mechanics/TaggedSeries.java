package eu.ciechanowiec.adocent.rule.prose.mechanics;

import eu.ciechanowiec.adocent.rule.prose.grammar.TaggedToken;
import eu.ciechanowiec.adocent.rule.prose.grammar.TaggedWording;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * A sentence that ends in an apparent series, with the grammatical readings of its words.
 *
 * <p>The sentence is read whole, because the engine narrows the readings of a word by the words around
 * it. The readings are then divided at the commas, as the words are.
 *
 * @param before the sentence up to its last conjunction
 * @param after  the conjunction and the words after it
 */
record TaggedSeries(String before, String after) {

    private static final Pattern SPACES = Pattern.compile("\\s+");

    private static final String COMMA = ",";

    private static final String END = "SENT_END";

    private static final Set<String> CONJUNCTION = Set.of("CC");

    /**
     * Divides a text at the commas between its parts.
     *
     * @param text the text to divide
     * @return the parts, without the commas
     */
    static List<String> divided(String text) {
        return List.of(text.split(COMMA, -1));
    }

    /**
     * Gives the words before one comma of the sentence, to be judged as the first item of the series.
     *
     * @param place the zero-based place of the words among the parts the commas divide
     * @return the judged words, or nothing where the engine divides the sentence otherwise
     */
    Optional<SeriesOpening> opening(int place) {
        List<String> written = divided(this.before());
        List<List<TaggedToken>> parts = this.parts();
        List<TaggedToken> closing = parts.getLast();
        return IntStream.range(1, closing.size() - 1)
            .filter(_ -> parts.size() == written.size())
            .filter(at -> CONJUNCTION.equals(closing.get(at).tags()))
            .mapToObj(at -> judged(written, parts, place, at))
            .findFirst();
    }

    private static SeriesOpening judged(
        List<String> written, List<List<TaggedToken>> parts, int place, int conjunction
    ) {
        List<TaggedToken> closing = parts.getLast();
        List<SeriesPart> items = new ArrayList<>();
        IntStream.range(place, parts.size() - 1).forEach(at -> items.add(part(written.get(at), parts.get(at))));
        items.add(part("", closing.subList(0, conjunction)));
        SeriesPart last = part("", closing.subList(conjunction + 1, closing.size()));
        boolean several = items.size() > 2
            && items.subList(1, items.size() - 1).stream().map(SeriesPart::clause).noneMatch(SeriesClause::predicated);
        boolean named = place == 1 && !parts.getFirst().isEmpty()
            && part(written.getFirst(), parts.getFirst()).naming();
        return new SeriesOpening(
            new SeriesIntroduction(items.getFirst(), items.get(1), last, place == 0), named, several
        );
    }

    private static SeriesPart part(String written, List<TaggedToken> tokens) {
        return SeriesPart.of(List.of(SPACES.split(written.strip())), tokens);
    }

    private List<List<TaggedToken>> parts() {
        List<List<TaggedToken>> parts = new ArrayList<>();
        parts.add(new ArrayList<>());
        for (TaggedToken token : TaggedWording.tokens(this.before() + this.after() + ".")) {
            if (token.tags().contains(COMMA)) {
                parts.add(new ArrayList<>());
            } else if (!token.tagged(END)) {
                parts.getLast().add(token);
            }
        }
        return parts;
    }
}
