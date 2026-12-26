package eu.ciechanowiec.adocent.convert.docx.writer;

import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.host.resource.CarriedResource;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import lombok.SneakyThrows;

/**
 * A DOCX the writer wrote, read back part by part.
 *
 * @param parts the bytes of every part, under its name, in the order the archive lists them
 */
public record WrittenDocx(Map<String, byte[]> parts) {

    /**
     * The opening of a DocBook article, as the renderer writes it.
     */
    public static final String OPENING = """
        <?xml version="1.0" encoding="UTF-8"?>
        <?asciidoc-toc?>
        <article xmlns="http://docbook.org/ns/docbook" xmlns:xl="http://www.w3.org/1999/xlink" \
        version="5.0" xml:lang="en">
        """;

    /**
     * The closing of a DocBook article.
     */
    public static final String CLOSING = "\n</article>\n";

    /**
     * Copies the parts so that the record holds what it was given and nothing reaches them after.
     */
    public WrittenDocx {
        parts = Collections.unmodifiableMap(new LinkedHashMap<>(parts));
    }

    /**
     * Writes a DocBook article holding the given markup with the reference document adocent carries.
     *
     * @param root   the directory to write into
     * @param markup what the article holds
     * @return the written DOCX
     */
    public static WrittenDocx article(Path root, String markup) {
        return of(root, OPENING + markup + CLOSING, "en-US");
    }

    /**
     * Writes a DocBook document with the reference document adocent carries.
     *
     * @param root     the directory to write into
     * @param docbook  the document
     * @param language the language tag of the document
     * @return the written DOCX
     */
    public static WrittenDocx of(Path root, String docbook, String language) {
        return of(root, docbook, language, reference(root));
    }

    /**
     * Writes a DocBook document with a given reference document.
     *
     * @param root      the directory to write into
     * @param docbook   the document
     * @param language  the language tag of the document
     * @param reference the reference document
     * @return the written DOCX
     */
    public static WrittenDocx of(Path root, String docbook, String language, Path reference) {
        Path target = root.resolve("written.docx");
        new DocbookDocx(reference, language, "Contents", DocbookDocx.DEFAULT_THEME, new ProjectRepository(root))
            .written(docbook, root, target);
        return read(target);
    }

    /**
     * Copies the reference document adocent carries into a directory.
     *
     * @param root the directory
     * @return the copy
     */
    @SneakyThrows
    public static Path reference(Path root) {
        return Files.write(
            root.resolve("reference.docx"), new CarriedResource("/embedded/conversion/reference.docx").bytes()
        );
    }

    /**
     * Reads every part of an archive.
     *
     * @param archive the archive
     * @return its parts
     */
    @SneakyThrows
    public static WrittenDocx read(Path archive) {
        Map<String, byte[]> parts = new LinkedHashMap<>();
        try (ZipFile opened = new ZipFile(archive.toFile())) {
            for (ZipEntry entry : Collections.list(opened.entries())) {
                parts.put(entry.getName(), bytes(opened, entry));
            }
        }
        return new WrittenDocx(parts);
    }

    private static byte[] bytes(ZipFile opened, ZipEntry entry) throws IOException {
        try (InputStream stream = opened.getInputStream(entry)) {
            return stream.readAllBytes();
        }
    }

    /**
     * Reads one part as text.
     *
     * @param name the name of the part
     * @return its text
     */
    public String text(String name) {
        return new String(this.parts().get(name), StandardCharsets.UTF_8);
    }

    /**
     * Gives the body of the document part, from the table of contents on, without the section
     * properties.
     *
     * @return the lines of the body after the table of contents
     */
    public String body() {
        String document = this.text("word/document.xml");
        return document.substring(
            document.indexOf("</w:sdt>\n") + "</w:sdt>\n".length(), document.indexOf("    <w:sectPr>")
        );
    }

    /**
     * Gives the names of the parts.
     *
     * @return the names, in the order the archive lists them
     */
    public List<String> names() {
        return List.copyOf(this.parts().keySet());
    }
}
