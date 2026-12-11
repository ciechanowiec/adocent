package eu.ciechanowiec.adocent.rule.source.workbook;

import eu.ciechanowiec.adocent.rule.source.markup.CellBudget;
import eu.ciechanowiec.adocent.rule.source.markup.ContainerParts;
import eu.ciechanowiec.adocent.rule.source.markup.MarkupCursor;
import eu.ciechanowiec.adocent.rule.source.markup.OpenContainer;
import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import lombok.experimental.UtilityClass;

/**
 * An archived workbook of the office format, read for the cells of its worksheets.
 *
 * <p>The workbook part lists the sheets in the order the workbook shows them, each with its name and
 * the relationship leading to its part, and only a sheet whose relationship leads to a worksheet has
 * cells. A cell holding a string names an entry of the table of shared strings, or holds its string
 * inline. Every other cell holds the literal the file stores for it, which for a number, a date, a
 * truth value or the last result of a formula is the stored value rather than anything shown for it,
 * since the office format keeps no shown text beside a number. A formula is not its value, so its
 * text is not read, and a formula the file keeps no result for holds nothing.
 */
@UtilityClass
final class OfficeWorkbook {

    private static final String PACKAGE = "_rels/.rels";

    private static final String USUAL = "xl/workbook.xml";

    private static final String RELATIONS = "_rels";

    private static final String ROOT = "";

    private static final Pattern SEPARATOR = Pattern.compile("/");

    private static final String CURRENT = ".";

    private static final String PARENT = "..";

    private static final String MAIN = "/officeDocument";

    private static final String WORKSHEET = "/worksheet";

    private static final String SHARED = "/sharedStrings";

    private static final String EXTERNAL = "External";

    private static final String ITEM = "si";

    private static final String SLASH = "/";

    private static final String PLUS = "+";

    /**
     * Reads the cells of an archived workbook of the office format.
     *
     * @param file the archived workbook
     * @return the cells of its worksheets
     * @throws IOException when the container or one of its parts cannot be read, or when the workbook
     *                     holds more than a workbook is read into
     */
    static WorkbookCells read(Path file) throws IOException {
        try {
            return ContainerParts.within(file, OfficeWorkbook::cells);
        } catch (XMLStreamException exception) {
            throw new IOException(exception);
        }
    }

    /*
     * The package names its main part, which is where the workbook lists its sheets, and the
     * relationships of that part stand beside it under the name the package gives relationships. A
     * package naming no main part is read from the place the office format usually keeps it. A
     * worksheet part is read once however many sheets name it, under the first sheet naming it.
     */
    private static WorkbookCells cells(OpenContainer archive) throws IOException, XMLStreamException {
        String workbook = elements(archive, PACKAGE, "Relationship").stream()
            .filter(relation -> relation.getOrDefault("Type", "").endsWith(MAIN))
            .map(relation -> target(ROOT, relation))
            .findFirst()
            .orElse(USUAL);
        String folder = workbook.substring(0, Math.max(workbook.lastIndexOf(SLASH), 0));
        String relationships = resolved(
            folder, RELATIONS + SLASH + workbook.substring(workbook.lastIndexOf(SLASH) + 1) + ".rels"
        );
        Map<String, Relation> relations = relations(archive, relationships, folder);
        List<String> strings = strings(archive, relations.values());
        Map<String, String> sheets = elements(archive, workbook, "sheet").stream()
            .filter(sheet -> worksheet(relations, sheet).isPresent())
            .collect(
                Collectors.toMap(
                    sheet -> worksheet(relations, sheet).orElseThrow(),
                    sheet -> sheet.getOrDefault("name", ""),
                    (first, _) -> first,
                    LinkedHashMap::new
                )
            );
        List<String> worksheets = List.copyOf(sheets.keySet());
        CellLayout layout = new CellLayout();
        for (int position = 0; position < worksheets.size(); position++) {
            int index = position;
            ContainerParts.read(
                archive, worksheets.get(position), cursor -> sheet(cursor, index, strings, layout)
            );
        }
        return layout.laid(List.copyOf(sheets.values()));
    }

    private static CellLayout sheet(
        MarkupCursor cursor, int position, List<String> strings, CellLayout layout
    ) throws IOException, XMLStreamException {
        return new SheetPart(position, strings, layout).read(cursor);
    }

    /*
     * The parts the relationships of the workbook lead to, keyed by the identifier of each
     * relationship. A relationship leading outside the container leads to no part.
     */
    private static Map<String, Relation> relations(
        OpenContainer archive, String part, String folder
    ) throws IOException, XMLStreamException {
        return elements(archive, part, "Relationship").stream()
            .filter(relation -> !EXTERNAL.equals(relation.get("TargetMode")))
            .collect(
                Collectors.toMap(
                    relation -> relation.getOrDefault("Id", ""),
                    relation -> new Relation(relation.getOrDefault("Type", ""), target(folder, relation)),
                    (first, _) -> first
                )
            );
    }

    private static List<String> strings(
        OpenContainer archive, Collection<Relation> relations
    ) throws IOException, XMLStreamException {
        Optional<String> part = relations.stream()
            .filter(relation -> relation.type().endsWith(SHARED))
            .map(Relation::part)
            .findFirst();
        return part.isPresent()
            ? ContainerParts.read(archive, part.orElseThrow(), OfficeWorkbook::items).orElse(List.of())
            : List.of();
    }

    /*
     * The table of shared strings is held whole while the worksheets name its entries, so it is held
     * to the same limits as the cells: every entry counts, an empty one too, since each takes a place
     * in the table.
     */
    private static List<String> items(MarkupCursor cursor) throws IOException, XMLStreamException {
        List<String> strings = new ArrayList<>();
        CellBudget table = new CellBudget();
        int event = cursor.next();
        while (event != XMLStreamConstants.END_DOCUMENT) {
            if (ITEM.equals(cursor.started(event))) {
                strings.add(cursor.runs(ITEM));
                table.cell(strings.getLast());
            }
            event = cursor.next();
        }
        return strings;
    }

    /*
     * The part of a sheet whose relationship leads to a worksheet, which is the only kind of sheet
     * with cells.
     */
    private static Optional<String> worksheet(Map<String, Relation> relations, Map<String, String> sheet) {
        return Optional.ofNullable(sheet.get("id"))
            .map(relations::get)
            .filter(relation -> relation.type().endsWith(WORKSHEET))
            .map(Relation::part);
    }

    /*
     * The attributes of every element of a given name a part holds, by local name, in the order they
     * stand. A part the container does not carry holds none.
     */
    private static List<Map<String, String>> elements(
        OpenContainer archive, String part, String name
    ) throws IOException, XMLStreamException {
        return ContainerParts.read(archive, part, cursor -> collected(cursor, name)).orElse(List.of());
    }

    private static List<Map<String, String>> collected(MarkupCursor cursor, String name) throws XMLStreamException {
        List<Map<String, String>> found = new ArrayList<>();
        int event = cursor.next();
        while (event != XMLStreamConstants.END_DOCUMENT) {
            if (name.equals(cursor.started(event))) {
                found.add(cursor.attributes());
            }
            event = cursor.next();
        }
        return found;
    }

    /*
     * A target is written relative to the folder of the part whose relationships name it, or from
     * the root of the container when it opens with a slash, and with the characters a name may not
     * hold escaped as a percent sign and two digits. The name of the part it leads to is written from
     * that root without the slash. A target escaped wrongly is read as it stands. The name is worked
     * out as text alone, so no character a file system refuses stops the reading: a name no part
     * goes by leads to no part.
     */
    private static String target(String folder, Map<String, String> relation) {
        return resolved(folder, decoded(relation.getOrDefault("Target", "")));
    }

    private static String decoded(String written) {
        try {
            return URLDecoder.decode(written.replace(PLUS, "%2B"), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException _) {
            return written;
        }
    }

    private static String resolved(String folder, String target) {
        Deque<String> names = new ArrayDeque<>();
        SEPARATOR.splitAsStream(target.startsWith(SLASH) ? target : folder + SLASH + target)
            .filter(name -> !name.isEmpty() && !CURRENT.equals(name))
            .forEach(name -> stepped(names, name));
        return String.join(SLASH, names);
    }

    private static void stepped(Deque<String> names, String name) {
        if (PARENT.equals(name)) {
            names.pollLast();
        } else {
            names.addLast(name);
        }
    }

    /*
     * Where one relationship of the workbook leads, and what kind of part it leads to.
     */
    private record Relation(String type, String part) {
    }
}
