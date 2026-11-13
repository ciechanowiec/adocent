package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.notation.EstablishedAct;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.ExpansionScopes;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Lowercase dotted act abbreviations introduced after the author's actual full title.
 *
 * <p>Inside its scope, a top-level section or the whole document, an abbreviation is introduced once
 * and then written alone. A second introduction and the full title written again after the
 * introduction are reported with the abbreviation the writer uses instead.
 *
 * @param expandInEachSection whether each top-level section requires its own introduction, or the
 *                            document one introduction
 */
record ActAbbreviation(boolean expandInEachSection) implements BuiltInCheck {

    @Override
    public RuleId id() {
        return PolishChecks.rule("ActAbbreviation");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        ActOccurrences found = new ActOccurrences(parsed);
        List<ActOccurrence> occurrences = found.all();
        ExpansionScopes scopes = ExpansionScopes.of(parsed, this.expandInEachSection());
        Stream<Finding> abbreviations = occurrences.stream().map(use -> finding(use, occurrences, scopes))
            .flatMap(Optional::stream);
        Stream<Finding> titles = occurrences.stream().filter(ActOccurrence::introduced)
            .filter(introduction -> earlier(introduction, occurrences, scopes).isEmpty())
            .flatMap(
                introduction -> found.titles(introduction, occurrences)
                    .filter(use -> scopes.same(introduction.offset(), use.offset()))
                    .map(use -> retitled(use, introduction))
            );
        Stream<Finding> qualified = LegalReferenceWording.in(parsed).stream()
            .flatMap(wording -> new EstablishedNames(wording).qualified());
        return Stream.of(abbreviations, titles, qualified).flatMap(stream -> stream).distinct().toList();
    }

    private static Optional<Finding> finding(
        ActOccurrence use, List<ActOccurrence> occurrences, ExpansionScopes scopes
    ) {
        boolean introduced = introducedBefore(use, occurrences, scopes);
        return named(use).or(() -> undashed(use)).or(
            () -> malformed(use, introduced).map(message -> new Finding(use.span(), message, Optional.empty()))
        ).or(() -> introduction(use, occurrences, scopes, introduced));
    }

    private static Finding retitled(ActTitleUse use, ActOccurrence introduction) {
        return new Finding(
            use.span(), "'%s' was already introduced as '%s' %s; write '%s'".formatted(
                use.written(), introduction.token().canonical(), place(introduction.titleSpan(), use.span()),
                introduction.token().canonical()
            ), Optional.empty()
        );
    }

    /*
     * The letters of an established name that needs no introduction, as "K.R.P." for "Konstytucja",
     * are a variant of that name.
     */
    private static Optional<Finding> named(ActOccurrence use) {
        return use.token().established().filter(act -> !act.introduced()).map(
            act -> new Finding(
                use.span(), "Name the act '%s', its established name, in its grammatical case, instead of '%s'"
                    .formatted(act.name(), use.token().written()), Optional.empty()
            )
        );
    }

    private static Optional<Finding> introduction(
        ActOccurrence use, List<ActOccurrence> occurrences, ExpansionScopes scopes, boolean introduced
    ) {
        if (use.introduced()) {
            return earlier(use, occurrences, scopes).map(
                first -> new Finding(
                    use.span(),
                    "'%s' was already introduced %s; use the abbreviation alone".formatted(
                        use.token().canonical(), place(first.titleSpan(), use.span())
                    ), Optional.empty()
                )
            );
        }
        return introduced ? Optional.empty() : Optional.of(
            new Finding(
                use.span(), earlier(use, occurrences, new ExpansionScopes(List.of())).map(
                    first -> ("'%s' was introduced %s, in another section; "
                        + "introduce it directly after the full title in this section")
                        .formatted(use.token().canonical(), place(first.titleSpan(), use.span()))
                ).orElseGet(() -> introduce(use.token())), Optional.empty()
            )
        );
    }

    private static String introduce(ActToken token) {
        return token.established().flatMap(EstablishedAct::identifier).map(
            number -> ("Introduce '%s' in parentheses directly after the full title of the act numbered '%s' "
                + "before using it").formatted(token.canonical(), number)
        ).orElseGet(
            () -> "Introduce '%s' in parentheses directly after the act's full title before using it"
                .formatted(token.canonical())
        );
    }

    /*
     * An official title separates its title head with a hyphen, as in "ustawa z 29 sierpnia 1997 r. -
     * Ordynacja podatkowa". Without it, the letters are read from the title head, so the finding asks
     * for the hyphen rather than for other letters.
     */
    private static Optional<Finding> undashed(ActOccurrence use) {
        return use.introduction().filter(introduction -> introduction.matches(use.token()))
            .flatMap(ActIntroduction::undashed).map(
                head -> new Finding(
                    use.wording().span(head.start(), head.end()),
                    "Add ' - ' before the title head '%s'".formatted(head.group()), Optional.empty()
                )
            );
    }

    private static Optional<String> malformed(ActOccurrence use, boolean introduced) {
        ActToken token = use.token();
        if (use.introduction().filter(introduction -> !introduction.matches(token)).isPresent()) {
            return Optional.of(
                token.established().flatMap(EstablishedAct::identifier).map(
                    number -> "'%s' names the act numbered '%s'; write that act's full title before '(%s)'"
                        .formatted(token.written(), number, token.canonical())
                ).orElseGet(
                    () -> ("The letters of '%s' do not match the supplied full title; "
                        + "correct the abbreviation or title").formatted(token.written())
                )
            );
        }
        return malformedForm(use, introduced);
    }

    private static Optional<String> malformedForm(ActOccurrence use, boolean introduced) {
        ActToken token = use.token();
        if (use.introduction().filter(introduction -> !introduction.direct()).isPresent()) {
            return Optional.of(
                "Write '(%s)' directly after the full title, without 'dalej'".formatted(token.canonical())
            );
        }
        return canonicalForm(use, introduced);
    }

    private static Optional<String> canonicalForm(ActOccurrence use, boolean introduced) {
        ActToken token = use.token();
        if (!token.written().equals(token.canonical())) {
            String introduction = use.introduction().isPresent() || introduced ? ""
                : "; introduce it directly after the act's full title";
            return Optional.of(
                "Write '%s' instead of '%s'%s".formatted(token.canonical(), token.written(), introduction)
            );
        }
        return Optional.empty();
    }

    private static boolean introducedBefore(
        ActOccurrence use, List<ActOccurrence> occurrences, ExpansionScopes scopes
    ) {
        int scope = scopes.start(use.offset());
        return occurrences.stream().filter(ActOccurrence::introduced)
            .filter(first -> first.token().canonical().equals(use.token().canonical()))
            .anyMatch(first -> scope <= first.offset() && first.offset() < use.offset());
    }

    /*
     * The first introduction of the same abbreviation before an occurrence, inside its scope.
     */
    private static Optional<ActOccurrence> earlier(
        ActOccurrence use, List<ActOccurrence> occurrences, ExpansionScopes scopes
    ) {
        return occurrences.stream().filter(ActOccurrence::introduced).filter(first -> first.offset() < use.offset())
            .filter(first -> first.token().canonical().equals(use.token().canonical()))
            .filter(first -> scopes.same(first.offset(), use.offset()))
            .min(Comparator.comparingInt(ActOccurrence::offset));
    }

    private static String place(SourceSpan first, SourceSpan here) {
        return first.path().equals(here.path()) ? "at line %d".formatted(first.startLine())
            : "at line %d of %s".formatted(first.startLine(), first.path());
    }
}
