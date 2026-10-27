package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.notation.LegalLocator;
import eu.ciechanowiec.adocent.notation.LegalUnit;
import eu.ciechanowiec.adocent.notation.LegalUnitSpan;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The contiguous structural scopes of an archived act, independent of its pagination.
 *
 * @param text  the readable body, retaining paragraph and line boundaries
 * @param units every explicit or unambiguously numbered provision
 * @param outer the broadest unit established by explicit source headings
 */
record ActUnits(String text, List<ActUnit> units, Optional<LegalUnit> outer) {

    private static final int SHOWN = 3;

    private static final Pattern ADJACENT_SUPERSCRIPTS = Pattern.compile("\\^(?:[0-9]+\\^\\^)+[0-9]+\\^");

    ActUnits {
        units = List.copyOf(units);
    }

    static ActUnits of(String written) {
        String text = ADJACENT_SUPERSCRIPTS.matcher(SuperscriptText.marked(written)).replaceAll(
            match -> match.group().replace("^^", "")
        ).replace('\f', '\n');
        ActHeadings headings = new ActHeadings(text);
        Optional<LegalUnit> outer = headings.outer();
        return new ActUnits(text, outer.map(headings::units).orElse(List.of()), outer);
    }

    Optional<String> fault(LegalLocator locator, String quote, String written, String path) {
        ActSelection selected = this.selected(locator);
        if (selected.problem().isPresent()) {
            return Optional.of(
                "The locator \"%s\" cannot be verified in \"%s\": %s".formatted(
                    written, path, selected.problem().orElseThrow()
                )
            );
        }
        return this.carries(selected.units(), quote) ? Optional.empty() : this.misplaced(locator, quote, written, path);
    }

    private Optional<String> misplaced(LegalLocator locator, String quote, String written, String path) {
        List<String> places = this.places(quote, "zd.".equals(locator.units().getLast().unit().keyword()));
        return Optional.of(
            "The quote is not in %s of \"%s\", %s".formatted(
                written, path, places.isEmpty() ? "and no established unit carries it whole"
                    : "but in " + QuoteLocation.listed(places)
            )
        );
    }

    private ActSelection selected(LegalLocator locator) {
        Optional<String> outerProblem = this.outerProblem(locator);
        if (outerProblem.isPresent()) {
            return new ActSelection(List.of(), outerProblem);
        }
        return this.selectedUnits(locator);
    }

    private ActSelection selectedUnits(LegalLocator locator) {
        ActSelection selection = new ActSelection(
            List.of(new ActUnit(List.of(), 0, this.text().length(), 0)), Optional.empty()
        );
        for (LegalUnitSpan requested : locator.units()) {
            selection = this.selectedChildren(selection, requested);
            if (selection.problem().isPresent()) {
                return selection;
            }
        }
        return selection;
    }

    private ActSelection selectedChildren(ActSelection selection, LegalUnitSpan requested) {
        List<ActSelection> children = selection.units().stream()
            .map(parent -> ActSelection.of(this.children(parent, requested), requested)).toList();
        Optional<String> problem = children.stream().flatMap(child -> child.problem().stream()).findFirst();
        return new ActSelection(
            problem.isPresent() ? List.of()
                : children.stream().flatMap(child -> child.units().stream()).distinct().toList(), problem
        );
    }

    private Optional<String> outerProblem(LegalLocator locator) {
        if (this.outer().isEmpty()) {
            return Optional.of(
                "no reliable heading or boundary establishes an unambiguous explicit outer statutory unit"
            );
        }
        LegalUnit outerUnit = this.outer().orElseThrow();
        return outerUnit.equals(locator.units().getFirst().unit()) ? Optional.empty() : Optional.of(
            "begin with '%s', the outer statutory unit established by this archive".formatted(outerUnit.keyword())
        );
    }

    private List<ActUnit> children(ActUnit parent, LegalUnitSpan requested) {
        List<ActUnit> descendants = this.units().stream().filter(unit -> unit.inside(parent)).toList();
        List<ActUnit> named = descendants.stream().filter(unit -> unit.order() == requested.unit().order()).toList();
        return named.isEmpty() && descendants.isEmpty() && "zd.".equals(requested.unit().keyword())
            ? new ActSentences(this.text()).within(parent) : named;
    }

    private boolean carries(List<ActUnit> selected, String quote) {
        List<ActUnit> sorted = selected.stream().sorted(Comparator.comparingInt(ActUnit::start)).toList();
        int start = -1;
        int end = -1;
        for (ActUnit unit : sorted) {
            start = continuedStart(unit, start, end);
            end = unit.end();
            if (this.carries(start, end, quote)) {
                return true;
            }
        }
        return false;
    }

    private boolean carries(int start, int end, String quote) {
        return SourceLines.of(this.text().substring(start, end)).collapsed().contains(quote);
    }

    private static int continuedStart(ActUnit unit, int start, int end) {
        return unit.start() == end ? start : unit.start();
    }

    private List<String> places(String quote, boolean sentences) {
        List<ActUnit> candidates = new ArrayList<>(this.units());
        if (sentences) {
            this.units().stream().filter(parent -> this.units().stream().noneMatch(child -> child.inside(parent)))
                .filter(parent -> !"zd.".equals(parent.path().getLast().unit().keyword()))
                .forEach(parent -> candidates.addAll(new ActSentences(this.text()).within(parent)));
        }
        List<ActUnit> carrying = candidates.stream()
            .filter(unit -> this.carries(unit.start(), unit.end(), quote)).toList();
        List<String> places = new ArrayList<>();
        for (ActUnit unit : carrying) {
            if (carrying.stream().noneMatch(other -> other.inside(unit))) {
                places.add(unit.described());
            }
        }
        return places.stream().distinct().limit(SHOWN).toList();
    }
}
