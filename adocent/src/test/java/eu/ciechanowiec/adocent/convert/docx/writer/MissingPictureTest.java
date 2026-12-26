package eu.ciechanowiec.adocent.convert.docx.writer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Set;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledIfSystemProperty;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

/**
 * A picture whose file does not exist is shown as its alternative text, and a name the writer refuses,
 * or a path of which it cannot be told whether a file stands there, still stops the conversion.
 */
class MissingPictureTest {

    @Test
    void showsTheAlternativeTextOfAMissingPictureInRunningTextAndNumbersNothing(@TempDir Path root) {
        WrittenDocx written = WrittenDocx.article(
            root, "<simpara>See <inlinemediaobject><imageobject><imagedata fileref=\"gone.png\"/></imageobject>"
                + "<textobject><phrase>gone <emphasis>picture</emphasis></phrase></textobject></inlinemediaobject>"
                + " <link xl:href=\"https://example.com\">x</link></simpara>"
        );
        assertEquals(
            "    <w:p><w:pPr><w:pStyle w:val=\"FirstParagraph\" /></w:pPr>" + run("See") + run(" ") + run("gone")
                + run(" ") + "<w:r><w:rPr><w:i /><w:iCs /></w:rPr><w:t xml:space=\"preserve\">picture</w:t></w:r>"
                + run(" ") + "<w:hyperlink r:id=\"rId49\"><w:r><w:rPr><w:rStyle w:val=\"Hyperlink\" /></w:rPr>"
                + "<w:t xml:space=\"preserve\">x</w:t></w:r></w:hyperlink></w:p>\n",
            written.body()
        );
        assertFalse(written.text("word/_rels/document.xml.rels").contains("/image\""));
    }

    @Test
    void showsAMissingPictureOfAFigureAsItsAlternativeTextInAFigureTableBeforeTheCaption(@TempDir Path root) {
        String body = WrittenDocx.article(
            root, PictureTest.figure("figure xml:id=\"fig\"", "<title>Cap</title>", "missing/gone.png", "Gone")
                + "<simpara>After.</simpara>"
        ).body();
        assertEquals(
            "    <w:bookmarkStart w:id=\"49\" w:name=\"fig\" />\n    <w:tbl><w:tblPr>"
                + "<w:tblStyle w:val=\"FigureTable\" /><w:tblW w:type=\"auto\" w:w=\"0\" /><w:jc w:val=\"center\" />"
                + "<w:tblLook w:firstRow=\"0\" w:lastRow=\"0\" w:firstColumn=\"0\" w:lastColumn=\"0\" />"
                + "</w:tblPr><w:tblGrid>"
                + "<w:gridCol w:w=\"7920\" /></w:tblGrid><w:tr><w:tc><w:tcPr /><w:p><w:pPr>"
                + "<w:pStyle w:val=\"Compact\" /><w:jc w:val=\"center\" /></w:pPr>" + run("Gone")
                + "</w:p></w:tc></w:tr></w:tbl>\n    <w:p><w:pPr><w:pStyle w:val=\"ImageCaption\" /></w:pPr>"
                + run("Cap") + "</w:p>\n    <w:bookmarkEnd w:id=\"49\" />\n    <w:p><w:pPr>"
                + "<w:pStyle w:val=\"BodyText\" /></w:pPr>" + run("After.") + "</w:p>\n",
            body
        );
    }

    @Test
    void stillRefusesAMissingPictureNamedOutsideTheRepository(@TempDir Path root) {
        assertEquals(PictureTest.unsafe(root.resolve("../gone.png")), PictureTest.refusal(root, "../gone.png"));
        assertEquals(
            "The DOCX writer reads a picture only by a path relative to the document, which /gone.png is not",
            PictureTest.refusal(root, "/gone.png")
        );
    }

    @Test
    @EnabledOnOs({OS.LINUX, OS.MAC})
    @DisabledIfSystemProperty(named = "user.name", matches = "root", disabledReason = "a superuser searches anything")
    @SneakyThrows
    void refusesAPictureOfWhichItCannotBeToldWhetherItExists(@TempDir Path root) {
        Path locked = Files.createDirectory(root.resolve("locked"));
        Files.setPosixFilePermissions(locked, Set.of());
        try {
            assertEquals(
                "The picture %s cannot be read: AccessDeniedException".formatted(locked.resolve("gone.png")),
                PictureTest.refusal(root, "locked/gone.png")
            );
        } finally {
            Files.setPosixFilePermissions(locked, PosixFilePermissions.fromString("rwx------"));
        }
    }

    private static String run(String text) {
        return "<w:r><w:t xml:space=\"preserve\">%s</w:t></w:r>".formatted(text);
    }
}
