package eu.ciechanowiec.adocent.document.prose;

import eu.ciechanowiec.adocent.document.inline.FootnoteMarkup;
import eu.ciechanowiec.adocent.document.inline.ReferenceCode;
import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.wording.FormattingMarks;
import eu.ciechanowiec.adocent.document.wording.ReferenceNaming;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.Sentence;
import eu.ciechanowiec.adocent.notation.AnonymizedNames;
import eu.ciechanowiec.adocent.notation.CaseSignatures;
import eu.ciechanowiec.adocent.notation.JournalReferences;
import eu.ciechanowiec.adocent.notation.LegalReferenceGrammar;
import eu.ciechanowiec.adocent.notation.LegalUnitSpan;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * The splitting of one stretch of body prose into the sentences it is made of.
 *
 * <p>The split follows the sentence boundaries of the document language, so an abbreviation ending
 * in a full stop does not become the end of a sentence. The boundaries are read by the segmenter the
 * embedded LanguageTool release carries rather than by the one the platform offers. The platform's
 * refuses to end a sentence before a lowercase word, which is what keeps an abbreviation whole, and
 * a sentence of an AsciiDoc document opens on a lowercase word whenever it opens on a macro. Such a
 * sentence would otherwise be measured as the tail of the sentence written before it.
 *
 * <p>A footnote macro attached after sentence punctuation is blanked before the segmenter reads the
 * prose. The blank view has the same length as the source, so the punctuation is followed by the
 * whitespace the segmenter needs and every resulting offset still addresses the original source.
 * The text and span of each sentence are read from that original source, which keeps the attached
 * footnotes in the preceding sentence's source span while leaving their punctuation out of boundary
 * detection.
 *
 * <p>Monospaced spans are blanked in that view as well. A full stop inside a span, as in
 * {@code `Structure.NumberingDepth`}, belongs to an identifier rather than ending a sentence, yet the
 * segmenter would end one there before the capital letter that follows it.
 *
 * <p>A mark opening italics, bold, highlight or a role is blanked as well, because a reader is shown
 * none of them. A mark glued to an abbreviation, as in {@code _art. 5a_}, would otherwise hide the
 * abbreviation from the segmenter, which would end a sentence at its full stop.
 *
 * <p>A boundary the segmenter reads inside a link or a cross-reference is passed over, because the
 * reference renders as one run of words. The words a link shows may end in a question mark followed
 * by the caret asking for a new window, and a sentence ending between the two would hand each half of
 * the link to the rules as though it were not a reference.
 *
 * <p>A boundary read after an initial followed by a lowercase word, as in {@code Gmina Ł. z siedzibą},
 * is passed over, because a sentence never opens lowercase and the period belongs to an anonymized
 * name, as {@link AnonymizedNames} describes.
 *
 * <p>A boundary read at a period inside a name joined at least twice, such as
 * {@code Acme.Billing.Tests\Invoices}, is passed over as well, because the name is one technical
 * literal, as {@link TechnicalToken} describes.
 *
 * <p>Every sentence is measured against the source text rather than the filled-in copy of it, which
 * is what keeps the span of a sentence pointing at the wording its author wrote.
 *
 * @param fragment   the stretch of sources holding the prose
 * @param attributes the attributes filled into the sentence text
 * @param language   the language whose segmenter reads the prose
 */
public record Sentences(SourceFragment fragment, AttributeText attributes, Language language) {

    private static final String OPENERS = " \t\n([{\"'";

    private static final Pattern JOINED = Pattern.compile("(?s).+");

    /**
     * Reads the sentences of a fragment with the attributes and the language of its prose context.
     *
     * @param fragment the prose to split
     * @param context  the context the prose is read in
     */
    public Sentences(SourceFragment fragment, ProseContext context) {
        this(fragment, context.attributes(), context.language());
    }

    /**
     * Splits the prose into sentences.
     *
     * @return the sentences, in the order they are written
     */
    public List<Sentence> all() {
        String raw = this.fragment().raw();
        String masked = new ReferenceCode(FootnoteMarkup.blanked(raw)).masked();
        boolean[] referenced = ReferenceNaming.interior(masked);
        boolean[] named = TechnicalToken.interior(masked);
        List<MatchResult> references = this.references(masked);
        String segmented = opened(masked);
        List<Sentence> found = new ArrayList<>();
        int start = 0;
        int cursor = 0;
        for (String piece : SentenceBoundaries.in(segmented, this.language())) {
            cursor += piece.length();
            int end = FootnoteMarkup.attachedEnd(raw, cursor);
            boolean unprotected = outside(raw, referenced, named, end);
            if (end > start && unprotected && outsideReferences(references, end)) {
                this.sentence(raw, start, end).ifPresent(found::add);
                start = end;
            }
        }
        return List.copyOf(found);
    }

    private List<MatchResult> references(String masked) {
        List<LegalUnitSpan> units = this.language() == Language.POLISH
            ? new LegalReferenceGrammar(masked).units() : List.of();
        Stream<MatchResult> interrupted = IntStream.range(1, units.size())
            .filter(at -> units.get(at - 1).strayPeriodBefore(masked, units.get(at)))
            .mapToObj(at -> joined(masked, units.get(at - 1), units.get(at)));
        return Stream.of(
            units.stream().map(LegalUnitSpan::match), interrupted, new CaseSignatures(masked).matches().stream(),
            new JournalReferences(masked).matches(), new AnonymizedNames(masked).continuations().stream()
        ).flatMap(matches -> matches).toList();
    }

    /*
     * A stray period inside one reference, as in "art. 50a. ust. 1", is reported by the Polish
     * reference rule. The reference stays one sentence, so no rule reads "ust." as a sentence opening.
     */
    private static MatchResult joined(String masked, LegalUnitSpan before, LegalUnitSpan after) {
        Matcher joined = JOINED.matcher(masked).region(before.match().start(), after.match().end());
        return joined.matches() ? joined.toMatchResult() : before.match();
    }

    /*
     * A catalog label such as "zd." stays with its designation even when the embedded segmenter
     * does not know the abbreviation. Only an interior boundary is removed. The sentence after
     * the complete reference still starts at its original position.
     */
    private static boolean outsideReferences(List<MatchResult> references, int end) {
        return references.stream().noneMatch(reference -> reference.start() < end && end < reference.end());
    }

    /*
     * Only a mark opening emphasized words is blanked. A closing mark stays, so punctuation closing
     * emphasized words, as in _Why?_, or *Stop!* at the gate, ends no sentence it did not end before.
     */
    private static String opened(String masked) {
        String blanked = FormattingMarks.unemphasized(masked);
        StringBuilder opened = new StringBuilder(masked);
        IntStream.range(0, masked.length())
            .filter(at -> masked.charAt(at) != blanked.charAt(at) && opens(masked, blanked, at))
            .forEach(at -> opened.setCharAt(at, ' '));
        return opened.toString();
    }

    private static boolean opens(String masked, String blanked, int at) {
        int before = runStart(masked, blanked, at);
        int after = runEnd(masked, blanked, at);
        boolean glued = after < masked.length() && Character.isLetterOrDigit(masked.charAt(after));
        return glued && (before == 0 || OPENERS.indexOf(masked.charAt(before - 1)) >= 0);
    }

    private static int runStart(String masked, String blanked, int at) {
        int start = at;
        while (start > 0 && masked.charAt(start - 1) != blanked.charAt(start - 1)) {
            start -= 1;
        }
        return start;
    }

    private static int runEnd(String masked, String blanked, int at) {
        int end = at;
        while (end < masked.length() && masked.charAt(end) != blanked.charAt(end)) {
            end += 1;
        }
        return end;
    }

    private static boolean outside(CharSequence raw, boolean[] referenced, int end) {
        return end >= raw.length() || !referenced[end];
    }

    private static boolean outside(CharSequence raw, boolean[] referenced, boolean[] named, int end) {
        return outside(raw, referenced, end) && outside(raw, named, end);
    }

    private Optional<Sentence> sentence(String raw, int start, int end) {
        int opening = opening(raw, start, end);
        int closing = closing(raw, opening, end);
        if (opening >= closing) {
            return Optional.empty();
        }
        String text = this.attributes().filled(raw.substring(opening, closing));
        return Optional.of(new Sentence(text, this.fragment().spanOf(opening, closing)));
    }

    private static int opening(CharSequence raw, int start, int end) {
        int at = start;
        while (at < end && Character.isWhitespace(raw.charAt(at))) {
            at += 1;
        }
        return at;
    }

    private static int closing(CharSequence raw, int start, int end) {
        int at = end;
        while (at > start && Character.isWhitespace(raw.charAt(at - 1))) {
            at -= 1;
        }
        return at;
    }
}
