package eu.ciechanowiec.adocent.rule.polish;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.notation.LegalSourceCatalog;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.languagetool.AnalyzedToken;

/**
 * Catalog-backed title contexts distinguish a named act from an isolated common word.
 *
 * @param text the wording of one independent prose owner
 */
record ActTitles(String text) {

    private static final Pattern WORD = Pattern.compile("\\p{L}+");

    private static final Pattern DATE = Pattern.compile(
        "(?U)\\bz\\s+(?:dnia\\s+)?[0-9]{1,2}\\s+\\p{L}+\\s+[0-9]{4}\\s+r\\."
    );

    private static final Pattern SUBJECT = Pattern.compile("(?U)^\\s+(?:o|w\\s+sprawie)\\s+\\p{L}");

    private static final Pattern ISSUER = Pattern.compile("(?U)^\\s+\\p{Lu}\\p{Ll}+(?:\\s+(?:i\\s+)?\\p{Lu}\\p{Ll}+)*");

    private static final Pattern NUMBER = Pattern.compile("(?U)\\b(?:nr|Nr)\\s+[0-9/]+\\s*");

    private static final Pattern LEADING_SPACE = Pattern.compile("(?U)\\s*");

    /*
     * An official title separates its title head with a hyphen. An en dash or em dash in its place is
     * a typographic variant that Markup.NoDashes reports, so it still separates the letters here.
     */
    private static final Pattern DASH = Pattern.compile("(?U)\\s+[-\\u2013\\u2014]\\s+");

    private static final Pattern NEXT_WORDS = Pattern.compile("(?U)^\\s+(\\p{L}+)(?:\\s+(\\p{L}+))?");

    private static final Pattern BREAK = Pattern.compile("[.!?;\\u0000]");

    List<ActHeadSpan> heads() {
        List<MatchResult> words = WORD.matcher(this.text()).results().toList();
        List<ActHead> heads = cataloguedHeads();
        return IntStream.range(0, words.size()).boxed().flatMap(
            at -> heads.stream()
                .filter(head -> head.matches(words, at))
                .filter(head -> this.connected(words, at, head.words().size()))
                .filter(head -> !head.proper() || singular(words.get(at).group()))
                .map(head -> new ActHeadSpan(head, words.get(at), words.get(at + head.words().size() - 1).end()))
        ).sorted(Comparator.comparingInt(span -> span.first().start())).toList();
    }

    private boolean connected(List<MatchResult> words, int at, int count) {
        return IntStream.range(at + 1, at + count)
            .allMatch(
                index -> this.text().substring(words.get(index - 1).end(), words.get(index).start())
                    .matches("(?U)\\s+")
            );
    }

    /*
     * A title names one act, so a proper head in the plural, as "Praw" in "Rzecznik Praw
     * Obywatelskich", belongs to another name.
     */
    private static boolean singular(String word) {
        List<AnalyzedToken> readings = new WordReadings(Language.POLISH).of(word);
        return readings.isEmpty() || readings.stream().anyMatch(reading -> WordReadings.tagged(reading, "subst:sg"));
    }

    boolean title(ActHeadSpan head) {
        return this.title(head, false);
    }

    private boolean title(ActHeadSpan head, boolean introduction) {
        String tail = this.text().substring(head.end());
        return marked(head, tail) || tail.matches("(?Us)^\\s+[-\\u2013\\u2014]\\s+\\p{Lu}.*")
            || this.properTitle(head, tail, introduction);
    }

    private boolean properTitle(ActHeadSpan head, String tail, boolean introduction) {
        boolean name = head.head().words().size() > 1 || this.named(tail, introduction);
        boolean distinctive = introduction || !ordinary(head);
        return head.head().proper() && name && distinctive;
    }

    private static boolean marked(ActHeadSpan head, String tail) {
        boolean dated = DATE.matcher(tail).lookingAt() || DATE.matcher(tail.stripLeading()).lookingAt();
        boolean issued = !head.head().proper() && ISSUER.matcher(tail).find();
        return SUBJECT.matcher(tail).find() || dated || issued;
    }

    private static boolean ordinary(ActHeadSpan head) {
        if (Character.isUpperCase(head.first().group().codePointAt(0))) {
            return false;
        }
        WordReadings readings = new WordReadings(Language.POLISH);
        return Stream.of(head.first().group(), head.head().words().getFirst())
            .flatMap(word -> readings.of(word).stream()).anyMatch(reading -> !WordReadings.tagged(reading, "subst:"));
    }

    private boolean named(String tail, boolean introduction) {
        Matcher next = NEXT_WORDS.matcher(tail);
        return next.find() && named(next, introduction);
    }

    private static boolean named(Matcher next, boolean introduction) {
        String word = next.group(1);
        WordReadings readings = new WordReadings(Language.POLISH);
        boolean preposition = readings.of(word).stream().anyMatch(reading -> WordReadings.tagged(reading, "prep:"));
        boolean adjective = readings.of(word).stream().anyMatch(reading -> WordReadings.tagged(reading, "adj:"));
        boolean qualified = Optional.ofNullable(next.group(2)).stream().flatMap(part -> readings.of(part).stream())
            .anyMatch(reading -> WordReadings.tagged(reading, "adj:"));
        boolean noun = readings.of(word).stream().anyMatch(reading -> WordReadings.tagged(reading, "subst:"));
        boolean identified = introduction || qualified;
        boolean namedNoun = noun && identified;
        boolean named = Character.isUpperCase(word.codePointAt(0)) || adjective || namedNoun;
        return !preposition && named;
    }

    Optional<ActHeadSpan> before(int end) {
        return this.heads().stream().filter(head -> head.end() < end).filter(head -> this.title(head, true))
            .filter(head -> clean(this.text().substring(head.first().start(), end)))
            .min(Comparator.comparingInt(head -> head.first().start()));
    }

    private static boolean clean(String title) {
        String undated = DATE.matcher(title).replaceAll(" ");
        return !BREAK.matcher(undated).find();
    }

    String lettersFrom(ActHeadSpan head, int end) {
        String title = this.text().substring(head.first().start(), end).strip();
        Matcher dash = DASH.matcher(title);
        if (dash.find()) {
            return title.substring(dash.end());
        }
        return this.undashed(head, end).map(undashed -> this.text().substring(undashed.start(), end).strip())
            .orElseGet(() -> this.formLetters(head, end));
    }

    private String formLetters(ActHeadSpan head, int end) {
        String form = this.text().substring(head.first().start(), head.end());
        String tail = this.text().substring(head.end(), end);
        String unissued = head.head().proper() ? tail : ISSUER.matcher(tail).replaceFirst(" ");
        String unnumbered = LegalSourceCatalog.euActNumber().matcher(unnumbered(unissued)).replaceAll(" ");
        return form + " " + DATE.matcher(unnumbered).replaceAll(" ").strip();
    }

    /**
     * Finds a proper title head written directly after the date of a common form without the hyphen
     * that an official title places before it, as "Ordynacja" in "ustawa z 29 sierpnia 1997 r.
     * Ordynacja podatkowa".
     *
     * @param head the title's common legal form
     * @param end  the exclusive end of the title
     * @return the proper title head's first word, when the hyphen is missing
     */
    Optional<MatchResult> undashed(ActHeadSpan head, int end) {
        boolean dashed = DASH.matcher(this.text().substring(head.first().start(), end)).find();
        Matcher date = DATE.matcher(this.text()).region(head.end(), end);
        Matcher space = LEADING_SPACE.matcher(this.text()).region(head.end(), end);
        boolean dated = space.lookingAt() && date.region(space.end(), end).lookingAt();
        return head.head().proper() || dashed || !dated ? Optional.empty() : this.heads().stream()
            .filter(other -> other.head().proper())
            .map(ActHeadSpan::first)
            .filter(first -> first.start() > date.end() && first.start() < end)
            .filter(first -> this.text().substring(date.end(), first.start()).matches("(?U)\\s+"))
            .findFirst();
    }

    private static String unnumbered(String tail) {
        return NUMBER.matcher(tail).replaceAll(" ");
    }

    private static List<ActHead> cataloguedHeads() {
        Stream<ActHead> forms = LegalSourceCatalog.forms().stream()
            .filter(form -> List.of("source.type.polishAct", "source.type.euAct").contains(form.type()))
            .map(form -> new ActHead(form.lemma(), "proper".equals(form.letterCase())));
        return Stream.concat(forms, LegalSourceCatalog.titleHeads().stream().map(head -> new ActHead(head, true)))
            .distinct().toList();
    }
}
