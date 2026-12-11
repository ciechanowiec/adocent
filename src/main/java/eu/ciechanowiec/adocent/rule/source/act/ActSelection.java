package eu.ciechanowiec.adocent.rule.source.act;

import eu.ciechanowiec.adocent.facts.message.SourceActMessage;
import eu.ciechanowiec.adocent.notation.LegalUnitSpan;
import eu.ciechanowiec.adocent.rule.source.locator.Worded;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * A list or range selected from one enclosing provision, without joining disjoint source spans.
 *
 * @param units   the selected provisions, empty on a failure
 * @param problem the reason selection could not establish a unique scope
 */
record ActSelection(List<ActUnit> units, Optional<Worded> problem) {

    private static final Pattern WHITESPACE = Pattern.compile("\\s", Pattern.UNICODE_CHARACTER_CLASS);

    ActSelection {
        units = List.copyOf(units);
    }

    static ActSelection of(List<ActUnit> candidates, LegalUnitSpan requested) {
        List<String> names = requested.designations();
        Optional<Worded> problem = names.stream().map(name -> problem(candidates, name, requested.unit().keyword()))
            .flatMap(Optional::stream).findFirst();
        if (problem.isPresent()) {
            return new ActSelection(List.of(), problem);
        }
        List<Integer> positions = names.stream().map(name -> position(candidates, name)).toList();
        return ranges(candidates, requested, positions);
    }

    private static ActSelection ranges(
        List<ActUnit> candidates, LegalUnitSpan requested, List<Integer> positions
    ) {
        List<ActUnit> selected = new ArrayList<>();
        List<String> separators = separators(requested);
        for (int index = 0; index < positions.size(); index++) {
            int first = positions.get(index);
            int last = last(positions, separators, index);
            ActSelection range = range(candidates, requested, first, last);
            if (range.problem().isPresent()) {
                return range;
            }
            selected.addAll(range.units());
        }
        return new ActSelection(selected.stream().distinct().toList(), Optional.empty());
    }

    private static int last(List<Integer> positions, List<String> separators, int index) {
        boolean ranged = index < separators.size()
            && "-".equals(WHITESPACE.matcher(separators.get(index)).replaceAll(""));
        return positions.get(ranged ? index + 1 : index);
    }

    private static ActSelection range(List<ActUnit> candidates, LegalUnitSpan requested, int first, int last) {
        if (last < first) {
            return new ActSelection(List.of(), Optional.of(Worded.of(SourceActMessage.BACKWARDS)));
        }
        List<ActUnit> range = candidates.subList(first, last + 1);
        Optional<Worded> ambiguity = range.stream().map(
            unit -> problem(candidates, unit.path().getLast().designation(), requested.unit().keyword())
        ).flatMap(Optional::stream).findFirst().or(
            () -> sameParent(range) ? Optional.empty()
                : Optional.of(Worded.of(SourceActMessage.CROSSES_PROVISIONS))
        );
        return new ActSelection(ambiguity.isPresent() ? List.of() : range, ambiguity);
    }

    private static boolean sameParent(List<ActUnit> range) {
        return range.stream().map(unit -> unit.path().subList(0, unit.path().size() - 1)).distinct().count() == 1;
    }

    private static Optional<Worded> problem(List<ActUnit> candidates, String name, String keyword) {
        long count = candidates.stream().filter(unit -> unit.path().getLast().names(name)).count();
        if (count == 1) {
            return Optional.empty();
        }
        SourceActMessage message = count == 0 ? SourceActMessage.UNIT_UNESTABLISHED : SourceActMessage.UNIT_AMBIGUOUS;
        return Optional.of(Worded.of(message, keyword, name));
    }

    private static int position(List<ActUnit> candidates, String name) {
        return IntStream.range(0, candidates.size())
            .filter(index -> candidates.get(index).path().getLast().names(name)).findFirst().orElseThrow();
    }

    private static List<String> separators(LegalUnitSpan requested) {
        String written = requested.match().group("designation");
        List<String> separators = new ArrayList<>();
        int copied = 0;
        for (String name : requested.designations()) {
            int start = written.indexOf(name, copied);
            if (copied > 0) {
                separators.add(written.substring(copied, start));
            }
            copied = start + name.length();
        }
        return List.copyOf(separators);
    }
}
