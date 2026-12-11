package eu.ciechanowiec.adocent.rule.source.act;

import eu.ciechanowiec.adocent.facts.message.SourceActMessage;
import eu.ciechanowiec.adocent.notation.LegalLocator;
import eu.ciechanowiec.adocent.notation.LegalUnit;
import eu.ciechanowiec.adocent.notation.LegalUnitSpan;
import eu.ciechanowiec.adocent.rule.source.locator.Worded;
import eu.ciechanowiec.adocent.rule.source.search.LineEndHyphens;
import eu.ciechanowiec.adocent.rule.source.search.SourceLines;
import eu.ciechanowiec.adocent.rule.source.search.SuperscriptText;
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
 * @param laid  the same body with its page breaks kept, for an act read from a page whose divided words
 *              a quote is searched with joined, offset for offset with the text
 */
public record ActUnits(String text, List<ActUnit> units, Optional<LegalUnit> outer, Optional<String> laid) {

    private static final int SHOWN = 3;

    private static final Pattern ADJACENT_SUPERSCRIPTS = Pattern.compile("\\^(?:[0-9]+\\^\\^)+[0-9]+\\^");

    public ActUnits {
        units = List.copyOf(units);
    }

    /**
     * Reads the units of an act whose body was not read from pages.
     *
     * @param written the body of the act as it was read
     * @return the units
     */
    public static ActUnits of(String written) {
        return of(written, false);
    }

    /**
     * Reads the units of an act.
     *
     * @param written the body of the act as it was read
     * @param laidOut whether the body was read from pages, whose divided words a quote is searched with joined
     * @return the units
     */
    public static ActUnits of(String written, boolean laidOut) {
        String paged = ADJACENT_SUPERSCRIPTS.matcher(SuperscriptText.marked(written)).replaceAll(
            match -> match.group().replace("^^", "")
        );
        String text = paged.replace('\f', '\n');
        ActHeadings headings = new ActHeadings(text);
        Optional<LegalUnit> outer = headings.outer();
        return new ActUnits(
            text, outer.map(headings::units).orElse(List.of()), outer, Optional.of(paged).filter(_ -> laidOut)
        );
    }

    /**
     * Checks that the units a locator selects carry the quotation.
     *
     * @param locator the locator read from the bibliography
     * @param quote   the quoted wording
     * @param written the locator as the author wrote it
     * @param path    the archived file the act was read from
     * @return why the locator does not hold, none when the units it selects carry the quotation
     */
    public Optional<Worded> fault(LegalLocator locator, String quote, String written, String path) {
        ActSelection selected = this.selected(locator);
        if (selected.problem().isPresent()) {
            return Optional.of(
                Worded.of(SourceActMessage.LOCATOR_UNVERIFIABLE, written, path, selected.problem().orElseThrow())
            );
        }
        return this.carries(selected.units(), quote) ? Optional.empty() : this.misplaced(locator, quote, written, path);
    }

    private Optional<Worded> misplaced(LegalLocator locator, String quote, String written, String path) {
        List<Worded> places = this.places(quote, "zd.".equals(locator.units().getLast().unit().keyword())).stream()
            .map(Worded::fixed).toList();
        return Optional.of(
            places.isEmpty() ? Worded.of(SourceActMessage.ACT_SCATTERED, written, path)
                : Worded.of(SourceActMessage.ACT_ELSEWHERE, written, path, Worded.listed(places))
        );
    }

    private ActSelection selected(LegalLocator locator) {
        Optional<Worded> outerProblem = this.outerProblem(locator);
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
        Optional<Worded> problem = children.stream().flatMap(child -> child.problem().stream()).findFirst();
        return new ActSelection(
            problem.isPresent() ? List.of()
                : children.stream().flatMap(child -> child.units().stream()).distinct().toList(), problem
        );
    }

    private Optional<Worded> outerProblem(LegalLocator locator) {
        if (this.outer().isEmpty()) {
            return Optional.of(Worded.of(SourceActMessage.NO_OUTER_UNIT));
        }
        LegalUnit outerUnit = this.outer().orElseThrow();
        return outerUnit.equals(locator.units().getFirst().unit()) ? Optional.empty() : Optional.of(
            Worded.of(SourceActMessage.OUTER_UNIT, outerUnit.keyword())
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

    /*
     * An act read from pages is searched with the words its lines divide joined, as the whole-file search
     * joins them, so a quote found in the act is found in the unit that holds it. The page breaks of that
     * text are kept, because the whole-file search joins no word across a page. The units themselves were
     * told apart in the text as it was read, line by line.
     */
    private boolean carries(int start, int end, String quote) {
        String part = this.laid()
            .map(paged -> LineEndHyphens.joined(paged.substring(start, end)))
            .orElseGet(() -> this.text().substring(start, end));
        return SourceLines.of(part).collapsed().contains(quote);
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
