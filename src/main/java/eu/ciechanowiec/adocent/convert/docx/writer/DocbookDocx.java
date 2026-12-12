package eu.ciechanowiec.adocent.convert.docx.writer;

import eu.ciechanowiec.adocent.convert.docx.writer.part.DocumentLanguage;
import eu.ciechanowiec.adocent.convert.docx.writer.part.ReferencePackage;
import eu.ciechanowiec.adocent.convert.docx.writer.part.TableOfContents;
import eu.ciechanowiec.adocent.convert.docx.writer.part.WordArchive;
import eu.ciechanowiec.adocent.convert.docx.writer.picture.PictureFiles;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.XmlTree;
import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/**
 * The DOCX writer: one DocBook document written as the raw DOCX the corrections of a conversion work
 * on, against a reference document.
 *
 * <p>The styles, the settings, the page layout and the parts carried over unchanged are those of the
 * reference document. The document is written in the language its tag names, which also decides the
 * title of an abstract, and opens with a table of contents under the title given. Its code is
 * highlighted with Rouge in the theme named, as a rendered page highlights it, and its pictures are
 * read from inside its project repository alone. The same document
 * written twice gives the same bytes.
 * Whatever stops the writing leaves the target exactly as it found it.
 *
 * @param reference   the reference document, such as the one adocent carries or one of the project
 * @param languageTag the tag of the language the document is written in, such as en-US
 * @param contents    the title of the table of contents
 * @param theme       the name of the Rouge theme code is highlighted in, such as {@link #DEFAULT_THEME}
 * @param repository  the project repository the document belongs to, which no picture it shows is
 *                    read from outside of
 */
public record DocbookDocx(
    Path reference, String languageTag, String contents, String theme, ProjectRepository repository
) {

    /**
     * The Rouge theme code is highlighted in when the document names none, as a rendered page has it.
     */
    public static final String DEFAULT_THEME = "github";

    /**
     * Writes one DocBook document as a DOCX.
     *
     * @param docbook   the DocBook document
     * @param directory the directory the resources the document points at are resolved against, which is
     *                  the directory of the document
     * @param target    the file to write the DOCX to
     * @throws FailedRunException when the DocBook holds something the writer cannot convert, or a
     *                            reference document or the target cannot be read or written
     */
    public void written(String docbook, Path directory, Path target) {
        DocbookDocument document = new DocumentReading(
            XmlTree.root(
                TabStops.expanded(docbook).getBytes(StandardCharsets.UTF_8), "DocBook the DOCX writer converts"
            )
        ).document();
        WordParts parts = new WordParts(
            ReferencePackage.read(this.reference()), ReferencePackage.bundled(),
            new DocumentLanguage(this.languageTag()), new TableOfContents(this.contents())
        );
        PictureFiles files = new PictureFiles(this.repository(), directory.toAbsolutePath().normalize());
        new WordArchive(parts.written(document, files, new CodeTheme(this.theme()))).writtenTo(target);
    }
}
