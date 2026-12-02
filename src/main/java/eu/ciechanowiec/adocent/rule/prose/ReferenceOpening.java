package eu.ciechanowiec.adocent.rule.prose;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Paragraph;
import eu.ciechanowiec.adocent.facts.ParagraphLocation;
import eu.ciechanowiec.adocent.facts.ParsedDocument;
import eu.ciechanowiec.adocent.facts.ProseSentenceMessage;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.wording.Bilingual;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Rejects a paragraph that opens by referring back to an earlier paragraph with a pronoun, a
 * shorthand, a comparative word or another word standing in for what that paragraph named, instead of
 * the name itself.
 *
 * <p>A paragraph that opens with they, it, such a name or this amount, or with oni, taki or ta kwota,
 * points at something the paragraph does not name: whatever the word stands for, it was named in an
 * earlier paragraph, and the reader has to find it there. Inside a paragraph the same word can point
 * at the sentence before it, which a reader still has in mind, so only the opening of a paragraph is
 * read. The opening may be a lead-in followed by the reference, as in to make them, when it, each of
 * them, in such cases, aby je, gdy to or w takim przypadku.
 *
 * <p>The reference is a personal pronoun, a shorthand such as such, the same, the former, the above,
 * the foregoing, taki, ten sam, powyższy, wspomniany, ww. or rzeczony, a comparative word, or a
 * demonstrative. A comparative word,
 * such as other, another, the rest, otherwise, similarly, inne, pozostałe, reszta or w przeciwnym
 * razie, picks out what it names by contrast with something an earlier paragraph named. A comparative
 * word followed by what it is compared with, as in other than, similarly to, inny niż or podobnie jak,
 * is not reported, and neither is on the other hand. Polish pozostała, pozostało, pozostali and
 * pozostały are also forms of a verb, as in pozostało pięć dni, so only the forms that are adjectives
 * alone are read. A comparative word may reach a noun naming the document through the words naming a
 * part of it, as in the rest of this manual or w pozostałej części tego dokumentu. A demonstrative or a
 * comparative word followed by a noun naming
 * the document or a period of time, as in this section, this year, ta sekcja or w tym roku, points at
 * the document or at the time rather than at an earlier paragraph and is not reported. Nor is a
 * demonstrative in a paragraph that ends with a colon, since it points forward at what the colon
 * introduces, as in these are the supported formats:, nor a demonstrative in a paragraph written
 * directly under a heading or at the start of the document, which has no earlier paragraph to point at
 * and points at what the section holds, as in these rules govern access. A demonstrative followed by a
 * word of the paragraph before, as in this rental deposit after a paragraph about a rental deposit,
 * names the concept again and is not reported either, and neither is a demonstrative opening a free
 * relative clause, as in those who or ci, którzy. These exemptions belong to the demonstrative: a
 * comparative word points back under a heading and before a colon too, and other versions after a
 * paragraph about versions points at the versions that paragraph named. An opening that {@link EmptyLeadIn} reports,
 * such as it is
 * important to note that, receives only that rule's finding.
 *
 * <p>A word such as then, afterwards, later, there, potem, następnie, wtedy or tam stands for an event
 * or a place an earlier paragraph named, and the reader has to look there to learn after what, or
 * where. A lead-in may come first, as in until then or since then. The existential there of there is
 * and there's, later followed by anything but a comma or a subject, as in later versions or later this
 * year, later than and później niż, the contrastive then again, and the correlatives wtedy, gdy,
 * wówczas, gdy and tam, gdzie, which point forward at the clause that follows, are not reported. Nor is
 * such a word in a list item or a paragraph attached to one, since the list orders its items itself:
 * then opening a step follows the step before it. The adversative meanwhile and tymczasem, and the
 * deictic now, teraz, here and tu, which point at the present or the text rather than at an earlier
 * paragraph, are not read.
 *
 * <p>The paragraphs read and the place the opening is read at are those of
 * {@link ConjunctionOpening}. A pronoun, or a word such as then, written further into the opening
 * sentence, and a Polish subject the verb carries without a pronoun, are not read.
 */
record ReferenceOpening() implements BuiltInCheck {

    /*
     * An optional lead-in, then a shorthand, a pronoun, a word standing in for an earlier event or
     * place, a comparative word or a demonstrative. A
     * comparative word or a demonstrative followed by a noun naming the document or a period of time is
     * not a reference to an earlier paragraph, and a comparative word may reach that noun through the
     * words naming a part of it, as in the rest of this manual. The reference ends at a word boundary, and an
     * apostrophe after it opens a contraction, as in it's.
     */
    private static final String SHAPE = String.join(
        "",
        "(?:(?:%1$s) )?",
        "(?:(?<shorthand>%2$s)|(?<pronoun>%3$s)|(?<sequence>%8$s)",
        "|(?<comparative>(?:%6$s)(?! (?:(?:%7$s) )?(?:%5$s)(?![\\p{L}\\p{N}_])))",
        "|(?<demonstrative>(?:%4$s)(?! (?:%5$s)(?![\\p{L}\\p{N}_]))))",
        "(?![\\p{L}\\p{N}-])"
    );

    private static final Bilingual<Pattern> REFERENCES = Bilingual.of(ReferenceOpening::references);

    private static final Bilingual<Pattern> LEAD_INS = Bilingual.of(
        language -> ProseCorpus.words(ProseCorpus.of("empty-lead-in", language))
    );

    private static final String DEMONSTRATIVE = "demonstrative";

    private static final String SEQUENCE = "sequence";

    private static final Pattern HEADING = Pattern.compile("={1,6}\\s+\\S.*");

    /*
     * A blank line, a comment, an anchor or attribute list, an attribute entry and a block title.
     */
    private static final Pattern UNREAD = Pattern.compile("\\s*|//.*|\\[.*]\\s*|:[^:\\s]+:.*|\\.[^.\\s].*");

    private static final Pattern NEXT = Pattern.compile("\\s+(\\p{L}+)");

    private static final Pattern WORD = Pattern.compile("\\p{L}+");

    /*
     * The fewest letters two words share before they are read as one word, and the longest ending in
     * which they may differ.
     */
    private static final int STEM = 4;

    private static final int ENDING = 2;

    @Override
    public RuleId id() {
        return ProseReading.rule("ReferenceOpening");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        ProseReading reading = new ProseReading(parsed);
        List<Paragraph> paragraphs = reading.paragraphs();
        Reading document = new Reading(
            parsed, ParagraphOpening.indexed(reading.lines()), previous(paragraphs), listed(paragraphs)
        );
        return paragraphs.stream()
            .filter(paragraph -> paragraph.cell().isEmpty() && paragraph.prose())
            .flatMap(paragraph -> document.reported(paragraph).stream())
            .distinct()
            .toList();
    }

    /*
     * The wording of the paragraph written before each paragraph.
     */
    private static Map<ParagraphLocation, String> previous(List<Paragraph> paragraphs) {
        return IntStream.range(1, paragraphs.size())
            .boxed()
            .collect(
                Collectors.toMap(
                    index -> paragraphs.get(index).location(), index -> paragraphs.get(index - 1).text(),
                    (first, _) -> first
                )
            );
    }

    /*
     * The places of the paragraphs written in a list item, together with the paragraphs attached to
     * them by a list continuation.
     */
    private static Set<ParagraphLocation> listed(List<Paragraph> paragraphs) {
        return paragraphs.stream()
            .filter(paragraph -> paragraph.listItem().isPresent())
            .flatMap(ReferenceOpening::attached)
            .map(Paragraph::location)
            .collect(Collectors.toUnmodifiableSet());
    }

    private static Stream<Paragraph> attached(Paragraph paragraph) {
        return Stream.concat(
            Stream.of(paragraph), paragraph.continuations().stream().flatMap(ReferenceOpening::attached)
        );
    }

    private static Pattern references(Language language) {
        return Pattern.compile(
            ProseCorpus.CASELESS + SHAPE.formatted(
                joined("lead", language),
                joined("shorthand", language),
                joined("pronoun", language),
                joined(DEMONSTRATIVE, language),
                joined("document", language),
                joined("comparative", language),
                joined("part", language),
                joined(SEQUENCE, language)
            )
        );
    }

    private static String joined(String part, Language language) {
        return String.join(
            "|", new ProseCorpus(ProseCorpus.of("reference-opening-" + part, language)).entries()
        );
    }

    /*
     * What one document is read with: the document, its prose lines indexed by place, the wording of
     * the paragraph written before each paragraph, and the places of the paragraphs written in a list.
     */
    private record Reading(
        ParsedDocument parsed,
        Map<ProseAddress, ProseLine> lines,
        Map<ParagraphLocation, String> previous,
        Set<ParagraphLocation> listed
    ) {

        private Optional<Finding> reported(Paragraph paragraph) {
            String message = WordingCatalog.carried().text(
                ProseSentenceMessage.REFERENCE_OPENING, this.parsed().document().language()
            );
            return ParagraphOpening.of(paragraph, this.lines())
                .filter(opening -> opening.matched(LEAD_INS.in(this.parsed())).isEmpty())
                .flatMap(
                    opening -> opening.matched(REFERENCES.in(this.parsed()))
                        .filter(match -> !(demonstrative(match) && this.exempt(paragraph, opening, match)))
                        .filter(match -> !(sequence(match) && this.listed().contains(paragraph.location())))
                        .map(match -> opening.found(match, message))
                );
        }

        /*
         * A demonstrative points forward in a paragraph ending with a colon and in a paragraph written
         * directly under a heading or at the start of the document. A demonstrative opening the paragraph
         * without a lead-in names the concept again when the word after it repeats a word of the
         * paragraph before. After a lead-in, as in dzięki temu, the word that follows is not its noun.
         */
        private boolean exempt(Paragraph paragraph, ParagraphOpening opening, MatchResult match) {
            return paragraph.text().strip().endsWith(":") || this.underHeading(paragraph)
                || this.namesAgain(paragraph, opening, match);
        }

        /*
         * Walks back over the source lines a reader does not read as text, such as blank lines,
         * comments, anchors, attribute lists, attribute entries and block titles. A paragraph is under a
         * heading when the first line read is a heading, or when there is no line left.
         */
        private boolean underHeading(Paragraph paragraph) {
            DocumentSource source = this.parsed().document().source();
            return IntStream.iterate(paragraph.location().position() - 1, number -> number >= 1, number -> number - 1)
                .mapToObj(number -> source.at(number).text())
                .filter(text -> !UNREAD.matcher(text).matches())
                .findFirst()
                .map(text -> HEADING.matcher(text).matches())
                .orElse(true);
        }

        private boolean namesAgain(Paragraph paragraph, ParagraphOpening opening, MatchResult match) {
            String wording = opening.line().wording();
            Matcher next = NEXT.matcher(wording).region(match.end(), wording.length());
            String before = this.previous().getOrDefault(paragraph.location(), "");
            return match.start(DEMONSTRATIVE) == match.start() && next.lookingAt() && WORD.matcher(before)
                .results()
                .anyMatch(word -> related(next.group(1), word.group()));
        }

        /*
         * Two words are taken for one when they share their opening letters but for an inflectional
         * ending, as deposit and deposits, or kwota and kwotę, do.
         */
        private static boolean related(String one, String other) {
            String first = one.toLowerCase(Locale.ROOT);
            String second = other.toLowerCase(Locale.ROOT);
            int limit = Math.min(first.length(), second.length());
            int shared = (int) IntStream.range(0, limit)
                .takeWhile(index -> first.charAt(index) == second.charAt(index))
                .count();
            return first.length() >= STEM && shared >= Math.max(STEM, limit - ENDING);
        }

        private static boolean demonstrative(MatchResult match) {
            return match.start(DEMONSTRATIVE) >= 0;
        }

        /*
         * A list orders its items itself, so a word such as then opening an item, or a paragraph
         * attached to one, follows the item before it rather than an earlier paragraph.
         */
        private static boolean sequence(MatchResult match) {
            return match.start(SEQUENCE) >= 0;
        }
    }
}
