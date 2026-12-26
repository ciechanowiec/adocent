package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.notation.ActAbbreviationCandidate;
import eu.ciechanowiec.adocent.notation.EstablishedAct;
import eu.ciechanowiec.adocent.notation.LegalNotationSpans;
import eu.ciechanowiec.adocent.notation.LegalReferenceGrammar;
import eu.ciechanowiec.adocent.notation.LegalSourceCatalog;
import eu.ciechanowiec.adocent.notation.PolishLegalNotation;
import eu.ciechanowiec.adocent.rule.wording.AcronymOccurrences;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Independently bounded act abbreviations and introductions in authored prose.
 *
 * <p>A height, year or age completes an ordinary dotted abbreviation. Only an introduction whose
 * letters match its title establishes the abbreviation elsewhere in the document.
 *
 * @param parsed the document with native source ownership
 */
record ActOccurrences(ParsedDocument parsed) {

    private static final String SHORT = "(?<short>\\p{L}(?:\\.\\p{L})+\\.?|\\p{Lu}{2,}|\\p{Ll}{2,})";

    private static final Pattern DIRECT = Pattern.compile("(?U)\\(\\s*" + SHORT + "\\s*\\)");

    private static final Pattern BARE = Pattern.compile("(?U)\\G\\s+(?<short>\\p{L}{2,})(?![\\p{L}\\p{N}_])");

    private static final Pattern UNIT_LABEL = Pattern.compile(
        "(?U)" + PolishLegalNotation.alternatives(PolishLegalNotation.unitKeywords()) + "(?!\\p{L})"
    );

    private static final Pattern FIRST_WORD = Pattern.compile("(?U)^\\p{L}+");

    List<ActOccurrence> all() {
        List<LegalReferenceWording> wordings = LegalReferenceWording.in(this.parsed());
        List<ActOccurrence> introductions = wordings.stream()
            .flatMap(this::introductions).toList();
        Stream<ActOccurrence> uses = wordings.stream()
            .flatMap(wording -> this.uses(wording, introductions));
        return Stream.concat(introductions.stream(), uses)
            .sorted(Comparator.comparingInt(ActOccurrence::offset)).distinct().toList();
    }

    /**
     * Finds the full title of an introduced act written again, word for word apart from the case of
     * its first word, as "ustawy" for the introduced "ustawa".
     *
     * <p>A title written again with its abbreviation in parentheses is another introduction, and a
     * title right after a statutory unit is a reference that names its act by the title, so neither
     * is a use of the title alone.
     *
     * @param introduction the introduced abbreviation with its title
     * @param occurrences  every abbreviation occurrence of the document
     * @return the later uses of the title, in every prose owner
     */
    Stream<ActTitleUse> titles(ActOccurrence introduction, List<ActOccurrence> occurrences) {
        String title = introduction.introduction().orElseThrow().title().strip();
        Matcher first = FIRST_WORD.matcher(title);
        if (!first.find() || first.end() == title.length()) {
            return Stream.empty();
        }
        String rest = Pattern.quote(title.substring(first.end()).strip()).replaceAll("\\s+", "\\\\E\\\\s+\\\\Q");
        Pattern repeated = Pattern.compile("(?U)(?<![\\p{L}\\p{N}_])(\\p{L}+)\\s+" + rest + "(?![\\p{L}\\p{N}_])");
        String head = first.group();
        Set<String> lemmas = lemmas(head);
        return LegalReferenceWording.in(this.parsed()).stream().flatMap(
            wording -> repeated.matcher(wording.text()).results()
                .filter(match -> match.group(1).equals(head) || shared(lemmas, lemmas(match.group(1))))
                .filter(match -> unreferenced(wording.text(), match.start()))
                .map(match -> new ActTitleUse(wording, match.start(), match.end(), this.offset(wording, match.start())))
        ).filter(use -> use.offset() > introduction.offset()).filter(use -> alone(use, occurrences));
    }

    private static boolean alone(ActTitleUse use, List<ActOccurrence> occurrences) {
        return occurrences.stream().filter(other -> other.wording().equals(use.wording()))
            .flatMap(other -> other.introduction().stream())
            .noneMatch(title -> title.start() <= use.start() && use.start() < title.end());
    }

    private static Set<String> lemmas(String word) {
        return new WordReadings(Language.POLISH).of(word).stream().map(WordReadings::lemma)
            .collect(Collectors.toUnmodifiableSet());
    }

    private static boolean shared(Set<String> one, Set<String> other) {
        return one.stream().anyMatch(other::contains);
    }

    private static boolean unreferenced(String text, int start) {
        return new LegalReferenceGrammar(text).units().stream()
            .noneMatch(unit -> unit.match().end() <= start && text.substring(unit.match().end(), start).isBlank());
    }

    private Stream<ActOccurrence> introductions(LegalReferenceWording wording) {
        Stream<ActOccurrence> direct = DIRECT.matcher(wording.text()).results()
            .flatMap(match -> this.introduction(wording, match, true).stream());
        Stream<ActOccurrence> rejected = PolishLegalNotation.introductionPatterns().stream()
            .flatMap(
                pattern -> Pattern.compile("(?Ui)" + pattern.replace("{short}", SHORT))
                    .matcher(wording.text()).results()
            ).flatMap(match -> this.introduction(wording, match, false).stream());
        return Stream.concat(direct, rejected);
    }

    private Optional<ActOccurrence> introduction(LegalReferenceWording wording, MatchResult match, boolean direct) {
        ActToken token = token(match, "short");
        ActTitles titles = new ActTitles(wording.text());
        return titles.before(match.start()).filter(_ -> candidate(token))
            .filter(
                _ -> LegalSourceCatalog.euActNumber().matcher(wording.text()).results()
                    .noneMatch(number -> number.start() <= token.start() && token.end() <= number.end())
            ).map(
                head -> new ActOccurrence(
                    wording, token, Optional.of(
                        new ActIntroduction(
                            head.first().start(), match.end(), titles.lettersFrom(head, match.start()), direct,
                            wording.text().substring(head.first().start(), match.start()),
                            titles.undashed(head, match.start())
                        )
                    ), this.offset(wording, token.start())
                )
            );
    }

    private Stream<ActOccurrence> uses(LegalReferenceWording wording, List<ActOccurrence> introductions) {
        Stream<ActToken> dotted = new ActAbbreviationCandidate(wording.text()).dotted().stream()
            .map(match -> new ActToken(match.group(), match.start(), match.end()))
            .filter(token -> token.written().codePoints().anyMatch(Character::isLowerCase))
            .filter(token -> !quantity(wording.text(), token));
        Stream<ActToken> referenced = new LegalReferenceGrammar(wording.text()).units().stream()
            .flatMap(unit -> this.following(wording.text(), unit.match().end()).stream())
            .filter(token -> !label(wording.text(), token));
        Stream<String> established = PolishLegalNotation.establishedActs().stream()
            .filter(EstablishedAct::introduced).map(EstablishedAct::name);
        Stream<ActToken> known = Stream.concat(
            introductions.stream().filter(ActOccurrences::matching)
                .map(introduction -> introduction.token().canonical()), established
        ).distinct().flatMap(canonical -> known(wording.text(), canonical))
            .filter(token -> new LegalNotationSpans(wording.text()).outside(token.start(), token.end()));
        return Stream.of(dotted, referenced, known).flatMap(stream -> stream).distinct()
            .map(token -> new ActOccurrence(wording, token, Optional.empty(), this.offset(wording, token.start())))
            .filter(use -> introductions.stream().noneMatch(introduction -> introduction.offset() == use.offset()));
    }

    private Optional<ActToken> following(String text, int end) {
        Optional<ActToken> shaped = new ActAbbreviationCandidate(text).after(end).map(
            match -> token(match, "abbreviation")
        );
        return shaped.or(
            () -> BARE.matcher(text).region(end, text.length()).results().findFirst()
                .map(match -> token(match, "short")).filter(ActOccurrences::candidate)
        );
    }

    private static Stream<ActToken> known(String text, String canonical) {
        String letters = canonical.replace(".", "");
        return Stream.of(letters, canonical).flatMap(
            form -> Pattern.compile(
                "(?U)(?<![\\p{L}\\p{N}_.])" + Pattern.quote(form) + "(?![\\p{L}\\p{N}_.])",
                Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
            ).matcher(text).results()
        ).map(match -> new ActToken(match.group(), match.start(), match.end()));
    }

    /*
     * A catalog unit label after a designation, as "zd." in "art. 100 zd. 1", continues the
     * reference rather than naming the cited act.
     */
    private static boolean label(String text, ActToken token) {
        return UNIT_LABEL.matcher(text).region(token.start(), text.length()).lookingAt();
    }

    private static boolean quantity(String text, ActToken token) {
        return PolishLegalNotation.quantityAbbreviations().stream()
            .anyMatch(abbreviation -> abbreviation.completes(text, token.written(), token.start()));
    }

    private static boolean matching(ActOccurrence introduction) {
        return introduction.introduction().filter(title -> title.matches(introduction.token())).isPresent();
    }

    private static boolean candidate(ActToken token) {
        return token.written().contains(".") || token.written().matches("\\p{Lu}{2,}")
            || new WordReadings(Language.POLISH).of(token.written()).isEmpty();
    }

    private static ActToken token(MatchResult match, String group) {
        return new ActToken(match.group(group), match.start(group), match.end(group));
    }

    private int offset(LegalReferenceWording wording, int at) {
        return new AcronymOccurrences(this.parsed()).offset(
            wording.source().firstLine(), wording.source().firstColumn()
        )
            + wording.offset() + at;
    }
}
