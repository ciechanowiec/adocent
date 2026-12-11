package eu.ciechanowiec.adocent.rule.structure.list;

import static org.junit.jupiter.api.Assertions.assertEquals;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.TableCell;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.structure.reading.StructureWorkspace;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Column coverage follows native headers and physical span slots.
 */
@ParameterizedClass
@EnumSource(Language.class)
class TableHeadersTest {

    private static final int LONG_SVG_PREFIX = 20_000;

    private static final String NEWLINE = "\n";

    private static final String TITLE = "= Title\n\n";

    private final Language language;

    TableHeadersTest(Language language) {
        this.language = language;
    }

    @Test
    void preservesANativeGraphicHeader(@TempDir Path root) {
        String table = "[cols=\"1,1\",options=\"header\"]\n|===\n|image:status.svg[Status] |Name\n|Ready |Item\n|===";
        assertEquals(
            List.of(), new StructureWorkspace(root, this.language).raised(TITLE + table + NEWLINE, new TableHeaders())
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[cols=\"1,1\",options=\"header\"]\n|===\n|Name |Status\n|Item |Ready\n|===",
            "[cols=\"1,1,1\",options=\"header\"]\n|===\n2+|Properties |Status\n|A |B |C\n|===",
            "[cols=\"1,1\"]\n|===\nh|Name h|Status\n|Item |Ready\n|==="}
    )
    void acceptsRealHeadersAndSpans(String table, @TempDir Path root) {
        assertEquals(
            List.of(), new StructureWorkspace(root, this.language).raised(TITLE + table + NEWLINE, new TableHeaders())
        );
    }

    @ParameterizedTest
    @ValueSource(
        strings = {"[cols=\"1,1\"]\n|===\n|Name |Status\n|Item |Ready\n|===",
            "[cols=\"1,1\",options=\"header\"]\n|===\n|Name |\n|Item |Ready\n|===",
            "[cols=\"1h,1\"]\n|===\n|Name |Status\n|Item |Ready\n|===",
            "[cols=\"1,1\",options=\"header\"]\n|===\n|Name |&#160;\n|Item |Ready\n|==="}
    )
    void rejectsUncoveredColumns(String table, @TempDir Path root) {
        assertEquals(
            1, new StructureWorkspace(root, this.language).raised(TITLE + table + NEWLINE, new TableHeaders()).size()
        );
    }

    @Test
    void projectsVerticalSpansToPhysicalBodyColumns(@TempDir Path root) {
        String table = "[cols=\"1,1,1\",options=\"header\"]\n|===\n.2+|Group |Name |Status\n|Item |Ready\n|===";
        ParsedDocument document = new StructureWorkspace(root, this.language).parsed(TITLE + table + NEWLINE);
        assertEquals(List.of(), new TableHeaders().findings(document));
        assertEquals(
            List.of(1, 2, 3, 2, 3), document.document().body().paragraphs().stream()
                .flatMap(paragraph -> paragraph.cell().stream()).map(TableCell::column).toList()
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"<i></i>", "<em></em>", "<i> </i>", "<svg></svg>", "<svg><g></g></svg>"})
    void refusesEmptyPassthroughFormattingAsAHeader(String formatting, @TempDir Path root) {
        String table = "[cols=\"1,1\",options=\"header\"]\n|===\n|pass:[" + formatting + "] |Name\n|Ready |Item\n|===";
        ParsedDocument document = new StructureWorkspace(root, this.language).parsed(TITLE + table + NEWLINE);
        assertEquals(
            formatting, document.facts().structure().tables().getFirst().headers().getFirst().text()
        );
        assertEquals(1, new TableHeaders().findings(document).size());
    }

    @Test
    void retainsActualNativeFontIconRendering(@TempDir Path root) {
        String table = "[cols=\"1,1\",options=\"header\"]\n|===\n|icon:check[] |Name\n|Ready |Item\n|===";
        ParsedDocument document = new StructureWorkspace(root, this.language).parsed(
            "= Title\n:icons: font\n\n" + table + NEWLINE
        );
        assertEquals(
            "<span class=\"icon\"><i class=\"fa fa-check\"></i></span>",
            document.facts().structure().tables().getFirst().headers().getFirst().text()
        );
        assertEquals(List.of(), new TableHeaders().findings(document));
    }

    @ParameterizedTest
    @ValueSource(strings = {"<rect width=\"10\" height=\"10\"/>", "<circle cx=\"5\" cy=\"5\" r=\"4\"/>"})
    void retainsExplicitSvgDrawingContent(String shape, @TempDir Path root) {
        String graphic = "<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"10\" height=\"10\">" + shape + "</svg>";
        String table = "[cols=\"1,1\",options=\"header\"]\n|===\n|pass:[" + graphic + "] |Name\n|Ready |Item\n|===";
        ParsedDocument document = new StructureWorkspace(root, this.language).parsed(TITLE + table + NEWLINE);
        assertEquals(
            graphic, document.facts().structure().tables().getFirst().headers().getFirst().text()
        );
        assertEquals(List.of(), new TableHeaders().findings(document));
    }

    @Test
    void retainsALongNativeSvgHeader(@TempDir Path root) {
        String graphic = "<svg width=\"10\" height=\"10\">" + " ".repeat(LONG_SVG_PREFIX)
            + "<rect width=\"10\" height=\"10\"/></svg>";
        String table = "[cols=\"1,1\",options=\"header\"]\n|===\n|pass:[" + graphic + "] |Name\n|Ready |Item\n|===";
        ParsedDocument document = new StructureWorkspace(root, this.language).parsed(TITLE + table + NEWLINE);
        assertEquals(
            graphic, document.facts().structure().tables().getFirst().headers().getFirst().text()
        );
        assertEquals(List.of(), new TableHeaders().findings(document));
    }
}
