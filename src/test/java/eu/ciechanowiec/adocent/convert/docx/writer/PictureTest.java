package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Characters;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Figure;
import eu.ciechanowiec.adocent.convert.docx.writer.content.Picture;
import eu.ciechanowiec.adocent.convert.docx.writer.picture.StatedSize;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.picture.PictureHeaders;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Pictures are embedded once each and drawn inline, alone in a figure paragraph or in running text.
 */
class PictureTest {

    private static final int[] SIZE = {600, 200};

    private static final int[] DENSE = {5669, 5669};

    private static final int[] JFIF = {1, 300, 300};

    private static final long WIDTH = 3_836_643;

    private static final long HEIGHT = 1_278_881;

    private static final int FRAME = 50;

    private static final int WIDE = 1000;

    private static final int SMALL = 10;

    private static final String INFORMAL = "informalfigure";

    private static final String GIF = "c.gif";

    private static final String TYPES = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";

    private static final Pattern EMBEDDED = Pattern.compile("r:embed=\"(rId\\d+)\"");

    @Test
    void drawsAnInformalFigureAsAFigureParagraphHoldingThePicture(@TempDir Path root) {
        new PictureHeaders(root).png("a.png", SIZE, DENSE, 1);
        String body = WrittenDocx.article(root, figure(INFORMAL, "", "a.png", "An &quot;alt&quot;")).body();
        assertEquals(
            "    <w:p><w:pPr><w:pStyle w:val=\"Figure\" /></w:pPr>" + drawing()
                + "<pic:blipFill><a:blip r:embed=\"rId49\" />" + rest() + "</w:p>\n",
            body
        );
    }

    @Test
    @SneakyThrows
    void embedsAPictureOnceUnderARelationshipNamedPartAndContentType(@TempDir Path root) {
        new PictureHeaders(root).png("a.png", SIZE, new int[0], 1);
        WrittenDocx written = WrittenDocx.article(
            root, "<simpara>x <inlinemediaobject><imageobject><imagedata fileref=\"a.png\"/></imageobject>"
                + "</inlinemediaobject> and <inlinemediaobject><imageobject><imagedata fileref=\"a.png\"/>"
                + "</imageobject></inlinemediaobject></simpara>"
        );
        assertEquals(1, written.text("word/_rels/document.xml.rels").split("/image\"", -1).length - 1);
        assertTrue(
            written.text("word/_rels/document.xml.rels").contains(
                "<Relationship Type=\"%s/image\" Id=\"rId49\" Target=\"media/rId49.png\" />".formatted(TYPES)
            )
        );
        assertFalse(written.text("word/_rels/footnotes.xml.rels").contains("image"));
        assertTrue(
            written.text("[Content_Types].xml")
                .contains("<Override PartName=\"/word/media/rId49.png\" ContentType=\"image/png\" />")
        );
        assertArrayEquals(Files.readAllBytes(root.resolve("a.png")), written.parts().get("word/media/rId49.png"));
        assertTrue(written.body().contains("id=\"53\" name=\"Picture\" />"), written.body());
    }

    @Test
    void relatesTheNotesToThePicturesTheyDrawAndToNoOther(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        files.png("a.png", SIZE, new int[0], 1);
        files.gif("b.gif", SMALL, SMALL);
        WrittenDocx written = WrittenDocx.article(
            root, "<simpara>x <inlinemediaobject><imageobject><imagedata fileref=\"a.png\"/></imageobject>"
                + "</inlinemediaobject><footnote><simpara>y <inlinemediaobject><imageobject>"
                + "<imagedata fileref=\"b.gif\"/></imageobject></inlinemediaobject></simpara></footnote></simpara>"
        );
        String notes = written.text("word/_rels/footnotes.xml.rels");
        String drawn = EMBEDDED.matcher(written.text("word/footnotes.xml"))
            .results().map(found -> found.group(1)).findFirst().orElseThrow();
        assertTrue(
            notes.contains(
                "<Relationship Type=\"%s/image\" Id=\"%s\" Target=\"media/%2$s.gif\" />".formatted(TYPES, drawn)
            ),
            notes
        );
        assertFalse(notes.contains(".png"), notes);
        assertTrue(written.text("word/_rels/document.xml.rels").contains("Target=\"media/%s.gif\"".formatted(drawn)));
    }

    @Test
    void carriesThePicturesAfterTheSettingsInTheOrderOfTheirNames(@TempDir Path root) {
        PictureHeaders files = new PictureHeaders(root);
        files.gif("b.gif", SMALL, SMALL);
        files.jpeg("a.jpeg", SIZE, JFIF, new byte[0]);
        WrittenDocx written = WrittenDocx.article(
            root, figure(INFORMAL, "", "b.gif", "b") + figure(INFORMAL, "", "a.jpeg", "a")
        );
        List<String> names = written.names();
        int settings = names.indexOf("word/settings.xml");
        assertEquals(
            List.of("word/media/rId52.jpg", "word/media/rId49.gif"), names.subList(settings + 1, settings + 3)
        );
        String relationships = written.text("word/_rels/document.xml.rels");
        assertTrue(relationships.indexOf("rId52.jpg") < relationships.indexOf("rId49.gif"), relationships);
    }

    @Test
    void drawsAVectorPictureByTheExtensionWordProcessorsReadSvgWith(@TempDir Path root) {
        new PictureHeaders(root).svg("d.svg", "width=\"321px\" height=\"161px\" viewBox=\"-0.5 -0.5 321 161\"");
        WrittenDocx written = WrittenDocx.article(root, figure(INFORMAL, "", "d.svg", "D"));
        assertTrue(
            written.body().contains(
                "<wp:extent cx=\"3057525\" cy=\"1533525\" />"
            ) && written.body().contains(
                "<a:blip><a:extLst><a:ext uri=\"{28A0092B-C50C-407E-A947-70E740481C1C}\"><a14:useLocalDpi"
                    + " xmlns:a14=\"http://schemas.microsoft.com/office/drawing/2010/main\" val=\"0\" /></a:ext>"
                    + "<a:ext uri=\"{96DAC541-7B7A-43D3-8B79-37D633B846F1}\"><asvg:svgBlip xmlns:asvg="
                    + "\"http://schemas.microsoft.com/office/drawing/2016/SVG/main\" r:embed=\"rId49\" /></a:ext>"
                    + "</a:extLst></a:blip>"
            ),
            written.body()
        );
        assertTrue(written.text("[Content_Types].xml").contains("ContentType=\"image/svg+xml\""));
    }

    @Test
    void writesAFigureAsTheCaptionedPictureAndItsCaptionUnderItsIdentifier(@TempDir Path root) {
        new PictureHeaders(root).gif(GIF, SMALL, SMALL);
        String body = WrittenDocx.article(
            root, figure("figure xml:id=\"fig\"", "<title>The <emphasis>caption</emphasis></title>", GIF, "C")
                + "<simpara>after</simpara>"
        ).body();
        List<String> lines = body.lines().toList();
        assertEquals("    <w:bookmarkStart w:id=\"52\" w:name=\"fig\" />", lines.getFirst());
        assertTrue(
            lines.get(1).startsWith("    <w:p><w:pPr><w:pStyle w:val=\"CaptionedFigure\" /></w:pPr><w:r><w:drawing>")
        );
        assertEquals(
            "    <w:p><w:pPr><w:pStyle w:val=\"ImageCaption\" /></w:pPr><w:r><w:t xml:space=\"preserve\">The</w:t>"
                + "</w:r><w:r><w:t xml:space=\"preserve\"> </w:t></w:r><w:r><w:rPr><w:i /><w:iCs /></w:rPr>"
                + "<w:t xml:space=\"preserve\">caption</w:t></w:r></w:p>",
            lines.get(2)
        );
        assertEquals("    <w:bookmarkEnd w:id=\"52\" />", lines.get(3));
        assertTrue(lines.get(4).startsWith("    <w:p><w:pPr><w:pStyle w:val=\"BodyText\" />"), lines.get(4));
    }

    @Test
    void opensAPassageAfterAFigureWithoutACaption(@TempDir Path root) {
        new PictureHeaders(root).gif(GIF, SMALL, SMALL);
        String body = WrittenDocx.article(
            root, "<simpara>a</simpara>" + figure("figure", "<title> </title>", GIF, "C") + "<simpara>b</simpara>"
        ).body();
        assertTrue(body.contains("<w:pStyle w:val=\"Figure\" />"), body);
        assertTrue(
            body.endsWith(
                "<w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr><w:r><w:t xml:space=\"preserve\">b"
                    + "</w:t></w:r></w:p>\n"
            ), body
        );
    }

    @Test
    void drawsAPictureInALinkWithoutTheStyleOfTheLink(@TempDir Path root) {
        new PictureHeaders(root).gif(GIF, SMALL, SMALL);
        String body = WrittenDocx.article(
            root, "<simpara><link xl:href=\"https://example.com\"><inlinemediaobject><imageobject>"
                + "<imagedata fileref=\"c.gif\"/></imageobject><textobject><phrase>c</phrase></textobject>"
                + "</inlinemediaobject></link></simpara>"
        ).body();
        assertTrue(body.contains("<w:hyperlink r:id=\"rId52\"><w:r><w:drawing>"), body);
        assertFalse(body.contains("Hyperlink"), body);
    }

    @Test
    void narrowsAPictureToTheTextOfThePageOfTheReference(@TempDir Path root) {
        new PictureHeaders(root).gif(GIF, WIDE, WIDE / SMALL);
        String body = WrittenDocx.article(root, figure(INFORMAL, "", GIF, "C")).body();
        assertTrue(body.contains("<wp:extent cx=\"5334000\" cy=\"533400\" />"), body);
    }

    @Test
    @SneakyThrows
    void refusesAPictureThatIsASymbolicLinkOrStandsUnderOneOrIsNoFile(@TempDir Path root) {
        Path target = new PictureHeaders(root).gif(GIF, SMALL, SMALL);
        Files.createSymbolicLink(root.resolve("link.gif"), target);
        Files.createSymbolicLink(root.resolve("linked"), Files.createDirectory(root.resolve("real")));
        new PictureHeaders(root.resolve("real")).gif(GIF, SMALL, SMALL);
        Files.createDirectory(root.resolve("folder.gif"));
        assertEquals(unsafe(root.resolve("link.gif")), refusal(root, "link.gif"));
        assertEquals(unsafe(root.resolve("linked/c.gif")), refusal(root, "linked/c.gif"));
        assertEquals(
            "The picture %s is no regular file".formatted(root.resolve("folder.gif")), refusal(root, "folder.gif")
        );
    }

    @Test
    void refusesAPictureOutsideTheRepositoryOrNamedOtherwiseThanRelativeToTheDocument(@TempDir Path root) {
        new PictureHeaders(root).gif(GIF, SMALL, SMALL);
        assertEquals(unsafe(root.resolve("../outside.gif")), refusal(root, "../outside.gif"));
        List.of(
            root.resolve(GIF).toString(), "https://example.com/a.png", "file:c.gif", "c:c.gif", "//host/c.gif",
            "\\\\host\\c.gif", "\\c.gif"
        ).forEach(
            name -> assertEquals(
                "The DOCX writer reads a picture only by a path relative to the document, which %s is not"
                    .formatted(name),
                refusal(root, name)
            )
        );
    }

    @Test
    void readsAPictureAboveTheDirectoryOfTheDocumentInsideTheRepository(@TempDir Path root) {
        new PictureHeaders(root).gif(GIF, SMALL, SMALL);
        Path target = root.resolve("written.docx");
        new DocbookDocx(
            WrittenDocx.reference(root), "en-US", "Contents", DocbookDocx.DEFAULT_THEME, new ProjectRepository(root)
        ).written(
            WrittenDocx.OPENING + figure(INFORMAL, "", "../c.gif", "C") + WrittenDocx.CLOSING,
            root.resolve("chapter"), target
        );
        assertTrue(WrittenDocx.read(target).names().contains("word/media/rId49.gif"));
    }

    @Test
    @SneakyThrows
    void refusesAnExistingPictureOfAKindItDoesNotEmbed(@TempDir Path root) {
        Files.writeString(root.resolve("a.bmp"), "BM");
        assertEquals(
            "The DOCX writer cannot embed the picture a.bmp, which is no PNG, JPEG, GIF or SVG file",
            refusal(root, "a.bmp")
        );
    }

    @Test
    void refusesAFigureThatShowsNoPicture(@TempDir Path root) {
        assertEquals(
            "The DOCX writer cannot convert the DocBook <informalfigure> that holds no <mediaobject>",
            assertThrows(
                FailedRunException.class,
                () -> WrittenDocx.article(root, "<informalfigure><simpara>x</simpara></informalfigure>")
            ).getMessage()
        );
        assertEquals(
            "The DocBook holds a picture with no <imagedata>",
            assertThrows(
                FailedRunException.class,
                () -> WrittenDocx.article(root, "<informalfigure><mediaobject/></informalfigure>")
            ).getMessage()
        );
        assertEquals(
            "The DocBook holds an <imagedata> that points at no picture",
            assertThrows(
                FailedRunException.class,
                () -> WrittenDocx.article(
                    root, "<informalfigure><mediaobject><imageobject><imagedata/></imageobject></mediaobject>"
                        + "</informalfigure>"
                )
            ).getMessage()
        );
    }

    @Test
    void givesAPictureItsAlternativeTextAndAFigureItsCaptionAsText() {
        Picture picture = new Picture(
            "a.png", Inlines.of(new Characters("alt")), StatedSize.of(Optional.empty(), Optional.empty())
        );
        assertEquals("alt", picture.text());
        assertEquals("cap", new Figure(picture, Optional.of(Inlines.of(new Characters("cap")))).text());
        assertEquals("", new Figure(picture, Optional.empty()).text());
    }

    /**
     * Writes a figure of DocBook showing one picture.
     *
     * @param element     the opening of the figure element, with any attributes
     * @param title       the title of the figure, empty for none
     * @param name        the name the figure points at the picture with
     * @param alternative the alternative text of the picture
     * @return the figure
     */
    static String figure(String element, String title, String name, String alternative) {
        String closing = element.split(" ", -1)[0];
        return "<%s>%s<mediaobject><imageobject><imagedata fileref=\"%s\"/></imageobject><textobject><phrase>%s"
            .formatted(element, title, name, alternative) + "</phrase></textobject></mediaobject></%s>".formatted(
                closing
            );
    }

    private static String drawing() {
        return "<w:r><w:drawing><wp:inline><wp:extent cx=\"%d\" cy=\"%d\" /><wp:effectExtent b=\"0\" l=\"0\" r=\"0\""
            .formatted(WIDTH, HEIGHT) + " t=\"0\" /><wp:docPr descr=\"An &quot;alt&quot;\" title=\"\" id=\"%d\""
                .formatted(FRAME) + " name=\"Picture\" />"
            + "<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\"><pic:pic>"
            + "<pic:nvPicPr><pic:cNvPr descr=\"a.png\" id=\"%d\" name=\"Picture\" /><pic:cNvPicPr>".formatted(FRAME + 1)
            + "<a:picLocks noChangeArrowheads=\"1\" noChangeAspect=\"1\" /></pic:cNvPicPr></pic:nvPicPr>";
    }

    private static String rest() {
        return "<a:stretch><a:fillRect /></a:stretch></pic:blipFill><pic:spPr bwMode=\"auto\"><a:xfrm>"
            + "<a:off x=\"0\" y=\"0\" /><a:ext cx=\"%d\" cy=\"%d\" /></a:xfrm><a:prstGeom prst=\"rect\">"
                .formatted(WIDTH, HEIGHT)
            + "<a:avLst /></a:prstGeom><a:noFill /><a:ln w=\"9525\"><a:noFill /><a:headEnd /><a:tailEnd /></a:ln>"
            + "</pic:spPr></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r>";
    }

    /**
     * Writes an informal figure showing one picture and gives why the writer refuses it.
     *
     * @param root the directory to write into, which is the repository of the document
     * @param name the name the figure points at the picture with
     * @return the message of the refusal
     */
    static String refusal(Path root, String name) {
        return String.valueOf(
            assertThrows(
                FailedRunException.class, () -> WrittenDocx.article(root, figure(INFORMAL, "", name, "P"))
            ).getMessage()
        );
    }

    /**
     * Gives the message by which the project path safety refuses a path.
     *
     * @param path the path
     * @return the message
     */
    static String unsafe(Path path) {
        return "Project path safety rejected %s, which leaves the project directory or passes through a symbolic link"
            .formatted(path);
    }
}
