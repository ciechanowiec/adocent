package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.facts.SourceSpan;
import eu.ciechanowiec.adocent.facts.message.TerminologyMessage;
import eu.ciechanowiec.adocent.rule.wording.WordReadings;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Single words and two-word spellings one document writes in more than one form.
 *
 * <p>Two forms are one word when they differ only in how its parts are joined, closed as in
 * "filesystem", hyphenated as in "file-system" or open as in "file system", or in an accent that is
 * not a letter of the document's alphabet. English has no such letters, so every accent counts, while
 * Polish keeps ą, ć, ę, ł, ń, ó, ś, ź and ż, so "ze" and "że" remain two words. Case is never compared
 * here: a capital belongs to the comparison of terms. The form the document writes most often is the
 * form of the word, the earliest winning a tie, and every occurrence of another form is reported.
 *
 * <p>English hyphenates a compound that modifies the word after it and writes the same words open
 * elsewhere, as in "short-term loans" and "in the short term". A hyphenated English form followed
 * directly by another word is therefore never compared with the open form, unless its first part is
 * an adverb ending in -ly, which English never hyphenates. Polish hyphenates a compound the same way
 * wherever it stands. An open form counts only when both its words can name or describe, or when an
 * -ly adverb opens it, so "may be" never pairs with "maybe" nor "not able" with "notable". An English
 * open form whose second word can be an adverb and which stands directly before a determiner, a
 * possessive or a number is a verb followed by an adverb, as in "read only the relevant sections",
 * because a compound such as "read-only" never stands there, so that open form is not read either. A
 * hyphenated form opened by a function word, such as "re-sign", names another word than its closed
 * form. A word inside a domain name, an abbreviation or an apostrophe form, and a word
 * joined to digits, is not read at all, and neither is a capitalized form inside a longer name.
 *
 * @param reading the reading of words in the document's language
 */
record WordForms(TermReading reading) {

    private static final String PART = "\\p{L}[\\p{L}\\p{M}]*";

    private static final Pattern CHAIN = Pattern.compile(
        "(?<![\\p{L}\\p{M}\\p{N}_'\\u2019@/\\\\.-])" + PART + "(?:-" + PART + ")*"
            + "(?![\\p{L}\\p{M}\\p{N}_'\\u2019@/\\\\-]|\\.[\\p{L}\\p{N}])"
    );

    private static final Pattern FOLLOWED = Pattern.compile("^ +[*_]*\\p{L}");

    private static final Pattern NEXT = Pattern.compile("^ +[*_]*(" + PART + "|\\p{N})");

    private static final Set<String> PHRASE_OPENING = Set.of("DT", "PDT", "PRP$", "CD");

    private static final Set<String> ADVERB_TAGS = Set.of("RB");

    private static final String HYPHEN = "-";

    private static final String SPACE = " ";

    private static final String ADVERB = "ly";

    private static final String POLISH_LETTERS = "ąćęłńóśźż";

    /**
     * Finds the occurrences written in another form than the document's form of the word.
     *
     * @param lines the lines of author wording to read, in document order, without headings
     * @return a finding at every such occurrence
     */
    List<Finding> findings(List<SourceLine> lines) {
        List<Written> written = lines.stream().flatMap(line -> this.written(line).stream()).toList();
        Language language = this.reading().language();
        return this.grouped(written).stream()
            .map(group -> group.stream().filter(this::readable).toList())
            .filter(WordForms::varied)
            .flatMap(group -> group.stream().flatMap(form -> departure(form, group, language).stream()))
            .toList();
    }

    private List<Written> written(SourceLine line) {
        String text = TermLine.unquoted(line.text());
        List<MatchResult> chains = CHAIN.matcher(text).results().toList();
        ChainedName names = new ChainedName(text, chains);
        List<Written> forms = new ArrayList<>();
        for (int index = 0; index < chains.size(); index++) {
            MatchResult chain = chains.get(index);
            int parts = chain.group().split(HYPHEN, -1).length;
            if (parts < 3 && names.outside(index, index)) {
                forms.add(this.joined(line, text, chain, parts));
            }
            open(line, names, index).ifPresent(forms::add);
        }
        return forms;
    }

    private static Optional<Written> open(SourceLine line, ChainedName names, int index) {
        String text = names.text();
        List<MatchResult> chains = names.chains();
        MatchResult chain = chains.get(index);
        boolean paired = index + 1 < chains.size() && !chain.group().contains(HYPHEN);
        boolean opened = paired && opens(text, chain, chains.get(index + 1));
        return opened && names.outside(index, index + 1)
            ? Optional.of(new Written(line, chain.start(), chains.get(index + 1).end(), Joining.OPEN, false))
            : Optional.empty();
    }

    private Written joined(SourceLine line, String text, MatchResult chain, int parts) {
        boolean hyphenated = parts == 2;
        String first = chain.group().split(HYPHEN, -1)[0];
        boolean followed = hyphenated && FOLLOWED.matcher(text.substring(chain.end())).find();
        boolean modifying = followed && this.english() && !this.adverb(first);
        Joining joining = hyphenated ? Joining.HYPHENATED : Joining.CLOSED;
        return new Written(line, chain.start(), chain.end(), joining, modifying);
    }

    private static boolean opens(String text, MatchResult first, MatchResult second) {
        return !second.group().contains(HYPHEN) && ChainedName.adjacent(text, first, second);
    }

    private Collection<List<Written>> grouped(List<Written> written) {
        Map<String, List<Written>> groups = written.stream()
            .collect(Collectors.groupingBy(this::key, LinkedHashMap::new, Collectors.toList()));
        return groups.values().stream().filter(WordForms::varied).toList();
    }

    private static boolean varied(List<Written> group) {
        return group.stream().map(Written::form).distinct().count() > 1;
    }

    private boolean readable(Written form) {
        List<String> parts = form.parts();
        return switch (form.joining()) {
            case CLOSED -> true;
            case HYPHENATED -> this.reading().contentWord(parts.getFirst());
            case OPEN -> this.openReadable(parts.getFirst(), parts.getLast()) && !this.verbAndAdverb(form);
        };
    }

    private boolean openReadable(String first, String second) {
        boolean naming = this.nominal(first) && this.nominal(second);
        boolean modified = this.adverb(first) && this.reading().contentWord(second);
        return naming || modified;
    }

    /*
     * A compound never stands directly before a determiner, a possessive or a number, while a verb
     * followed by an adverb such as "only" does, so such an open form holds two words.
     */
    private boolean verbAndAdverb(Written form) {
        boolean adverbial = this.english() && tagged(form.parts().getLast(), ADVERB_TAGS);
        Matcher next = NEXT.matcher(form.following());
        return adverbial && next.find() && opening(next.group(1));
    }

    private static boolean opening(String word) {
        return Character.isDigit(word.codePointAt(0)) || tagged(word, PHRASE_OPENING);
    }

    private static boolean tagged(String word, Set<String> tags) {
        return new WordReadings(Language.ENGLISH).of(word).stream()
            .anyMatch(token -> tags.contains(token.getPOSTag()));
    }

    private boolean nominal(String word) {
        return this.reading().lemma(word).isPresent();
    }

    private boolean adverb(String word) {
        String lowered = word.toLowerCase(Locale.ROOT);
        return this.english() && lowered.length() > ADVERB.length() + 1 && lowered.endsWith(ADVERB);
    }

    private boolean english() {
        return this.reading().language() == Language.ENGLISH;
    }

    /*
     * Each occurrence is weighed against the forms it can be compared with: an open form never meets a
     * hyphenated modifier, and the reverse.
     */
    private static Optional<Finding> departure(Written form, List<Written> group, Language language) {
        List<Written> comparable = group.stream().filter(other -> comparable(form, other)).toList();
        Map<String, Long> counts = comparable.stream()
            .collect(Collectors.groupingBy(Written::form, Collectors.counting()));
        Map<String, Written> firsts = comparable.stream()
            .collect(Collectors.toMap(Written::form, Function.identity(), (earlier, _) -> earlier, LinkedHashMap::new));
        BinaryOperator<Written> commoner = (earlier, later) -> counts.getOrDefault(later.form(), 0L)
            > counts.getOrDefault(earlier.form(), 0L) ? later : earlier;
        Written chosen = firsts.values().stream().reduce(commoner).orElse(form);
        return Optional.of(chosen)
            .filter(choice -> !choice.form().equals(form.form()))
            .map(choice -> form.found(choice, language));
    }

    private static boolean comparable(Written form, Written other) {
        boolean same = form.form().equals(other.form());
        boolean modifierFirst = form.modifying() && other.joining() == Joining.OPEN;
        boolean modifierSecond = other.modifying() && form.joining() == Joining.OPEN;
        return same || !(modifierFirst || modifierSecond);
    }

    private String key(Written form) {
        String closed = form.form().replace(HYPHEN, "").replace(SPACE, "");
        return this.english() ? folded(closed) : polishFolded(closed);
    }

    private static String polishFolded(String text) {
        return text.codePoints()
            .mapToObj(Character::toString)
            .map(letter -> POLISH_LETTERS.contains(letter) ? letter : folded(letter))
            .collect(Collectors.joining());
    }

    private static String folded(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /**
     * How the parts of a written form are joined.
     */
    private enum Joining {

        CLOSED,
        HYPHENATED,
        OPEN
    }

    /**
     * One occurrence of a form.
     *
     * @param line      the line the form is written on, masked down to author wording
     * @param start     the zero-based column the form starts at
     * @param end       the zero-based column after the form
     * @param joining   how the parts of the form are joined
     * @param modifying whether the form is hyphenated and followed directly by the word it modifies
     */
    private record Written(SourceLine line, int start, int end, Joining joining, boolean modifying) {

        private String written() {
            return this.line().text().substring(this.start(), this.end());
        }

        private String form() {
            return this.written().toLowerCase(Locale.ROOT);
        }

        private String following() {
            return TermLine.unquoted(this.line().text()).substring(this.end());
        }

        private List<String> parts() {
            return List.of(this.written().split("[ -]"));
        }

        private Finding found(Written chosen, Language language) {
            SourceSpan span = new SourceSpan(
                this.line().path(), this.line().number(), this.start() + 1, this.line().number(), this.end()
            );
            String message = WordingCatalog.carried().formatted(
                TerminologyMessage.TERM_VARIANT, language, this.written(), chosen.written()
            );
            return new Finding(span, message, Optional.empty());
        }
    }
}
