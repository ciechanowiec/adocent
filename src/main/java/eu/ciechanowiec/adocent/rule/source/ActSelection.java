package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.notation.LegalUnitSpan;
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
record ActSelection(List<ActUnit> units, Optional<String> problem) {

    private static final Pattern WHITESPACE = Pattern.compile("\\s", Pattern.UNICODE_CHARACTER_CLASS);

    ActSelection {
        units = List.copyOf(units);
    }

    static ActSelection of(List<ActUnit> candidates, LegalUnitSpan requested) {
        List<String> names = requested.designations();
        Optional<String> problem = names.stream().map(name -> problem(candidates, name, requested.unit().keyword()))
            .flatMap(Optional::stream).findFirst();
        if (problem.isPresent()) {
            return new ActSelection(List.of(), problem);
        }
        List<Integer> positions = names.stream().map(name -> position(candidates, name)).toList();
        List<ActUnit> selected = new ArrayList<>();
        List<String> separators = separators(requested);
        for (int index = 0; index < positions.size(); index++) {
            int first = positions.get(index);
            int last = index < separators.size() && WHITESPACE.matcher(separators.get(index)).replaceAll("").equals("-")
                ? positions.get(index + 1) : first;
            if (last < first) {
                return new ActSelection(List.of(), Optional.of("the range runs backwards in the archived act"));
            }
            List<ActUnit> range = candidates.subList(first, last + 1);
            Optional<String> ambiguity = range.stream().map(
                unit -> problem(
                    candidates, unit.path().getLast().designation(), requested.unit().keyword()
                )
            ).flatMap(Optional::stream).findFirst().or(
                () -> sameParent(range) ? Optional.empty()
                    : Optional.of("the range crosses unnamed enclosing provisions; include their unit labels")
            );
            if (ambiguity.isPresent()) {
                return new ActSelection(List.of(), ambiguity);
            }
            selected.addAll(range);
        }
        return new ActSelection(selected.stream().distinct().toList(), Optional.empty());
    }

    private static boolean sameParent(List<ActUnit> range) {
        return range.stream().map(unit -> unit.path().subList(0, unit.path().size() - 1)).distinct().count() == 1;
    }

    private static Optional<String> problem(List<ActUnit> candidates, String name, String keyword) {
        long count = candidates.stream().filter(unit -> unit.path().getLast().names(name)).count();
        return count == 1 ? Optional.empty() : Optional.of(
            count == 0 ? "no reliable heading or boundary establishes " + keyword + " " + name
                : "more than one heading identifies " + keyword + " " + name + "; the unit is ambiguous"
        );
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
