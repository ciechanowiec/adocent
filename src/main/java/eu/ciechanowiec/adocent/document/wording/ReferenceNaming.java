package eu.ciechanowiec.adocent.document.wording;

import eu.ciechanowiec.adocent.document.inline.AnchorText;
import eu.ciechanowiec.adocent.document.inline.CrossReference;
import eu.ciechanowiec.adocent.document.inline.CrossReferences;
import eu.ciechanowiec.adocent.document.inline.FootnoteMarkup;
import eu.ciechanowiec.adocent.document.inline.ReferenceText;
import eu.ciechanowiec.adocent.document.inline.ReferenceValue;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * One text read as a reader is shown it rather than as its author addressed it.
 *
 * <p>A cross-reference, a link and an inline anchor each name a place and show words beside the
 * naming. The naming is addressing rather than wording, and a rule handed the naming judges the
 * address as though the author had written it as prose: the article before a cross-reference is
 * weighed against the word the naming opens with instead of the word a reader sees. Only the naming
 * is set aside here, so the words the author chose to show stay where the author wrote them.
 *
 * <p>A reference showing no words of its own shows a reader the words the place it names supplies,
 * and those words are read here in its stead. Where the place supplies none, or where it is written
 * in another document, nothing is read in its stead, because a macro nobody is shown is not a word of
 * the sentence and reading it as one answers about text the document never says.
 *
 * <p>The text is set apart in either of two ways, because the two readers of this want opposite
 * things of it. A view that reports where wording stands wants the naming blanked and nothing put in
 * its place, so that the text keeps its length and a column of it is still the column the author
 * wrote. A reader of prose wants the naming gone and the words a reference stands for present, because
 * a run of spaces where words were is itself something a grammar checker objects to. An offset into
 * the text a reader reads is carried back to the text as written by {@link #at(int)}, which reads an
 * offset as the place a stretch of text opens at, and by {@link #past(int)}, which reads one as the
 * place a stretch of text has ended by. The two answer differently at the edge of a naming, because a
 * stretch ending where a naming begins ends before it rather than after it. A stretch of words read in
 * a reference's stead carries back to the whole of that reference, so a fault reaching from the
 * sentence into those words is reported over the reference that brought them in.
 *
 * <p>A footnote macro is taken out the same way, for a reader of it who asks to have it taken out. A
 * footnote renders as a mark rather than as wording, and a citation footnote carries the wording of
 * the source rather than of the author, so a rule weighing the sentence around it weighs words the
 * author never wrote. Only the reading LanguageTool is given asks for this, because a rule about the
 * markup itself has the macro to read and needs it where it stands.
 *
 * <p>The marks that open and close italics are taken out for the same reader, because a reader is
 * shown the slant of the words between them and never the marks. Only paired underscores that the
 * vocabulary reads as italics are taken out. An escaped, unmatched or in-word underscore is shown as
 * written, and the words between two marks stay where the author wrote them, so an offset into them
 * carries back to the word rather than to the mark before it. The other marks that render as
 * formatting, which {@link FormattingMarks} names, are taken out the same way. The marks are read
 * over the paragraph the text stands in where the reader of it supplies them, because a pair of marks
 * may open in one sentence and close in another.
 *
 * <p>Four more things are read for the same reader. A link showing no words of its own shows its
 * address, so the address stays and only the markup around it goes. A numeric character reference,
 * such as a coded comma, shows the one character it codes. A reference to an attribute Asciidoctor
 * defines for a character, such as {@code {plus}}, and the notation Asciidoctor replaces with a
 * symbol, such as {@code (TM)}, show that character or symbol. A letter written with its accent as a
 * separate combining mark shows one letter, so the two are read as the one composed character they
 * render as. Each carries back to the whole of what it was written as.
 *
 * @param text     the text to read, which is one line of the sources or one sentence of them
 * @param anchors  the words each place of the document supplies to a reference showing none of its own
 * @param rendered whether the footnote macros and the formatting marks of the text are taken out
 *                 along with the naming, and the text is read as a reader is shown it
 * @param marks    the formatting marks of the text, which are taken out when it is rendered
 */
public record ReferenceNaming(String text, AnchorText anchors, boolean rendered, FormattingMarks marks) {

    /*
     * A link opens wherever no letter or digit runs into it. The underscore of an italic mark is the
     * one word character that may stand right before one, and a renderer still reads a link there,
     * so a word boundary alone would leave the address of a link in italics standing as prose. The
     * words a link shows may hold a bracketed role, as in [.abbr]#Acas#, whose closing bracket is not
     * the one closing the link.
     */
    private static final List<Pattern> REFERENCES = List.of(
        Pattern.compile("(?<![A-Za-z0-9])(?:link|https?|ftp):[^\\s\\[]*\\[((?:\\[[^]\\[]*]|[^]])*?)\\^?]"),
        Pattern.compile("<<[^>,]*,([^>]*)>>"),
        Pattern.compile("(?<!\\[)\\[\\[[^],]+,([^]]*)]]")
    );

    /*
     * An anchor written inline renders nothing at the place it stands at, however plainly it names
     * itself there. The space an author writes after one goes with it, because a renderer folds the
     * space before it and the space after it into the one space a reader reads. A bibliography entry
     * opens with a third bracket and renders where it is written, so it is left alone.
     */
    private static final Pattern INLINE_ANCHOR = Pattern.compile("(?<!\\[)\\[\\[(?!\\[)[^]]*]] ?");

    /**
     * Reads a text apart from a document, which supplies no words to any reference of it.
     *
     * @param text the text to read, which is one line of the sources or one sentence of them
     */
    public ReferenceNaming(String text) {
        this(text, AnchorText.none(), false);
    }

    /**
     * Reads a text for the naming of its references alone, leaving its footnote macros where they
     * stand.
     *
     * @param text    the text to read
     * @param anchors the words each place of the document supplies to a reference showing none of its own
     */
    public ReferenceNaming(String text, AnchorText anchors) {
        this(text, anchors, false);
    }

    /**
     * Reads a text with the formatting marks it holds on its own.
     *
     * @param text     the text to read, which is one line of the sources or one sentence of them
     * @param anchors  the words each place of the document supplies to a reference showing none of its own
     * @param rendered whether the footnote macros and the formatting marks of the text are taken out
     *                 along with the naming
     */
    public ReferenceNaming(String text, AnchorText anchors, boolean rendered) {
        this(text, anchors, rendered, rendered ? FormattingMarks.of(text) : FormattingMarks.none());
    }

    /**
     * Marks every place of a text that falls inside a reference, past the character it opens on.
     *
     * <p>A reference renders as one run of words, so no sentence of the text ends inside one. A
     * question mark at the end of the words a link shows is followed by the caret asking for a new
     * window, and a boundary read between the two would leave each half of the link a sentence that
     * no longer reads as a reference.
     *
     * @param text the text to read
     * @return for each offset of the text, whether a boundary there would divide a reference
     */
    public static boolean[] interior(String text) {
        boolean[] interior = new boolean[text.length()];
        REFERENCES.forEach(
            pattern -> pattern.matcher(text).results().forEach(
                match -> Arrays.fill(interior, match.start() + 1, match.end(), true)
            )
        );
        new CrossReferences(text).all().forEach(
            reference -> Arrays.fill(interior, reference.start() + 1, reference.end(), true)
        );
        return interior;
    }

    /**
     * Gives the text with the naming blanked out, of the same length as the text it was read from.
     *
     * @return the text, showing of every reference only the words it shows a reader
     */
    public String blanked() {
        boolean[] naming = this.naming();
        StringBuilder built = new StringBuilder(this.text());
        IntStream.range(0, built.length())
            .filter(at -> naming[at] && this.text().charAt(at) != '\n')
            .forEach(at -> built.setCharAt(at, ' '));
        return built.toString();
    }

    /**
     * Gives the text a reader reads, with every reference standing for the words it is shown as.
     *
     * @return the text, as long as the words it leaves standing and the words it brings in
     */
    public String shown() {
        return String.join("", this.pieces().stream().map(ShownPiece::shown).toList());
    }

    /**
     * Carries one offset into the shown text back to the text as written.
     *
     * @param offset the offset into the text {@link #shown()} gives
     * @return the offset of the same place in the text as written
     */
    public int at(int offset) {
        List<ShownPiece> places = this.places();
        return offset < places.size() ? places.get(offset).opening() : this.text().length();
    }

    /**
     * Carries one offset past the end of a stretch of the shown text back to the text as written.
     *
     * @param offset the offset one past the last character of a stretch of {@link #shown()}
     * @return the offset one past the same character in the text as written
     */
    public int past(int offset) {
        List<ShownPiece> places = this.places();
        if (offset <= 0) {
            return this.at(offset);
        }
        return offset <= places.size() ? places.get(offset - 1).closing() : this.text().length();
    }

    /**
     * Says whether a stretch of the shown text is made only of words read in a reference's stead.
     *
     * @param from the offset the stretch of {@link #shown()} opens at
     * @param to   the offset one past the last character of that stretch
     * @return whether the author wrote none of that stretch at this place of the document
     */
    public boolean inserted(int from, int to) {
        List<ShownPiece> places = this.places();
        return from < to
            && IntStream.range(Math.min(from, places.size()), Math.min(to, places.size()))
                .allMatch(at -> places.get(at).inserted());
    }

    /*
     * Every character a reader is shown, each one knowing the stretch of the text as written that it
     * came out of. A character the author wrote stands for itself, and a character read in a
     * reference's stead stands for the whole of that reference, so an offset either way carries back
     * to the text the author would have to edit to answer a fault raised over it.
     */
    private List<ShownPiece> places() {
        return this.pieces().stream()
            .flatMap(piece -> piece.shown().chars().mapToObj(_ -> piece))
            .toList();
    }

    /*
     * The text as written, walked stretch by stretch. A reference showing no words of its own is
     * walked in one step, because the words read in its stead answer for the whole of it. Everything
     * else is walked a character at a time.
     */
    private List<ShownPiece> pieces() {
        boolean[] naming = this.hidden();
        Map<Integer, ShownPiece> replaced = this.replaced();
        List<ShownPiece> pieces = new ArrayList<>();
        int at = 0;
        while (at < this.text().length()) {
            ShownPiece piece = replaced.getOrDefault(at, this.written(naming, at));
            pieces.add(piece);
            at = piece.closing();
        }
        return pieces;
    }

    private ShownPiece written(boolean[] naming, int at) {
        if (naming[at]) {
            return new ShownPiece("", at, at + 1, false);
        }
        int end = this.rendered() ? RenderedText.composed(this.text(), naming, at) : at + 1;
        String written = this.text().substring(at, end);
        return new ShownPiece(Normalizer.normalize(written, Normalizer.Form.NFC), at, end, false);
    }

    /*
     * A reference is looked up by the identifier it carries, and a reference to a place of this same
     * document writes that identifier behind a hash. A reference the document supplies no words for
     * is left out here, so that the walk reads it as the naming it is and shows nothing of it.
     */
    private Map<Integer, ShownPiece> replaced() {
        Stream<ShownPiece> pieces = Stream.of(
            this.supplied(), this.characters(), this.anchored(), this.footnoted()
        ).flatMap(piece -> piece);
        return pieces.collect(Collectors.toMap(ShownPiece::opening, piece -> piece, (supplied, _) -> supplied));
    }

    /*
     * A footnote stands for a mark at the place it is written at, and the wording behind that mark is
     * read where the footnote is rendered rather than in the sentence the mark interrupts. The whole
     * macro therefore steps out of the words read here, and the space an author writes after one is
     * left where it is, because it is the space between the two words the macro stands between.
     */
    private Stream<ShownPiece> footnoted() {
        if (!this.rendered()) {
            return Stream.of();
        }
        return FootnoteMarkup.in(this.text()).stream()
            .map(match -> new ShownPiece("", match.start(), match.end(), false));
    }

    /*
     * A character reference shows a reader the one character it codes. A reference to an attribute
     * Asciidoctor defines for a character, and the notation it replaces with a symbol, show the reader
     * that character or symbol rather than the notation, and an attribute that renders nothing shows
     * nothing. Either one written inside the naming of a reference is part of what nobody is shown,
     * and stays taken out with the naming.
     */
    private Stream<ShownPiece> characters() {
        if (!this.rendered()) {
            return Stream.of();
        }
        boolean[] naming = this.naming();
        Stream<Map.Entry<MatchResult, Optional<String>>> notations = Stream.concat(
            RenderedText.coded(this.text()).map(match -> Map.entry(match, RenderedText.character(match))),
            RenderedText.notated(this.text()).map(match -> Map.entry(match, RenderedText.shown(match)))
        );
        return notations.filter(
            entry -> IntStream.range(entry.getKey().start(), entry.getKey().end()).noneMatch(at -> naming[at])
        ).flatMap(
            entry -> entry.getValue()
                .map(shown -> new ShownPiece(shown, entry.getKey().start(), entry.getKey().end(), false))
                .stream()
        );
    }

    /*
     * A reference showing no wording of its own stands for the words its anchor supplies, which are
     * read in its stead wherever they are to be had.
     */
    private Stream<ShownPiece> supplied() {
        return new CrossReferences(this.text()).all().stream().filter(CrossReference::macro)
            .filter(reference -> reference.supplied().isEmpty())
            .flatMap(
                reference -> this.anchors().at(reference.identifier())
                    .map(words -> new ShownPiece(words, reference.start(), reference.end(), true)).stream()
            );
    }

    /*
     * An anchor stands for nothing at the place it is written at, so the whole of it steps out of the
     * words read there. The wording it declares is wording all the same, and the view reporting where
     * wording stands keeps it, because a reader is shown it at every reference that names it.
     */
    private Stream<ShownPiece> anchored() {
        return INLINE_ANCHOR.matcher(this.text())
            .results()
            .map(match -> new ShownPiece("", match.start(), match.end(), false));
    }

    /*
     * The marks that open and close italics render as the slant of the words between them rather
     * than as characters, so a reader of the rendered text reads the words alone. A grammar checker
     * handed the marks reads a word and the mark glued to it as one word it does not know.
     */
    private boolean[] hidden() {
        boolean[] hidden = this.naming();
        if (this.rendered()) {
            RenderedText.addressed(this.text()).forEach(
                match -> Arrays.fill(hidden, match.start(1), match.end(1), false)
            );
            this.marks().positions().stream().filter(at -> at < hidden.length).forEach(at -> hidden[at] = true);
        }
        return hidden;
    }

    private boolean[] naming() {
        boolean[] naming = new boolean[this.text().length()];
        REFERENCES.forEach(
            pattern -> pattern.matcher(this.text()).results().forEach(match -> name(naming, match))
        );
        new CrossReferences(this.text()).all().stream().filter(CrossReference::macro)
            .forEach(reference -> nameReference(naming, reference));
        return naming;
    }

    /*
     * The words shown are what stands between the naming before them and the bracket closing after
     * them, and the caret asking for a new window is written on the closing side of those words. A
     * reference showing no words has the two meet, which names the whole of it.
     */
    private static void name(boolean[] naming, MatchResult match) {
        Arrays.fill(naming, match.start(), match.start(1), true);
        Arrays.fill(naming, match.end(1), match.end(), true);
    }

    private static void nameReference(boolean[] naming, CrossReference reference) {
        Optional<ReferenceValue> value = new ReferenceText(reference.text()).value();
        int body = reference.end() - reference.text().length() - 1;
        int first = value.map(ReferenceValue::start).orElse(reference.text().length()) + body;
        int last = value.map(ReferenceValue::end).orElse(reference.text().length()) + body;
        Arrays.fill(naming, reference.start(), first, true);
        Arrays.fill(naming, last, reference.end(), true);
        value.ifPresent(supplied -> nameEscapes(naming, reference, supplied));
    }

    private static void nameEscapes(boolean[] naming, CrossReference reference, ReferenceValue value) {
        String text = reference.text();
        char delimiter = value.start() > 0 ? text.charAt(value.start() - 1) : '\0';
        int body = reference.end() - text.length() - 1;
        IntStream.range(value.start(), Math.max(value.start(), value.end() - 1))
            .filter(position -> text.charAt(position) == '\\')
            .filter(position -> escapable(text.charAt(position + 1), delimiter))
            .forEach(position -> naming[body + position] = true);
    }

    private static boolean escapable(char value, char delimiter) {
        boolean quote = delimiter == '\'' || delimiter == '"';
        boolean escapedQuote = quote && value == delimiter;
        return value == ']' || escapedQuote;
    }

    /*
     * One stretch of the text as written together with what a reader is shown of it. A character the
     * author wrote as wording shows itself, a naming shows nothing, and a reference showing no words
     * of its own shows the words the place it names supplies.
     */
    private record ShownPiece(String shown, int opening, int closing, boolean inserted) {
    }
}
