package eu.ciechanowiec.adocent.rule.convention;

import eu.ciechanowiec.adocent.document.language.ParagraphLanguages;
import eu.ciechanowiec.adocent.document.line.QuotationLines;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.document.wording.LanguageMarks;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.ConventionNumberMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.notation.LegalIdentifiers;
import eu.ciechanowiec.adocent.notation.LegalUnitReferences;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.WordedLine;
import eu.ciechanowiec.adocent.vocabulary.Vocabulary;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Requires the one notation the document's language writes an amount or a quantity in.
 *
 * <p>Polish writes a decimal comma and groups the digits of a number of five or more digits with
 * spaces, as in {@code 121 301,00 zł}, and writes a four-digit number without a space, as in
 * {@code 7000 zł}. English writes a decimal point and groups the digits of a number of four or more
 * digits with commas, as in {@code $121,301.00}. A whole amount takes no closing {@code ,-} in either
 * language.
 *
 * <p>Only a number whose notation shows it is a quantity is read. A number grouped with periods
 * together with a decimal comma, a closing {@code ,-}, two or more period groups, or a currency
 * beside it is a quantity in the notation of another language. A number grouped with spaces is a
 * written quantity. An ungrouped number or a decimal of the other language counts only beside a
 * currency, because a year, an identifier, a version and a time look the same without one. A number
 * inside a quotation, code, a legal identifier, a statutory unit reference, a declared name or a
 * passage marked as another language keeps its notation.
 *
 * @param vocabulary the exact names whose notation is preserved
 */
record NumberFormat(Vocabulary vocabulary) implements BuiltInCheck {

    private static final String GROUP = "[ \\u00A0\\u202F]";

    private static final String WHOLE
        = "(?<whole>\\d{1,3}(?:(?<separator>%s|\\.%s)\\d{3})(?:\\k<separator>\\d{3})*|\\d+)";

    private static final Pattern POLISH = Pattern.compile(
        "(?<![\\p{L}\\p{N}_.,+/])(?<!\\d" + GROUP + ")" + WHOLE.formatted(GROUP, "")
            + "(?<fraction>,\\d+|,-|\\.\\d{1,2}(?!\\d))?" + "(?![\\p{L}\\p{N}_]|[.,/]\\p{N}|" + GROUP + "\\p{N})"
    );

    private static final Pattern ENGLISH = Pattern.compile(
        "(?<![\\p{L}\\p{N}_.,+/])(?<!\\d" + GROUP + ")" + WHOLE.formatted(GROUP, "|,")
            + "(?<fraction>\\.\\d+|,\\d{1,2}(?!\\d)|,-)?" + "(?![\\p{L}\\p{N}_]|[.,/]\\p{N}|" + GROUP + "\\p{N})"
    );

    private static final Pattern LABEL = Pattern.compile(
        "(?i)(?<![\\p{L}\\p{N}_])(?:nr|no\\.?|poz\\.|s\\.|str\\.|p\\.|pp\\.|tel\\.?|fax|faks)\\h*$"
    );

    private static final Pattern QUOTED = Pattern.compile("\"[^\"\\n]+\"");

    private static final Pattern NOT_DIGIT = Pattern.compile("\\D");

    private static final int GROUPED = 3;

    private static final int FOUR = GROUPED + 1;

    @Override
    public RuleId id() {
        return ConventionChecks.rule("NumberFormat");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        Language language = parsed.document().language();
        DocumentSource masked = new AuthorWording(parsed).masked();
        Set<Integer> quotes = new QuotationLines(parsed.document().source()).lines();
        Set<Integer> routed = parsed.wording().isPresent() ? new ParagraphLanguages(parsed).routedLines() : Set.of();
        return IntStream.rangeClosed(1, masked.count())
            .filter(index -> !quotes.contains(index) && !routed.contains(index))
            .mapToObj(index -> new WordedLine(masked.at(index)))
            .filter(line -> !line.wording().isBlank())
            .flatMap(line -> this.on(line, language))
            .toList();
    }

    private Stream<Finding> on(WordedLine line, Language language) {
        String text = line.wording();
        Kept kept = new Kept(text);
        return (language == Language.POLISH ? POLISH : ENGLISH).matcher(text).results()
            .filter(number -> !kept.holds(number) && this.vocabulary().outsideName(text, number.start(), number.end()))
            .flatMap(number -> defect(text, number, language).stream())
            .map(defect -> line.found(defect.number(), defect.message(), defect.repair()));
    }

    private static Optional<Defect> defect(String text, MatchResult number, Language language) {
        String separator = Optional.ofNullable(number.group("separator")).orElse("");
        String whole = NOT_DIGIT.matcher(number.group("whole")).replaceAll("");
        String fraction = Optional.ofNullable(number.group("fraction")).orElse("");
        boolean money = MoneyContext.money(text, number.start(), number.end());
        boolean spaced = !separator.isEmpty() && !".".equals(separator) && !",".equals(separator);
        if (spaced && LABEL.matcher(text.substring(0, number.start())).find()) {
            return Optional.empty();
        }
        Written written = new Written(whole, fraction, separator, number.group("whole").split("\\D+").length);
        Optional<ConventionNumberMessage> reason = language == Language.POLISH
            ? written.polish(money, spaced)
            : written.english(money, MoneyContext.marked(text, number.start(), number.end()), spaced);
        return reason.map(
            why -> {
                String repair = written.rendered(language);
                WordingCatalog wording = WordingCatalog.carried();
                String message = wording.formatted(
                    ConventionNumberMessage.NUMBER_WRITE, language, repair, wording.text(why, language)
                );
                return new Defect(number, message, repair);
            }
        );
    }

    /*
     * One number as written: its digits before the decimal separator, what follows them, how its
     * groups are separated, and how many groups it has.
     */
    private record Written(String whole, String fraction, String separator, int groups) {

        Optional<ConventionNumberMessage> polish(boolean money, boolean spaced) {
            return first(
                new Reason(
                    this.dotted() && (money || this.loose()),
                    this.whole().length() > FOUR ? ConventionNumberMessage.POLISH_PERIODS
                        : ConventionNumberMessage.POLISH_FOUR_DIGITS
                ),
                new Reason(this.dashed(), ConventionNumberMessage.WHOLE_AMOUNT),
                new Reason(money && this.fraction().startsWith("."), ConventionNumberMessage.POLISH_DECIMAL_COMMA),
                new Reason(spaced && this.whole().length() == FOUR, ConventionNumberMessage.POLISH_FIVE_DIGITS),
                new Reason(this.ungrouped(FOUR) && money, ConventionNumberMessage.POLISH_GROUPING)
            );
        }

        Optional<ConventionNumberMessage> english(boolean money, boolean marked, boolean spaced) {
            boolean amount = this.whole().length() > FOUR ? money : marked;
            return first(
                new Reason(this.dotted() && this.loose(), ConventionNumberMessage.ENGLISH_PERIODS),
                new Reason(this.dashed(), ConventionNumberMessage.WHOLE_AMOUNT),
                new Reason(money && this.decimal(), ConventionNumberMessage.ENGLISH_DECIMAL_POINT),
                new Reason(spaced, ConventionNumberMessage.ENGLISH_SPACES),
                new Reason(this.ungrouped(GROUPED) && amount, ConventionNumberMessage.ENGLISH_GROUPING)
            );
        }

        String rendered(Language language) {
            return language == Language.POLISH ? this.written(FOUR, " ", ",") : this.written(GROUPED, ",", ".");
        }

        private String written(int longest, String grouping, String decimal) {
            String grouped = this.whole().length() > longest ? group(this.whole(), grouping) : this.whole();
            boolean fractional = this.fraction().length() > 1 && !this.dashed();
            return fractional ? grouped + decimal + this.fraction().substring(1) : grouped;
        }

        private boolean dotted() {
            return ".".equals(this.separator());
        }

        private boolean dashed() {
            return ",-".equals(this.fraction());
        }

        private boolean decimal() {
            return this.fraction().startsWith(",") && !this.dashed();
        }

        /*
         * A period group that only a grouping can explain: one beside a decimal comma, a closing
         * dash, or a second period group.
         */
        private boolean loose() {
            return this.decimal() || this.dashed() || this.groups() > 2;
        }

        private boolean ungrouped(int longest) {
            return this.separator().isEmpty() && this.whole().length() > longest;
        }

        private static Optional<ConventionNumberMessage> first(Reason... reasons) {
            return Stream.of(reasons).filter(Reason::applies).map(Reason::why).findFirst();
        }

        private static String group(String digits, String separator) {
            StringBuilder grouped = new StringBuilder(digits);
            for (int at = digits.length() - GROUPED; at > 0; at -= GROUPED) {
                grouped.insert(at, separator);
            }
            return grouped.toString();
        }
    }

    private record Reason(boolean applies, ConventionNumberMessage why) {
    }

    private record Defect(MatchResult number, String message, String repair) {
    }

    /*
     * The stretches of a line whose numbers keep their notation: quotations, legal identifiers,
     * statutory unit references and passages marked as another language.
     */
    private record Kept(String text, List<MatchResult> spans, LegalIdentifiers identifiers) {

        Kept(String text) {
            this(
                text, Stream.of(
                    QUOTED.matcher(text).results(), LanguageMarks.SPAN.matcher(text).results(),
                    new LegalUnitReferences(text).matches().stream()
                ).flatMap(matches -> matches).toList(), new LegalIdentifiers(text)
            );
        }

        /*
         * A number that begins inside a kept stretch belongs to it, as the designation 2 does in
         * ust. 2 100 osób, even where the digits after it run past the stretch.
         */
        boolean holds(MatchResult number) {
            int start = number.start();
            return this.identifiers().holds(start, start + 1) || this.spans().stream()
                .anyMatch(span -> span.start() <= start && start < span.end());
        }
    }
}
