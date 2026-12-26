package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.CommonMessage;
import eu.ciechanowiec.adocent.facts.message.PolishActMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.notation.EstablishedAct;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.EarlierPlace;
import eu.ciechanowiec.adocent.rule.wording.ExpansionScopes;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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

    private static final WordingCatalog WORDING = WordingCatalog.carried();

    @Override
    public RuleId id() {
        return PolishChecks.rule("ActAbbreviation");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        ActOccurrences found = new ActOccurrences(parsed);
        Introductions introductions = new Introductions(
            found.all(), ExpansionScopes.of(parsed, this.expandInEachSection()), parsed.document().language()
        );
        Stream<Finding> abbreviations = introductions.occurrences().stream().map(introductions::finding)
            .flatMap(Optional::stream);
        Stream<Finding> titles = introductions.occurrences().stream().filter(ActOccurrence::introduced)
            .filter(introduction -> introductions.earlier(introduction, introductions.scopes()).isEmpty())
            .flatMap(
                introduction -> found.titles(introduction, introductions.occurrences())
                    .filter(use -> introductions.scopes().same(introduction.offset(), use.offset()))
                    .map(use -> introductions.retitled(use, introduction))
            );
        Stream<Finding> qualified = LegalReferenceWording.in(parsed).stream()
            .flatMap(wording -> new EstablishedNames(wording, introductions.language()).qualified());
        return Stream.of(abbreviations, titles, qualified).flatMap(stream -> stream).distinct().toList();
    }

    /**
     * The act occurrences of one document, read against the introductions within their scopes.
     *
     * @param occurrences every act occurrence, in the order the document writes them
     * @param scopes      the scopes an introduction holds for
     * @param language    the language of the checked text
     */
    private record Introductions(List<ActOccurrence> occurrences, ExpansionScopes scopes, Language language) {

        private Introductions {
            occurrences = List.copyOf(occurrences);
        }

        private Optional<Finding> finding(ActOccurrence use) {
            boolean introduced = this.introducedBefore(use);
            return this.named(use).or(() -> this.undashed(use)).or(
                () -> this.malformed(use, introduced).map(message -> new Finding(use.span(), message, Optional.empty()))
            ).or(() -> this.introduction(use, introduced));
        }

        private Finding retitled(ActTitleUse use, ActOccurrence introduction) {
            String canonical = introduction.token().canonical();
            return new Finding(
                use.span(), WORDING.formatted(
                    PolishActMessage.ACT_RETITLED, this.language(), use.written(), canonical,
                    new EarlierPlace(introduction.titleSpan(), use.span()).said(this.language()), canonical
                ), Optional.empty()
            );
        }

        /*
         * The letters of an established name that needs no introduction, as "K.R.P." for "Konstytucja",
         * are a variant of that name.
         */
        private Optional<Finding> named(ActOccurrence use) {
            return use.token().established().filter(act -> !act.introduced()).map(
                act -> new Finding(
                    use.span(), WORDING.formatted(
                        PolishActMessage.ACT_ESTABLISHED_NAME, this.language(), act.name(), use.token().written()
                    ), Optional.empty()
                )
            );
        }

        private Optional<Finding> introduction(ActOccurrence use, boolean introduced) {
            if (use.introduced()) {
                return this.earlier(use, this.scopes()).map(
                    first -> new Finding(
                        use.span(), WORDING.formatted(
                            PolishActMessage.ACT_INTRODUCED_AGAIN, this.language(), use.token().canonical(),
                            new EarlierPlace(first.titleSpan(), use.span()).said(this.language())
                        ), Optional.empty()
                    )
                );
            }
            return introduced ? Optional.empty() : Optional.of(
                new Finding(
                    use.span(), this.earlier(use, new ExpansionScopes(List.of())).map(
                        first -> WORDING.formatted(
                            PolishActMessage.ACT_OTHER_SECTION, this.language(), use.token().canonical(),
                            new EarlierPlace(first.titleSpan(), use.span()).said(this.language())
                        )
                    ).orElseGet(() -> this.introduce(use.token())), Optional.empty()
                )
            );
        }

        private String introduce(ActToken token) {
            return token.established().flatMap(EstablishedAct::identifier).map(
                number -> WORDING.formatted(
                    PolishActMessage.ACT_INTRODUCE_NUMBERED, this.language(), token.canonical(), number
                )
            ).orElseGet(() -> WORDING.formatted(PolishActMessage.ACT_INTRODUCE, this.language(), token.canonical()));
        }

        /*
         * An official title separates its title head with a hyphen, as in "ustawa z 29 sierpnia 1997 r. -
         * Ordynacja podatkowa". Without it, the letters are read from the title head, so the finding asks
         * for the hyphen rather than for other letters.
         */
        private Optional<Finding> undashed(ActOccurrence use) {
            return use.introduction().filter(introduction -> introduction.matches(use.token()))
                .flatMap(ActIntroduction::undashed).map(
                    head -> new Finding(
                        use.wording().span(head.start(), head.end()),
                        WORDING.formatted(PolishActMessage.ACT_TITLE_DASH, this.language(), head.group()),
                        Optional.empty()
                    )
                );
        }

        private Optional<String> malformed(ActOccurrence use, boolean introduced) {
            ActToken token = use.token();
            if (use.introduction().filter(introduction -> !introduction.matches(token)).isPresent()) {
                return Optional.of(
                    token.established().flatMap(EstablishedAct::identifier).map(
                        number -> WORDING.formatted(
                            PolishActMessage.ACT_NUMBERED_TITLE, this.language(), token.written(), number,
                            token.canonical()
                        )
                    ).orElseGet(() -> WORDING.formatted(PolishActMessage.ACT_LETTERS, this.language(), token.written()))
                );
            }
            return this.malformedForm(use, introduced);
        }

        private Optional<String> malformedForm(ActOccurrence use, boolean introduced) {
            ActToken token = use.token();
            if (use.introduction().filter(introduction -> !introduction.direct()).isPresent()) {
                return Optional.of(
                    WORDING.formatted(PolishActMessage.ACT_WITHOUT_DALEJ, this.language(), token.canonical())
                );
            }
            return this.canonicalForm(use, introduced);
        }

        private Optional<String> canonicalForm(ActOccurrence use, boolean introduced) {
            ActToken token = use.token();
            if (!token.written().equals(token.canonical())) {
                boolean settled = use.introduction().isPresent() || introduced;
                return Optional.of(
                    WORDING.formatted(
                        settled ? CommonMessage.WRITE_INSTEAD : PolishActMessage.ACT_WRITE_AND_INTRODUCE,
                        this.language(), token.canonical(), token.written()
                    )
                );
            }
            return Optional.empty();
        }

        private boolean introducedBefore(ActOccurrence use) {
            int scope = this.scopes().start(use.offset());
            return this.occurrences().stream().filter(ActOccurrence::introduced)
                .filter(first -> first.token().canonical().equals(use.token().canonical()))
                .anyMatch(first -> scope <= first.offset() && first.offset() < use.offset());
        }

        /*
         * The first introduction of the same abbreviation before an occurrence, inside its scope.
         */
        private Optional<ActOccurrence> earlier(ActOccurrence use, ExpansionScopes within) {
            return this.occurrences().stream().filter(ActOccurrence::introduced)
                .filter(first -> first.offset() < use.offset())
                .filter(first -> first.token().canonical().equals(use.token().canonical()))
                .filter(first -> within.same(first.offset(), use.offset()))
                .min(Comparator.comparingInt(ActOccurrence::offset));
        }
    }
}
