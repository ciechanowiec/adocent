package eu.ciechanowiec.adocent.fixture;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Every suffix the quote check reads text out of, and how a fixture writes a file of that suffix.
 *
 * <p>The extraction table of the specification names a way of reading text for each suffix, and a
 * fixture proving that reading needs a file written the way that suffix is written. The suffixes are
 * therefore listed here against the writers that produce them, so that the corpus covers the table
 * by construction rather than by anyone remembering to add a case.
 *
 * <p>One name is claimed ahead of its suffix. A page-described document is written with a text
 * layer, and the one named {@code blank-page.pdf} is written without wording of any kind, because a
 * fixture proving that nothing can be read out of a source needs a source nothing can be read out
 * of, and a blank page is the plainest one.
 *
 * <p>One suffix of the table is missing on purpose. No writer the Java runtime carries writes the
 * WEBP format, so a file of that suffix is carried in the test resources instead, encoded as text,
 * and is decoded there rather than made here.
 *
 * @param suffixes the suffixes this kind is written under, separated by spaces
 * @param making   what writes a file of this kind under a given name
 */
record ArchivedFile(String suffixes, Function<String, byte[]> making) {

    private static final String SEPARATOR = " ";

    /*
     * A file with no container around it, which is what a suffix no other kind claims is read as.
     * It stands outside the list because it is the answer to finding nothing rather than a kind to
     * be searched.
     */
    private static final ArchivedFile PLAIN
        = new ArchivedFile("", _ -> written(String.join("\n", ArchivedText.LINES)));

    private static final List<ArchivedFile> KINDS = List.of(
        new ArchivedFile("blank-page.pdf", _ -> WrittenPdf.blank()),
        new ArchivedFile(".pdf", _ -> WrittenPdf.bytes()),
        new ArchivedFile(".docx", _ -> WrittenOffice.word()),
        new ArchivedFile(".pptx", _ -> WrittenOffice.slides()),
        new ArchivedFile(".xlsx", _ -> WrittenOffice.sheet()),
        new ArchivedFile(".ods", _ -> WrittenOffice.spreadsheet()),
        new ArchivedFile(".odt .odp", _ -> WrittenOffice.open()),
        new ArchivedFile(".html .htm .xhtml", _ -> written(WrittenPage.markup())),
        new ArchivedFile(".eml", _ -> WrittenMail.bytes()),
        new ArchivedFile(".png .jpg .jpeg .tif .tiff .bmp .gif", WrittenImage::bytes)
    );

    /**
     * Writes a file of the kind the suffix of a name puts it in.
     *
     * @param name the name the archived file is stored under
     * @return the bytes of that file
     */
    static byte[] made(String name) {
        String written = name.toLowerCase(Locale.ROOT);
        return KINDS.stream()
            .filter(kind -> kind.claims(written))
            .findFirst()
            .orElse(PLAIN)
            .making()
            .apply(name);
    }

    /*
     * The wording of a source that carries no container is the wording itself, and a page is the
     * one container whose bytes are the text it is written as, so both are turned into bytes here
     * rather than by a writer of their own.
     */
    private static byte[] written(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    private boolean claims(String name) {
        return Stream.of(this.suffixes().split(SEPARATOR)).anyMatch(name::endsWith);
    }
}
