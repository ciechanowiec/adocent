package eu.ciechanowiec.adocent.document.line;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.SourceLine;
import eu.ciechanowiec.adocent.memory.BoundedMemory;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The one sweep that says what every line of a document is.
 *
 * <p>A delimited block runs from one delimiter to the matching one, so nothing about a line can be
 * decided by looking at that line alone. The sweep therefore walks the document once, from the top,
 * carrying the block that is currently open, the stack of enclosing blocks, and whether a table is
 * currently open, and hands each line the answers it will need. Every markup rule reads the result
 * rather than walking the document again, so all of them agree about where a block begins and ends.
 * A fenced code block is a listing block, as {@link CodeFence} describes.
 * The run under a title written on two lines delimits nothing, as {@link TwoLineTitles} describes.
 *
 * @param source the expanded sources to sweep
 */
public record SourceContexts(DocumentSource source) {

    /*
     * Every markup rule and each source record a document holds asks for the same lines, and reading them
     * sweeps the whole document.
     */
    private static final BoundedMemory<SourceContexts, List<SourceContext>> READ = BoundedMemory.ofDocuments();

    private static final Pattern VERBATIM = Pattern.compile("^([-.+/])\\1{3,}$");

    private static final Pattern DELIMITER = Pattern.compile("={4,}|\\*{4,}|_{4,}|--|\\|={3,}");

    private static final Map<Character, MarkupBlock> KINDS = Map.of(
        '-', MarkupBlock.LISTING,
        '.', MarkupBlock.LITERAL,
        '/', MarkupBlock.COMMENT,
        '+', MarkupBlock.PASSTHROUGH,
        CodeFence.TICK, MarkupBlock.LISTING
    );

    private static final String TABLE = "|=";

    private static final String COMMENT = "//";

    /**
     * Sweeps the document and reads every line of it.
     *
     * @return the lines, in the order the document writes them
     */
    public List<SourceContext> lines() {
        return READ.recalled(this, SourceContexts::read);
    }

    private List<SourceContext> read() {
        Collection<SourceContext> read = new ArrayList<>(this.source().count());
        Deque<String> enclosing = new ArrayDeque<>();
        Set<Integer> underlines = new TwoLineTitles(this.source()).underlines();
        String open = "";
        boolean table = false;
        for (int number = 1; number <= this.source().count(); number += 1) {
            SourceLine written = this.source().at(number);
            String stripped = written.text().strip();
            boolean underline = underlines.contains(number);
            String following = following(open, stripped, underline);
            MarkupBlock block = kind(following, stripped);
            boolean delimiter = delimiting(block, stripped, underline);
            read.add(new SourceContext(written, block, table, nested(enclosing, stripped, delimiter)));
            table ^= delimiter && stripped.startsWith(TABLE);
            open = remaining(open, stripped, following);
        }
        return List.copyOf(read);
    }

    /*
     * A verbatim block that is already open stays open, whatever the line reads like, so only a line
     * met outside one can open another, and the underline of a title opens nothing.
     */
    private static String following(String open, String stripped, boolean underline) {
        return open.isEmpty() && !underline ? opened(stripped) : open;
    }

    /*
     * The delimiter that opened a block is the delimiter that closes it, so a repeat of the opening
     * line while that block is open is the line that closes it.
     */
    private static String remaining(CharSequence open, String stripped, String following) {
        return stripped.equals(following) && !open.isEmpty() ? "" : following;
    }

    /*
     * Nothing written inside a verbatim block delimits anything, so only a line of ordinary prose is
     * read as the delimiter of an enclosing block, and the underline of a title delimits nothing.
     */
    private static boolean delimiting(MarkupBlock block, CharSequence stripped, boolean underline) {
        return !underline && block == MarkupBlock.PROSE && DELIMITER.matcher(stripped).matches();
    }

    /*
     * A fence is closed by three backticks alone, whatever language its opening line names, so the
     * delimiter it leaves open is the closing one.
     */
    private static String opened(String stripped) {
        return new CodeFence(stripped).closing().orElse(VERBATIM.matcher(stripped).matches() ? stripped : "");
    }

    private static MarkupBlock kind(String following, String stripped) {
        if (!following.isEmpty()) {
            return Optional.ofNullable(KINDS.get(following.charAt(0))).orElse(MarkupBlock.PROSE);
        }
        return stripped.startsWith(COMMENT) ? MarkupBlock.COMMENT : MarkupBlock.PROSE;
    }

    private static boolean nested(Deque<String> enclosing, String stripped, boolean delimiter) {
        if (delimiter) {
            turned(enclosing, stripped);
        }
        return delimiter || !enclosing.isEmpty();
    }

    private static void turned(Deque<String> enclosing, String stripped) {
        if (stripped.equals(enclosing.peek())) {
            enclosing.pop();
        } else {
            enclosing.push(stripped);
        }
    }
}
