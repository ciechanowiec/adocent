package eu.ciechanowiec.adocent.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.wordml.DocxArchive;
import eu.ciechanowiec.adocent.convert.docx.wordml.WordRun;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The third output format of the specification of this project.
 *
 * <p>The specification is converted the way a run converts it, the DOCX writer included, so the
 * document read here is the one a reader of the specification opens: a document of real length,
 * under the settings this repository actually converts it under.
 */
class SpecificationDocxTest {

    private static final String DOCUMENT = "word/document.xml";

    private static final Pattern CONTENTS = Pattern.compile("<w:sdt>.*?</w:sdt>", Pattern.DOTALL);

    private static final Pattern ENTRY = Pattern.compile("<w:hyperlink\\b");

    private static final Pattern PARAGRAPH = Pattern.compile("<w:p\\b(?:(?!<w:p\\b).)*?</w:p>", Pattern.DOTALL);

    private static final Pattern HEADING = Pattern.compile("<w:pStyle w:val=\"Heading[1-5]\" />");

    private static final Pattern ANCHOR = Pattern.compile("w:anchor=\"([^\"]+)\"");

    private static final Pattern BOOKMARK = Pattern.compile("<w:bookmarkStart\\b[^>]*\\bw:name=\"([^\"]+)\"");

    /*
     * The specification has dozens of sections and links, so a count below this one says the reading
     * found nothing worth counting rather than that the document agrees with itself.
     */
    private static final int MINIMUM_SECTIONS = 50;

    @Test
    @SneakyThrows
    void producesTheDocxOfTheSpecificationBesideIt(@TempDir Path workspace) {
        Path produced = SpecificationWorkspace.at(workspace).docx();
        assertTrue(Files.isRegularFile(produced), produced.toString());
        assertTrue(Files.size(produced) > 0, produced.toString());
    }

    @Test
    void listsEverySectionOfTheFirstFiveLevelsInTheTableOfContents(@TempDir Path workspace) {
        String document = DocxArchive.read(SpecificationWorkspace.at(workspace).docx()).text(DOCUMENT);
        Contents contents = new Contents(document);
        long sections = PARAGRAPH.matcher(contents.body()).results().map(MatchResult::group)
            .filter(paragraph -> HEADING.matcher(paragraph).find())
            .filter(paragraph -> !WordRun.text(paragraph).isBlank())
            .count();
        assertTrue(sections >= MINIMUM_SECTIONS, String.valueOf(sections));
        assertEquals(sections, ENTRY.matcher(contents.table()).results().count());
    }

    @Test
    void linksToNoAnchorItLacksABookmarkFor(@TempDir Path workspace) {
        String document = DocxArchive.read(SpecificationWorkspace.at(workspace).docx()).text(DOCUMENT);
        Set<String> bookmarks = BOOKMARK.matcher(document).results().map(match -> match.group(1))
            .collect(Collectors.toSet());
        List<String> anchors = ANCHOR.matcher(document).results().map(match -> match.group(1)).distinct().toList();
        assertTrue(anchors.size() >= MINIMUM_SECTIONS, String.valueOf(anchors.size()));
        assertEquals(List.of(), anchors.stream().filter(anchor -> !bookmarks.contains(anchor)).toList());
    }

    @Test
    void carriesTheTitleTheHeadingsAndTheTableOfContentsOfTheSpecification(@TempDir Path workspace) {
        String text = WordRun.text(DocxArchive.read(SpecificationWorkspace.at(workspace).docx()).text(DOCUMENT));
        List.of(
            "Utilitarian Non-Fiction Prose Toolkit", "Table of Contents", "Rules and Exceptions", "Troubleshooting"
        ).forEach(expected -> assertTrue(text.contains(expected), expected));
    }

    /*
     * A catalog the specification includes and the workspace lacks is rendered as a line saying so
     * rather than refused, so its absence is read from the document.
     */
    @Test
    void carriesEveryCatalogTheSpecificationIncludes(@TempDir Path workspace) {
        String text = WordRun.text(DocxArchive.read(SpecificationWorkspace.at(workspace).docx()).text(DOCUMENT));
        assertFalse(text.contains("Unresolved directive"));
        assertTrue(text.contains("selects a DOCX reference document in place of the default"));
    }

    /*
     * The table of contents of a document and the body around it.
     */
    private record Contents(String document) {

        String table() {
            return CONTENTS.matcher(this.document()).results().map(MatchResult::group).findFirst().orElseThrow();
        }

        String body() {
            return CONTENTS.matcher(this.document()).replaceFirst("");
        }
    }
}
