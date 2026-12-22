package eu.ciechanowiec.adocent.document.line;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.memory.BoundedMemory;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The lines of the expanded sources that carry no author-written wording of their own.
 *
 * <p>A listing, a literal, a passthrough and a comment block are all delimited, and everything
 * between the delimiters is either code, output or a note to the writer rather than wording a reader
 * ever sees. Finding the regions from the delimiters rather than from the parsed tree is what lets
 * the scanners of the sources run before anything has been parsed, and it keeps a comment block in,
 * which the parser drops before it builds a tree at all.
 *
 * <p>Which kinds of block are read this way is what one reader of the sources differs from another
 * in, so the characters the delimiters are drawn with are given rather than fixed. Everything else
 * about the reading is the same wherever it is done, and doing it in one place is what keeps two
 * readers of the same document from disagreeing about where its wording is. The run under a title
 * written on two lines delimits nothing, as {@link TwoLineTitles} describes.
 * A fenced code block is drawn with backticks, as {@link CodeFence} describes.
 *
 * @param source the expanded sources to look through
 * @param marks  the characters the delimiters of the blocks to find are drawn with
 */
public record VerbatimRegions(DocumentSource source, Set<Character> marks) {

    /*
     * The lines are asked for once for each source record a document holds and by most readings of its
     * wording, and finding them sweeps the whole document.
     */
    private static final BoundedMemory<VerbatimRegions, Set<Integer>> READ = BoundedMemory.ofDocuments();

    /*
     * The character each kind of delimited block is drawn with: a listing block, a literal block, a
     * comment block, a passthrough block and a fenced code block, in that order.
     */
    private static final Set<Character> SHOWN = Set.of('-', '.', '/', '+', CodeFence.TICK);

    /*
     * The shortest run of a character a delimiter can be written as. A delimiter may be written longer
     * than that, and writing it longer is how a block is nested inside a block of its own kind, so a
     * run of any length from this upwards opens a block and only a run of exactly the opening length
     * closes the one it opened. Reading the shortest length alone would leave every line of a longer
     * block read as the wording of the document, which for a listing block is its code.
     */
    private static final int SHORTEST = 4;

    /**
     * Copies the characters so that the reading stays the reading it was made for.
     */
    public VerbatimRegions {
        marks = Set.copyOf(marks);
    }

    /**
     * Reads a document for every kind of block whose lines carry no wording.
     *
     * @param source the expanded sources to look through
     */
    public VerbatimRegions(DocumentSource source) {
        this(source, SHOWN);
    }

    @Override
    public Set<Character> marks() {
        return Set.copyOf(this.marks);
    }

    /**
     * Gives the one-based numbers of the lines that carry no author-written wording.
     *
     * @return the numbers of the verbatim lines, the delimiters included
     */
    public Set<Integer> lines() {
        return READ.recalled(this, VerbatimRegions::read);
    }

    private Set<Integer> read() {
        Collection<Integer> found = new LinkedHashSet<>();
        Set<Integer> underlines = new TwoLineTitles(this.source()).underlines();
        String open = "";
        for (int number = 1; number <= this.source().count(); number += 1) {
            String next = this.following(open, this.source().at(number).text().strip(), underlines.contains(number));
            if (!open.isEmpty() || !next.isEmpty()) {
                found.add(number);
            }
            open = next;
        }
        return Set.copyOf(found);
    }

    /*
     * A block is closed by the delimiter that opened it, so the delimiter in hand is what the state
     * is, and the empty text stands for standing outside such a block altogether. The underline of
     * a title opens nothing.
     */
    private String following(String open, String text, boolean underline) {
        if (open.isEmpty()) {
            return this.opening(text, underline);
        }
        return open.equals(text) ? "" : open;
    }

    /*
     * A fence is closed by three backticks alone, whatever language its opening line names, so the
     * delimiter it leaves open is the closing one.
     */
    private String opening(String text, boolean underline) {
        if (underline) {
            return "";
        }
        return new CodeFence(text).closing()
            .filter(_ -> this.marks().contains(CodeFence.TICK))
            .orElse(this.delimiter(text) ? text : "");
    }

    private boolean delimiter(String text) {
        char drawn = text.isEmpty() ? ' ' : text.charAt(0);
        boolean marked = drawn != CodeFence.TICK && this.marks().contains(drawn);
        return text.length() >= SHORTEST && marked && text.chars().allMatch(character -> character == drawn);
    }
}
