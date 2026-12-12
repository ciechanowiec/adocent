package eu.ciechanowiec.adocent.convert.docx.note;

import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.SequencedSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;

/**
 * Note identifiers renumbered consecutively without changing a note's content, placement or number.
 *
 * <p>The DOCX writer draws note identifiers from a counter it shares with other markup, so a converted document
 * identifies its notes as 50, 52, 54 and so on, where Word itself counts them up from just past its
 * separators. The identifiers follow the order in which the body references the notes, a note nothing
 * references keeps its place after them, and the separators keep theirs. Sparse identifiers are also
 * valid DOCX, and renumbering them does not establish compatibility with a particular editor.
 */
@UtilityClass
public final class ConsecutiveNotes {

    private static final String FOOTNOTES = "word/footnotes.xml";

    private static final String DOCUMENT = "word/document.xml";

    private static final String TYPE = "w:type=";

    private static final Pattern NOTES = Pattern.compile("(?U)<w:footnote\\b[^>]*>");

    private static final Pattern IDENTIFIER = Pattern.compile("(?U)\\bw:id=\"(-?\\d+)\"");

    private static final XmlRewrite REFERENCES = new XmlRewrite(
        "(?U)(<w:footnoteReference\\b[^>]*\\bw:id=\")(-?\\d+)(\")"
    );

    private static final XmlRewrite OPENINGS = new XmlRewrite("(?U)(<w:footnote\\b[^>]*\\bw:id=\")(-?\\d+)(\")");

    /**
     * Renumbers the notes of one archive and the references to them together.
     *
     * @param archive the converted Word archive
     * @return the archive with consecutive note identifiers, or the archive itself when it has no notes
     */
    public static DocxArchive applied(DocxArchive archive) {
        if (!archive.carries(FOOTNOTES)) {
            return archive;
        }
        String notes = archive.text(FOOTNOTES);
        String body = archive.text(DOCUMENT);
        Map<String, String> identifiers = renumbered(notes, body);
        return archive.with(FOOTNOTES, rewritten(OPENINGS, notes, identifiers))
            .with(DOCUMENT, rewritten(REFERENCES, body, identifiers));
    }

    /*
     * Every ordinary note identifier mapped to its new one: referenced notes in reference order, then
     * the rest in the order the notes part lists them, all past the highest separator.
     */
    private static Map<String, String> renumbered(String notes, String body) {
        SequencedSet<String> ordinary = identifiers(notes, false);
        SequencedSet<String> order = referenced(body, ordinary);
        order.addAll(ordinary);
        int first = identifiers(notes, true).stream().mapToInt(Integer::parseInt).map(last -> last + 1)
            .reduce(1, Math::max);
        Map<String, String> renumbered = new LinkedHashMap<>();
        order.forEach(original -> renumbered.put(original, Integer.toString(first + renumbered.size())));
        return renumbered;
    }

    /*
     * The identifiers of either the separators or the ordinary notes, in the order the part lists them.
     */
    private static SequencedSet<String> identifiers(String notes, boolean separators) {
        SequencedSet<String> found = new LinkedHashSet<>();
        Matcher note = NOTES.matcher(notes);
        while (note.find()) {
            Matcher identifier = IDENTIFIER.matcher(note.group());
            if (identifier.find() && note.group().contains(TYPE) == separators) {
                found.add(identifier.group(1));
            }
        }
        return found;
    }

    /*
     * The ordinary notes the body references, in the order it first references each.
     */
    private static SequencedSet<String> referenced(String body, SequencedSet<String> ordinary) {
        SequencedSet<String> order = new LinkedHashSet<>();
        Matcher reference = REFERENCES.pattern().matcher(body);
        while (reference.find()) {
            if (ordinary.contains(reference.group(2))) {
                order.add(reference.group(2));
            }
        }
        return order;
    }

    private static String rewritten(XmlRewrite shape, String xml, Map<String, String> identifiers) {
        return shape.in(
            xml, marker -> marker.group(1) + identifiers.getOrDefault(marker.group(2), marker.group(2))
                + marker.group(3)
        );
    }
}
