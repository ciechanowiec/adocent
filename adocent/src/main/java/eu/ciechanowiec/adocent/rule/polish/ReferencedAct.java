package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.document.inline.CrossReference;
import eu.ciechanowiec.adocent.document.inline.CrossReferences;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.PolishReferenceMessage;
import eu.ciechanowiec.adocent.notation.ActAbbreviationCandidate;
import eu.ciechanowiec.adocent.notation.EstablishedAct;
import eu.ciechanowiec.adocent.notation.LegalUnitSpan;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The act abbreviation required at the end of every complete prose reference.
 *
 * @param wording  one independent prose owner
 * @param units    the statutory units recognized within that owner
 * @param language the language of the checked text
 */
record ReferencedAct(LegalReferenceWording wording, List<LegalUnitSpan> units, Language language) {

    private static final WordingCatalog WORDING = WordingCatalog.carried();

    private static final Pattern SPACE = Pattern.compile("(?U)\\s*");

    private static final Pattern SPACES = Pattern.compile("(?U)\\s+");

    private static final Pattern SPACE_ONLY = Pattern.compile("(?U)[\\s\\x{0}]+");

    private static final Pattern LIST = Pattern.compile(
        "(?U)\\s*,?\\s*(?:(?:" + PolishLegalNotation.listJoins().stream().map(Pattern::quote)
            .collect(Collectors.joining("|")) + ")\\s+)?"
    );

    private static final Pattern CLAUSE = Pattern.compile("(?U)^(?:\\br\\.|[^.;!?])*+");

    ReferencedAct {
        units = List.copyOf(units);
    }

    /**
     * Requires a suffix for every independent sequence, including references joined to another act.
     *
     * @return findings that ask the author to supply the actual act abbreviation
     */
    Stream<Finding> missing() {
        List<Integer> starts = IntStream.range(0, this.units().size()).filter(this::starts).boxed().toList();
        List<LegalUnitSpan> lasts = IntStream.range(0, starts.size()).mapToObj(
            index -> this.units().get((index + 1 < starts.size() ? starts.get(index + 1) : this.units().size()) - 1)
        ).toList();
        return IntStream.range(0, starts.size()).mapToObj(
            index -> this.unnamed(
                this.units().get(starts.get(index)), lasts.get(index), this.listed(starts, lasts, index)
            )
        ).flatMap(Optional::stream);
    }

    /*
     * In "art. 7, art. 60 i art. 102 ustawy o X" only the last reference of the list names its act, and
     * the earlier ones name it through that last one. Each still needs its own abbreviation, and the
     * words after the list choose the form the finding names for all of them.
     */
    private int listed(List<Integer> starts, List<LegalUnitSpan> lasts, int index) {
        String text = this.wording().text();
        int at = index;
        while (
            at + 1 < starts.size() && LIST.matcher(
                text.substring(lasts.get(at).match().end(), this.units().get(starts.get(at + 1)).match().start())
            ).matches()
        ) {
            at += 1;
        }
        return this.afterRejectedPhrase(lasts.get(at).match().end());
    }

    private Optional<Finding> unnamed(LegalUnitSpan first, LegalUnitSpan last, int naming) {
        int end = this.afterRejectedPhrase(last.match().end());
        String text = this.wording().text();
        boolean named = new ActAbbreviationCandidate(text).after(end).isPresent()
            || EstablishedNames.after(text, end).isPresent();
        if (named) {
            return Optional.empty();
        }
        int until = enclosing(this.wording().text(), last) ? last.match().end() - 1 : last.match().end();
        String reference = this.units().stream()
            .filter(unit -> first.match().start() <= unit.match().start() && unit.match().end() <= last.match().end())
            .map(unit -> this.wording().text().substring(unit.match().start(), Math.min(unit.match().end(), until)))
            .collect(Collectors.joining(" "));
        return Optional.of(
            new Finding(
                this.wording().span(first.match().start(), until),
                this.message(SPACES.matcher(reference).replaceAll(" "), naming), Optional.empty()
            )
        );
    }

    /*
     * The words after the reference select the form the finding names. An act's title, a defined name
     * or a cross-reference to a definition gives way to the act's abbreviation, or to the established
     * name of a catalogued act. Without them, the reference may cite this document's own provision,
     * which an xref links.
     */
    private String message(String reference, int end) {
        return this.definition(end).map(
            label -> this.named(
                reference, label, PolishReferenceMessage.ESTABLISHED_FOR_DEFINITION,
                PolishReferenceMessage.ABBREVIATION_FOR_DEFINITION
            )
        ).or(
            () -> this.title(end).map(
                clause -> this.named(
                    reference, clause, PolishReferenceMessage.ESTABLISHED_FOR_TITLE,
                    PolishReferenceMessage.ABBREVIATION_FOR_TITLE
                )
            )
        ).orElseGet(() -> WORDING.formatted(PolishReferenceMessage.BARE_REFERENCE, this.language(), reference));
    }

    /*
     * The two messages say what the reference names its act by: its title or a link to a definition.
     */
    private String named(
        String reference, String naming, PolishReferenceMessage established, PolishReferenceMessage abbreviated
    ) {
        return PolishLegalNotation.establishedActs().stream()
            .filter(act -> act.identifiedBy(naming) || spelled(act, naming))
            .findFirst().map(act -> WORDING.formatted(established, this.language(), reference, act.name()))
            .orElseGet(() -> WORDING.formatted(abbreviated, this.language(), reference));
    }

    private static boolean spelled(EstablishedAct act, String naming) {
        return act.introduced() && act.spelledBy(naming.strip());
    }

    private Optional<String> definition(int end) {
        String text = this.wording().text();
        String written = this.wording().source().raw()
            .substring(this.wording().offset(), this.wording().offset() + text.length());
        return new CrossReferences(written).all().stream().filter(CrossReference::local)
            .filter(cross -> cross.start() > end && SPACE_ONLY.matcher(text.substring(end, cross.start())).matches())
            .findFirst().map(cross -> cross.supplied().orElse(""));
    }

    private Optional<String> title(int end) {
        String text = this.wording().text();
        ActTitles titles = new ActTitles(text);
        return titles.heads().stream().filter(head -> head.first().start() > end)
            .filter(head -> SPACE_ONLY.matcher(text.substring(end, head.first().start())).matches())
            .filter(head -> !head.head().proper() || titles.title(head)).findFirst().map(
                head -> CLAUSE.matcher(text.substring(head.first().start())).results().findFirst()
                    .map(MatchResult::group).orElse("")
            );
    }

    /**
     * Says whether a unit's closing parenthesis closes a parenthesis opened before the whole reference,
     * as in {@code (pkt 2)}, rather than belonging to the act layout's designation.
     *
     * @param text the prose owner's wording
     * @param unit the unit whose designation may end in a parenthesis
     * @return whether the parenthesis encloses the reference
     */
    static boolean enclosing(String text, LegalUnitSpan unit) {
        String designation = unit.match().group("designation");
        String prefix = text.substring(0, unit.match().start());
        return designation.endsWith(")") && !designation.matches(".*[0-9]\\([0-9]+\\)$")
            && prefix.lastIndexOf('(') > prefix.lastIndexOf(')');
    }

    private boolean starts(int index) {
        if (this.independent(index)) {
            return true;
        }
        int beginning = IntStream.range(0, index).filter(this::independent).max().orElseThrow();
        int broadest = this.units().subList(beginning, index).stream().mapToInt(unit -> unit.unit().order())
            .min().orElseThrow();
        return this.units().get(index).unit().order() <= broadest;
    }

    private boolean independent(int index) {
        if (index == 0) {
            return true;
        }
        LegalUnitSpan before = this.units().get(index - 1);
        LegalUnitSpan after = this.units().get(index);
        String text = this.wording().text();
        return !SPACE.matcher(text.substring(before.match().end(), after.match().start())).matches()
            && !before.strayPeriodBefore(text, after);
    }

    private int afterRejectedPhrase(int end) {
        return PolishLegalNotation.rejectedPhrases().stream().flatMap(
            phrase -> Pattern.compile("(?U)\\G\\s+" + phrase.pattern())
                .matcher(this.wording().text()).region(end, this.wording().text().length()).results()
        ).mapToInt(MatchResult::end).max().orElse(end);
    }
}
