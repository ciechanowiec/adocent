package eu.ciechanowiec.adocent.convert.docx.numbering;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordRun;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Optional;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Every list of a converted DOCX, laid out on the columns its numbering means.
 *
 * <p>Two things are settled together here because both need the same reading of a document, which is
 * where the item currently open at each level stands. Text written under an item arrives as an item
 * of a list whose marker says nothing, and belongs at the text column of the item it continues rather
 * than at a column of its own. Everything else that is genuinely an item has the columns of its level
 * written onto it, because a word processor is otherwise free to read them its own way.
 *
 * <p>Which item is open is remembered per level and forgotten as soon as something that is neither an
 * item, a table caption nor a blank paragraph goes by, since prose ends whatever list stood above it.
 *
 * @param levels        where every numbering of the document lays its items out
 * @param continuations the numberings that stand for a continuation rather than a list
 */
public record AlignedListContinuations(NumberingLevels levels, ContinuationNumbers continuations)
                                      implements PartTransform {

    private static final Pattern BLOCKS = Pattern.compile(
        "(?U)<w:tc\\b[^>]*>|</w:tc>|" + XmlRewrite.PARAGRAPH, Pattern.DOTALL
    );

    private static final String CELL_START = "<w:tc";

    private static final String CELL_END = "</w:tc>";

    private static final String TABLE_CAPTION = "w:pStyle w:val=\"TableCaption\"";

    private static final Pattern HEADING = Pattern.compile("<w:pStyle w:val=\"Heading[1-6]\"");

    @Override
    public String applied(String xml) {
        Deque<NavigableMap<Integer, Integer>> scopes = new ArrayDeque<>();
        scopes.push(new TreeMap<>());
        Matcher paragraphs = BLOCKS.matcher(xml);
        StringBuilder built = new StringBuilder(xml.length());
        while (paragraphs.find()) {
            paragraphs.appendReplacement(
                built, Matcher.quoteReplacement(this.scoped(paragraphs.group(), scopes))
            );
        }
        paragraphs.appendTail(built);
        return built.toString();
    }

    /*
     * A cell's prose and lists cannot erase the surrounding paragraph's continuation column.
     * Each cell therefore owns a separate list scope, including cells inside nested tables.
     */
    private String scoped(String block, Deque<NavigableMap<Integer, Integer>> scopes) {
        boolean opening = block.startsWith(CELL_START);
        if (opening || CELL_END.equals(block)) {
            cellScope(scopes, opening);
            return block;
        }
        return this.aligned(block, scopes.getFirst());
    }

    private static void cellScope(Deque<NavigableMap<Integer, Integer>> scopes, boolean opening) {
        if (opening) {
            scopes.push(new TreeMap<>());
        } else {
            scopes.pop();
        }
    }

    private String aligned(String paragraph, NavigableMap<Integer, Integer> open) {
        Optional<ListReference> listed = ListReference.in(paragraph);
        if (listed.isEmpty()) {
            return cleared(paragraph, open);
        }
        ListReference reference = listed.get();
        return this.continuations().carries(reference.number())
            ? continued(paragraph, reference, open)
            : this.pinned(paragraph, reference, open);
    }

    /*
     * Ordinary prose closes every column standing open. A table caption belongs to its table and
     * cannot close the list that the table continues.
     */
    private static String cleared(String paragraph, Map<Integer, Integer> open) {
        if (WordRun.speaks(paragraph) && !paragraph.contains(TABLE_CAPTION)) {
            open.clear();
        }
        return paragraph;
    }

    /*
     * A paragraph whose marker says nothing, standing at whatever column the list it continues is
     * open at, and left exactly where it is where that list holds no column open.
     */
    private static String continued(
        String paragraph, ListReference reference, Map<Integer, Integer> open
    ) {
        return Optional.ofNullable(open.get(reference.level()))
            .map(left -> DirectListLayout.continued(paragraph, left))
            .orElse(paragraph);
    }

    private String pinned(
        String paragraph, ListReference reference, NavigableMap<Integer, Integer> open
    ) {
        String written = this.levels().at(reference.number(), reference.level())
            .filter(_ -> !HEADING.matcher(paragraph).find())
            .map(level -> DirectListLayout.numbered(paragraph, level.left(), level.hanging()))
            .orElse(paragraph);
        open.tailMap(reference.level(), true).clear();
        open.put(reference.level(), this.levels().indentOf(written));
        return written;
    }
}
