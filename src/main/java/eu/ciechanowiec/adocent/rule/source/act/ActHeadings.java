package eu.ciechanowiec.adocent.rule.source.act;

import eu.ciechanowiec.adocent.notation.LegalOrdinal;
import eu.ciechanowiec.adocent.notation.LegalUnit;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Headings at source line or paragraph starts, and directly after an enclosing heading.
 *
 * <p>A reference in running text opens no provision. Bare dotted numbers denote paragraphs,
 * parenthesized numbers points, and parenthesized letters letters. Their literal boundaries
 * survive page breaks. The archive's outer unit resets the whole path. Repeated headings remain
 * separate so selection can reject ambiguity rather than guess which act was meant.
 *
 * @param text the readable source body with line boundaries retained
 */
record ActHeadings(String text) {

    private static final Pattern LINES = Pattern.compile("(?m)^\\h*(?=\\S)");

    private static final Pattern NUMBERED = Pattern.compile(
        "(?<number>[0-9]+[a-z]?)(?<end>[.)])(?=\\h|$)\\h*", Pattern.MULTILINE
    );

    private static final Pattern LETTERED = Pattern.compile(
        "\\(?(?<letter>[a-z])\\)(?=\\h|$)\\h*", Pattern.MULTILINE
    );

    private static final Pattern DASH = Pattern.compile("\\p{Pd}(?=\\h|$)\\h*", Pattern.MULTILINE);

    private static final Pattern PARENTHESIZED = Pattern.compile("\\([0-9]+\\)(?=\\h|$)", Pattern.MULTILINE);

    Optional<LegalUnit> outer() {
        List<Integer> starts = LINES.matcher(this.text()).results().map(MatchResult::end).toList();
        List<Heading> headings = starts.stream().flatMap(start -> this.beginnings(start).stream()).toList();
        int broadest = Stream.concat(
            headings.stream().map(heading -> heading.label().unit().order()),
            starts.stream().flatMap(start -> this.unresolved(start).stream())
        ).mapToInt(Integer::intValue).min().orElse(0);
        return headings.stream().filter(Heading::explicit).map(heading -> heading.label().unit())
            .findFirst().filter(unit -> unit.order() == broadest);
    }

    private List<Heading> beginnings(int start) {
        List<Heading> headings = new ArrayList<>();
        Optional<Heading> heading = this.at(start);
        while (heading.isPresent()) {
            Heading found = heading.orElseThrow();
            headings.add(found);
            heading = this.at(found.end());
        }
        return List.copyOf(headings);
    }

    List<ActUnit> units(LegalUnit outer) {
        List<ActUnit> completed = new ArrayList<>();
        List<ActUnit> open = new ArrayList<>();
        Matcher lines = LINES.matcher(this.text());
        while (lines.find()) {
            this.line(lines.end(), open, completed, outer);
        }
        close(open, completed, 0, this.text().length());
        return completed.stream().sorted(Comparator.comparingInt(ActUnit::start)).toList();
    }

    private void line(int start, List<ActUnit> open, List<ActUnit> completed, LegalUnit outer) {
        Optional<Heading> heading = this.at(start);
        if (heading.isEmpty()) {
            this.unresolved(start).ifPresent(order -> close(open, completed, order, start));
        }
        while (heading.isPresent()) {
            Heading found = heading.orElseThrow();
            this.opened(found, open, completed, outer);
            heading = this.at(found.end());
        }
    }

    private void opened(Heading found, List<ActUnit> open, List<ActUnit> completed, LegalUnit outer) {
        ActLabel label = found.label();
        close(open, completed, label.unit().order(), found.start());
        if (found.opens(outer, !open.isEmpty())) {
            ActLabel counted = counted(label, open, completed);
            List<ActLabel> path = Stream.concat(
                open.isEmpty() ? Stream.empty() : open.getLast().path().stream(), Stream.of(counted)
            ).toList();
            open.add(new ActUnit(path, found.start(), this.text().length(), found.end()));
        }
    }

    private static ActLabel counted(ActLabel label, List<ActUnit> open, List<ActUnit> completed) {
        return "tiret".equals(label.unit().keyword()) && label.designation().isEmpty()
            ? dash(open, completed) : label;
    }

    private Optional<Heading> at(int offset) {
        return PolishLegalNotation.units().stream().map(unit -> this.explicit(unit, offset))
            .flatMap(Optional::stream).findFirst().or(() -> this.bare(offset));
    }

    private Optional<Heading> explicit(LegalUnit unit, int offset) {
        String label = label(unit);
        String identifier = PolishLegalNotation.designationPattern(unit.designation());
        String ending = unit.order() == 1 ? "(?:\\.(?=\\h|$)|(?=\\h*$))" : "[.)](?=\\h|$)";
        Pattern pattern = Pattern.compile(
            label + "\\h+(?<designation>" + identifier + ")" + ending + "\\h*",
            Pattern.MULTILINE
        );
        Matcher match = pattern.matcher(this.text()).region(offset, this.text().length());
        return match.lookingAt() ? Optional.of(
            new Heading(new ActLabel(unit, match.group("designation")), offset, match.end(), true)
        ) : Optional.empty();
    }

    private Optional<Integer> unresolved(int offset) {
        Optional<Integer> labeled = PolishLegalNotation.units().stream().filter(
            unit -> Pattern.compile(
                label(unit) + "\\h*[^\\s.()]+[.)]"
            ).matcher(this.text()).region(offset, this.text().length()).lookingAt()
        ).map(LegalUnit::order).findFirst();
        return labeled.or(
            () -> PARENTHESIZED.matcher(this.text()).region(offset, this.text().length()).lookingAt()
                ? Optional.of(ActLabel.of("ust.", "").unit().order()) : Optional.empty()
        );
    }

    private static String label(LegalUnit unit) {
        return unit.order() == 1 ? "(?:Art\\.|Article|Artykuł)" : Pattern.quote(unit.keyword());
    }

    private Optional<Heading> bare(int offset) {
        Matcher number = NUMBERED.matcher(this.text()).region(offset, this.text().length());
        if (number.lookingAt()) {
            return Optional.of(
                new Heading(
                    ActLabel.of(".".equals(number.group("end")) ? "ust." : "pkt", number.group("number")),
                    offset, number.end(), false
                )
            );
        }
        return this.bareLetter(offset);
    }

    private Optional<Heading> bareLetter(int offset) {
        Matcher letter = LETTERED.matcher(this.text()).region(offset, this.text().length());
        if (letter.lookingAt()) {
            return Optional.of(new Heading(ActLabel.of("lit.", letter.group("letter")), offset, letter.end(), false));
        }
        Matcher dash = DASH.matcher(this.text()).region(offset, this.text().length());
        return dash.lookingAt() ? Optional.of(new Heading(ActLabel.of("tiret", ""), offset, dash.end(), false))
            : Optional
                .empty();
    }

    private static ActLabel dash(List<ActUnit> open, List<ActUnit> completed) {
        List<ActLabel> parent = open.getLast().path();
        long earlier = completed.stream().filter(unit -> unit.path().size() == parent.size() + 1)
            .filter(unit -> unit.path().subList(0, parent.size()).equals(parent))
            .filter(unit -> "tiret".equals(unit.path().getLast().unit().keyword())).count();
        return ActLabel.of("tiret", LegalOrdinal.word(Math.toIntExact(earlier + 1)));
    }

    private static void close(List<ActUnit> open, List<ActUnit> completed, int order, int end) {
        while (!open.isEmpty() && open.getLast().order() >= order) {
            ActUnit previous = open.removeLast();
            completed.add(new ActUnit(previous.path(), previous.start(), end, previous.content()));
        }
    }

    private record Heading(ActLabel label, int start, int end, boolean explicit) {

        boolean opens(LegalUnit outer, boolean nested) {
            boolean root = this.label().unit().equals(outer) && this.explicit();
            boolean child = this.label().unit().order() > outer.order() && nested;
            return root || child;
        }
    }
}
