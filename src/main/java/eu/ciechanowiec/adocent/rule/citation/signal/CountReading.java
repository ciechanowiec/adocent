package eu.ciechanowiec.adocent.rule.citation.signal;

import eu.ciechanowiec.adocent.facts.Language;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * Complete quantities read in one language while retaining boundaries visible in either language.
 *
 * <p>Unknown or mixed constructions are never accepted as a supported prefix. Independent digit
 * columns and ordinary enumerations remain separate, while a compound's components stay together.
 *
 * @param text         the source wording to read
 * @param language     the language whose number forms are interpreted
 * @param decimalComma whether an ambiguous comma in authored prose is a decimal separator
 */
public record CountReading(String text, Language language, boolean decimalComma) {

    /**
     * Reads every complete quantity the text holds.
     *
     * @return the quantities, in the order the text writes them
     */
    public List<CountMatch> matches() {
        String masked = new NumericCountWording(this.text(), this.decimalComma()).masked();
        List<CountToken> tokens = new CountTokens(masked).all();
        List<CountMatch> found = new ArrayList<>();
        int index = 0;
        while (index < tokens.size()) {
            CountToken token = tokens.get(index);
            int end = token.numeric() ? this.end(tokens, index) : index + 1;
            this.match(tokens.subList(index, end)).ifPresent(found::add);
            index = end;
        }
        return List.copyOf(found);
    }

    private int end(List<CountToken> tokens, int start) {
        int end = start + 1;
        while (end < tokens.size() && this.connected(tokens, end) && this.continued(tokens, end)) {
            end++;
        }
        return end;
    }

    private boolean continued(List<CountToken> tokens, int index) {
        CountToken next = tokens.get(index);
        boolean digits = next.kind(CountWord.Kind.DIGITS) && tokens.get(index - 1).kind(CountWord.Kind.DIGITS);
        boolean component = next.numeric() && !digits;
        return component || this.joined(tokens, index);
    }

    private boolean connected(List<CountToken> tokens, int index) {
        String gap = this.text().substring(tokens.get(index - 1).end(), tokens.get(index).offset());
        return gap.matches("[\\h\\n\\r]+|-");
    }

    private boolean joined(List<CountToken> tokens, int index) {
        CountToken before = tokens.get(index - 1);
        boolean expandable = before.kind(CountWord.Kind.SCALE) || before.kind(CountWord.Kind.HUNDRED_FACTOR);
        boolean joining = tokens.get(index).kind(CountWord.Kind.JOIN) && index + 1 < tokens.size();
        return expandable && joining && this.joinableTail(tokens, index);
    }

    private boolean joinableTail(List<CountToken> tokens, int index) {
        List<CountWord> prefix = tokens.get(index - 1).word(Language.ENGLISH).stream().toList();
        if (prefix.isEmpty() || !this.connected(tokens, index + 1)) {
            return false;
        }
        List<CountToken> tail = tokens.subList(index + 1, this.numericEnd(tokens, index + 1));
        List<CountWord> words = tail.stream().flatMap(token -> token.word(Language.ENGLISH).stream()).toList();
        return words.size() == tail.size() && new CountExpression(lowerGroup(words, prefix.getFirst())).value()
            .filter(value -> value.compareTo(prefix.getFirst().value()) < 0).isPresent();
    }

    private int numericEnd(List<CountToken> tokens, int start) {
        int end = start;
        while (end < tokens.size() && this.connected(tokens, end) && tokens.get(end).numeric()) {
            end++;
        }
        return end;
    }

    private static List<CountWord> lowerGroup(List<CountWord> words, CountWord previous) {
        int scale = previous.kind() == CountWord.Kind.HUNDRED_FACTOR
            ? IntStream.range(0, words.size()).filter(index -> words.get(index).kind() == CountWord.Kind.SCALE)
                .filter(index -> words.get(index).value().compareTo(previous.value()) > 0)
                .findFirst().orElse(words.size())
            : words.size();
        return words.subList(0, scale);
    }

    private Optional<CountMatch> match(List<CountToken> tokens) {
        CountToken first = tokens.getFirst();
        if (first.word(this.language()).filter(word -> word.kind() == CountWord.Kind.BOTH).isPresent()) {
            return Optional.of(
                new CountMatch(new SignalMatch("scope:both", first.offset(), first.end() - first.offset()), true)
            );
        }
        boolean present = tokens.stream().anyMatch(token -> token.numeric() && token.word(this.language()).isPresent());
        return present ? this.quantity(tokens) : Optional.empty();
    }

    private Optional<CountMatch> quantity(List<CountToken> tokens) {
        int start = tokens.getFirst().offset();
        int end = tokens.getLast().end();
        boolean spelled = tokens.stream().anyMatch(token -> !token.kind(CountWord.Kind.DIGITS));
        CountContext context = new CountContext(this.text());
        if (spelled && context.modifier(start, end)) {
            return Optional.empty();
        }
        String qualification = context.qualification(start, end);
        String opaque = ("count:?" + this.language().label() + ":" + qualification
            + this.text().substring(start, end)).replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        String identity = qualification.isEmpty() ? this.value(tokens).orElse(opaque) : opaque;
        return Optional.of(new CountMatch(new SignalMatch(identity, start, end - start), spelled));
    }

    private Optional<String> value(List<CountToken> tokens) {
        List<CountWord> words = tokens.stream().flatMap(token -> token.word(this.language()).stream()).toList();
        return words.size() == tokens.size() ? new CountExpression(words).value().map(value -> "count:" + value)
            : Optional.empty();
    }
}
