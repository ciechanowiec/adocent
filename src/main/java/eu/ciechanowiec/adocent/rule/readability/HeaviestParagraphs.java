package eu.ciechanowiec.adocent.rule.readability;

import eu.ciechanowiec.adocent.facts.Paragraph;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * The fewest paragraphs without which a document-wide measure would come within its cap.
 *
 * <p>A mean or an index of the whole document has no one place in the sources, so a finding on the
 * document title leaves the writer to guess which passage to change. The paragraphs are therefore
 * taken one at a time, each time the paragraph without which the measure of the rest falls lowest,
 * until the rest is within the cap. The first paragraph written wins a tie, and a paragraph holding
 * no word is never taken, because there is nothing in it to shorten.
 *
 * @param <T>        the kind of measurement
 * @param paragraphs the paragraphs of the document, in the order they are written
 * @param tallies    the measurement of each paragraph, in the same order
 */
record HeaviestParagraphs<T extends Tally<T>>(List<Paragraph> paragraphs, List<T> tallies) {

    /**
     * Copies both lists so that the selection reads the paragraphs it was given.
     */
    HeaviestParagraphs {
        paragraphs = List.copyOf(paragraphs);
        tallies = List.copyOf(tallies);
    }

    /**
     * Selects the paragraphs that hold the measure of the document above its cap.
     *
     * @param whole the measurement of the whole document
     * @param cap   the highest figure the rule allows
     * @return the selected paragraphs, in the order they are written
     */
    List<Paragraph> above(T whole, int cap) {
        Set<Integer> taken = new HashSet<>();
        T rest = whole;
        Optional<Integer> heaviest = this.heaviest(rest, taken, cap);
        while (heaviest.isPresent()) {
            taken.add(heaviest.get());
            rest = rest.without(this.tallies().get(heaviest.get()));
            heaviest = this.heaviest(rest, taken, cap);
        }
        return taken.stream().sorted().map(this.paragraphs()::get).toList();
    }

    private Optional<Integer> heaviest(T rest, Set<Integer> taken, int cap) {
        if (rest.empty() || !new RoundedMean(rest.value()).above(cap)) {
            return Optional.empty();
        }
        return IntStream.range(0, this.tallies().size())
            .filter(position -> !taken.contains(position) && !this.tallies().get(position).empty())
            .boxed()
            .min(Comparator.comparingDouble(position -> rest.without(this.tallies().get(position)).value()));
    }
}
