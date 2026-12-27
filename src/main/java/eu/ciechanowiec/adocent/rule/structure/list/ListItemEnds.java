package eu.ciechanowiec.adocent.rule.structure.list;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.parse.ListGroup;
import eu.ciechanowiec.adocent.facts.parse.ListMember;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * Where the wording of each list item ends, and whether the fragment-list rule already reports it.
 *
 * <p>The punctuation that closes a list item belongs to the fragment-list rule, which names the
 * comma or the period the item needs. A rule about one punctuation mark reads these ends so that a
 * mark closing an item the fragment-list rule reports gets that one finding, and a mark closing any
 * other item gets the repair a list item needs rather than the repair a sentence needs.
 *
 * @param parsed     the document whose lists are read
 * @param vocabulary the exact names the fragment-list rule keeps capitalized
 */
public record ListItemEnds(ParsedDocument parsed, Vocabulary vocabulary) {

    /**
     * Gives the end of every list item that carries wording on its own line.
     *
     * @return the ends, in the order the groups and their items are read
     */
    public List<End> all() {
        Set<SourceSpan> reported = new GenuineList(this.vocabulary()).findings(this.parsed()).stream()
            .map(Finding::span).collect(Collectors.toUnmodifiableSet());
        List<ListGroup> fragments = GenuineList.bySentences(this.parsed()).getOrDefault(false, List.of());
        return new ListRuns(this.parsed()).all().stream()
            .flatMap(group -> ends(new FragmentList(group, fragments), reported).stream()).toList();
    }

    private static List<End> ends(FragmentList list, Set<SourceSpan> reported) {
        List<ListMember> items = list.group().items();
        return IntStream.range(0, items.size()).boxed().flatMap(
            index -> items.get(index).item().header().stream().map(
                header -> new End(header.span(), list.closes(index), reported.contains(header.span()))
            )
        ).toList();
    }

    /**
     * The end of one list item's own wording.
     *
     * @param span     the wording of the item, whose last line holds its end
     * @param last     whether the item ends its list together with every fragment list around it
     * @param reported whether the fragment-list rule reports the item
     */
    public record End(SourceSpan span, boolean last, boolean reported) {
    }
}
