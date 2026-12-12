package eu.ciechanowiec.adocent.convert.docx.numbering;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * The namespaces the numbering of a converted DOCX has to open on.
 *
 * <p>The numbering adocent writes carries markup Word added after the format was settled, and a
 * reader that predates it is told to walk past what it cannot read rather than refuse the archive.
 * That takes two declarations on the opening tag and one list naming which of them is walked past,
 * and each of the three is written only where the part does not already carry it, since a namespace
 * declared twice over is an archive no reader opens at all.
 *
 * <p>Only the numbering opens on markup of that kind, so every other part of the archive is left
 * exactly as it stands.
 */
class CompatNamespacesTest {

    private static final String COMPAT
        = " xmlns:mc=\"http://schemas.openxmlformats.org/markup-compatibility/2006\"";

    private static final String EXTENDED
        = " xmlns:w14=\"http://schemas.microsoft.com/office/word/2010/wordml\"";

    private static final String SKIPPED = " mc:Ignorable=\"w14\"";

    @Test
    void declaresBothNamespacesOverAPartThatDeclaresNeither() {
        assertEquals(
            numbering(COMPAT + EXTENDED + SKIPPED), new CompatNamespaces().applied(numbering(""))
        );
    }

    @Test
    void declaresNothingOverAPartThatOpensOnNoNumbering() {
        String styles = "<w:styles xmlns:w=\"w\"><w:style w:styleId=\"Normal\" /></w:styles>";
        assertEquals(styles, new CompatNamespaces().applied(styles));
    }

    @Test
    void declaresNeitherNamespaceASecondTimeNorSkipsTheSameOneTwice() {
        String declared = numbering(COMPAT + EXTENDED + SKIPPED);
        assertEquals(declared, new CompatNamespaces().applied(declared));
    }

    @Test
    void addsTheSkippableNamespaceToTheOnesAPartAlreadyWalksPast() {
        String declared = numbering(COMPAT + EXTENDED + " mc:Ignorable=\"v\"");
        assertEquals(
            declared.replace("mc:Ignorable=\"v\"", "mc:Ignorable=\"v w14\""),
            new CompatNamespaces().applied(declared)
        );
    }

    /*
     * A numbering part opening on whichever namespaces are named, and carrying one list.
     */
    private static String numbering(String declared) {
        return "<w:numbering xmlns:w=\"w\"%s><w:num w:numId=\"1\" /></w:numbering>".formatted(declared);
    }
}
