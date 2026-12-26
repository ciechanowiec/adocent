package eu.ciechanowiec.adocent.document.line;

import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.parse.NativeBlock;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

/**
 * The lines of the expanded sources that a listing or a literal block shows as its content.
 *
 * <p>The content of a listing or a literal block is literal material, so what such a line holds belongs
 * to the content rather than to the notation around it. Two readings find those lines, and a line
 * either of them finds is one. The sweep of the delimiters finds every line between the delimiters of
 * a delimited block, a fenced code block among them, and follows a file the block includes, since the
 * expanded lines are what it walks. That includes a line a conditional directive takes out before the
 * parse, which the parse therefore never counts among the block's lines. The parse finds the blocks no
 * delimiter marks: an indented paragraph, and a paragraph whose style makes it a listing or a literal.
 * Neither reading counts the
 * delimiters themselves, which mark where the content starts and ends and show nothing of it. A block
 * inside a comment block is part of the comment, so neither reading finds it.
 *
 * @param source the expanded sources
 * @param blocks the verbatim blocks the parse placed in those sources
 */
public record VerbatimContent(DocumentSource source, List<NativeBlock> blocks) {

    private static final Set<MarkupBlock> SHOWN = Set.of(MarkupBlock.LISTING, MarkupBlock.LITERAL);

    /**
     * Copies the blocks so that the reading stays the reading it was made for.
     */
    public VerbatimContent {
        blocks = List.copyOf(blocks);
    }

    @Override
    public List<NativeBlock> blocks() {
        return List.copyOf(this.blocks);
    }

    /**
     * Gives the one-based numbers of the expanded lines a listing or a literal block shows.
     *
     * @return the numbers of the content lines, without the delimiters
     */
    public Set<Integer> lines() {
        Collection<Integer> found = new HashSet<>(this.delimited());
        this.blocks().forEach(
            read -> IntStream.range(0, read.block().lines().size())
                .forEach(index -> found.add(read.origin().position() + index))
        );
        return Set.copyOf(found);
    }

    /*
     * The delimiter that opened a block is the one that closes it, and a fence is closed by three
     * backticks alone, whatever language its opening line names. A line the sweep reads as part of a
     * listing or a literal block is therefore the opening delimiter when no block is open, the closing
     * one when it repeats what the block is closed by, and content otherwise.
     */
    private Set<Integer> delimited() {
        List<SourceContext> contexts = new SourceContexts(this.source()).lines();
        Collection<Integer> found = new HashSet<>();
        String closing = "";
        for (int index = 0; index < contexts.size(); index += 1) {
            SourceContext context = contexts.get(index);
            String stripped = context.written().text().strip();
            boolean shown = SHOWN.contains(context.block());
            if (shown && !closing.isEmpty() && !closing.equals(stripped)) {
                found.add(index + 1);
            }
            closing = following(closing, stripped, shown);
        }
        return Set.copyOf(found);
    }

    /*
     * Outside a listing or a literal block nothing is open. A shown line met while nothing is open
     * opens a block, and the line closing it is the same delimiter, or three backticks for a fence. A
     * shown line repeating the closing delimiter closes the block, and any other leaves it open.
     */
    private static String following(String closing, String stripped, boolean shown) {
        if (!shown || closing.equals(stripped)) {
            return "";
        }
        return closing.isEmpty() ? new CodeFence(stripped).closing().orElse(stripped) : closing;
    }
}
