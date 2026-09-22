package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.Paragraph;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.CapitalizedWord;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Conservative formatting checks for colon-introduced or comma-shaped fragment lists.
 *
 * <p>Ordinary numbered paragraphs remain prose. Lowercase clauses with fragment punctuation are
 * deliberately not classified by grammar: this rule checks observable structure and word case.
 *
 * @param vocabulary the spellings whose capitalization belongs to the document
 */
record GenuineList(Vocabulary vocabulary) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return StructureReading.rule("GenuineList");
    }

    @Override
    public List<Finding> findings(Document document) {
        List<ListRun> runs = new ListRuns(document).all();
        Set<LinePlace> introductions = runs.stream().flatMap(run -> run.introduction().stream())
            .map(line -> LinePlace.of(line.written())).collect(Collectors.toUnmodifiableSet());
        ListWording wording = new ListWording(document, introductions);
        Set<LinePlace> quoted = wording.quoted();
        CapitalizedWord capital = new CapitalizedWord(document.language(), this.vocabulary());
        return runs.stream()
            .filter(run -> !quoted.contains(LinePlace.opening(run.items().getFirst().span())))
            .filter(run -> candidate(run, wording))
            .flatMap(run -> inRun(run, wording, capital, quoted))
            .distinct()
            .toList();
    }

    private static boolean introduced(ListRun run) {
        return run.introduction().filter(line -> line.worded().endsWith(":")).isPresent();
    }

    private static boolean candidate(ListRun run, ListWording wording) {
        return introduced(run) || run.items().stream().limit(Math.max(0, run.items().size() - 1))
            .anyMatch(item -> wording.of(item).strip().endsWith(","));
    }

    private static Stream<Finding> inRun(
        ListRun run, ListWording wording, CapitalizedWord capital, Set<LinePlace> quoted
    ) {
        return IntStream.range(0, run.items().size()).mapToObj(
            index -> {
                Paragraph item = run.items().get(index);
                List<String> issues = Stream.of(
                    introduction(index, run),
                    issue(item, index == run.items().size() - 1, wording, quoted),
                    capital.ordinary(wording.initial(item)).map(
                        word -> "write the common opening word '" + word + "' in lowercase"
                    )
                ).flatMap(Optional::stream).toList();
                return combined(item, issues);
            }
        ).flatMap(Optional::stream);
    }

    private static Optional<String> introduction(int index, ListRun run) {
        return index == 0 && !introduced(run)
            ? Optional.of("introduce the fragment list with a sentence or phrase ending in a colon")
            : Optional.empty();
    }

    private static Optional<Finding> combined(Paragraph item, List<String> issues) {
        return issues.isEmpty() ? Optional.empty()
            : Optional.of(Finding.at(item, "Genuine list: " + String.join("; ", issues)));
    }

    private static Optional<String> issue(
        Paragraph item, boolean last, ListWording wording, Set<LinePlace> quoted
    ) {
        if (wording.sentences(item) > 1 || continued(item, wording, quoted)) {
            return Optional.of(
                "use a fragment, or keep the explanation as numbered prose after a period-ended introduction"
            );
        }
        return punctuation(item, last, wording);
    }

    private static Optional<String> punctuation(Paragraph item, boolean last, ListWording wording) {
        String ending = last ? "." : ",";
        String position = last ? "final" : "nonfinal";
        if (terminated(item, ending, wording)) {
            return Optional.empty();
        }
        return Optional.of("end this " + position + " fragment with '" + ending + "'");
    }

    private static boolean terminated(Paragraph item, String ending, ListWording wording) {
        String text = wording.of(item).strip();
        boolean nested = text.endsWith(":") && wording.nested(item);
        return text.endsWith(ending) || nested;
    }

    private static boolean continued(Paragraph item, ListWording wording, Set<LinePlace> quoted) {
        return item.continuations().stream()
            .filter(paragraph -> !quoted.contains(LinePlace.opening(paragraph.span())))
            .anyMatch(paragraph -> !wording.of(paragraph).isBlank());
    }
}
