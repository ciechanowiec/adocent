package eu.ciechanowiec.adocent.convert.docx.writer;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Block;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Body;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Runs;
import eu.ciechanowiec.adocent.convert.docx.writer.body.Writing;
import eu.ciechanowiec.adocent.convert.docx.writer.content.TextTokens;
import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphLook;
import eu.ciechanowiec.adocent.convert.docx.writer.look.ParagraphStyle;
import eu.ciechanowiec.adocent.convert.docx.writer.part.DocumentLanguage;
import eu.ciechanowiec.adocent.convert.docx.writer.part.TableOfContents;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.Nodes;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.PartMarkup;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WordNamespaces;
import eu.ciechanowiec.adocent.convert.docx.writer.xml.WrittenMarkup;
import java.util.List;
import java.util.stream.Collectors;
import org.w3c.dom.Element;

/**
 * The document part of a converted document: its head, its table of contents, its body and the
 * layout of its pages.
 *
 * <p>The head is written first in the part, one paragraph for the title, the subtitle, each author
 * and the date, each laid out over lines, followed by the abstract under its title. Then come the
 * table of contents and every element of the body on a line of its own, a body without elements
 * being one line holding nothing but its indentation, and the section properties of the reference
 * document last, laid out over lines. The abstract is written before anything else,
 * so whatever it numbers is numbered first, and the title, subtitle, authors and date before the body.
 *
 * @param document the document
 * @param layout   the section properties of the reference document
 * @param contents the table of contents
 * @param language the language the document is written in
 */
record DocumentPart(DocbookDocument document, Element layout, TableOfContents contents, DocumentLanguage language) {

    private static final String INDENT = "    ";

    private static final String NEWLINE = "\n";

    /**
     * Writes the document part.
     *
     * @param writing the writing of the document
     * @return its markup
     */
    String markup(Writing writing) {
        Body body = new Body(writing, new WrittenMarkup(), ParagraphLook.body());
        Head head = this.document().head();
        String summary = this.summary(body);
        String opening = headed("Title", head.title(), body) + headed("Subtitle", head.subtitle(), body)
            + head.authors().stream().map(author -> headed("Author", author, body)).collect(Collectors.joining())
            + headed("Date", head.date(), body);
        writing.passageOpened();
        WrittenMarkup elements = new WrittenMarkup();
        body.into(elements).written(this.document().blocks());
        String written = elements.pieces().isEmpty() ? INDENT + NEWLINE : lines(elements);
        return WordNamespaces.DECLARATION + NEWLINE + WordNamespaces.contentOpening("w:document") + ">" + NEWLINE
            + "<w:body>" + NEWLINE + opening + summary + INDENT + this.contents().markup(body) + NEWLINE
            + written + this.sections() + NEWLINE + "  </w:body>" + NEWLINE + "</w:document>" + NEWLINE;
    }

    private String summary(Body body) {
        List<Block> blocks = this.document().head().summary();
        if (blocks.isEmpty()) {
            return "";
        }
        WrittenMarkup elements = new WrittenMarkup();
        body.into(elements).styled("Abstract").written(blocks);
        return headed("AbstractTitle", TextTokens.of(this.language().summary()), body) + lines(elements);
    }

    private String sections() {
        Element properties = (Element) this.layout().cloneNode(true);
        Nodes.children(properties).stream().filter(node -> !(node instanceof Element)).forEach(properties::removeChild);
        return PartMarkup.laidOut(properties, "").lines().map(line -> INDENT + line)
            .collect(Collectors.joining(NEWLINE));
    }

    private static String headed(String style, Inlines content, Body body) {
        return content.isEmpty() ? ""
            : INDENT + "<w:p>" + NEWLINE + "      <w:pPr>" + NEWLINE + "        " + ParagraphStyle.markup(style)
                + NEWLINE + "      </w:pPr>" + NEWLINE + "      " + Runs.of(body, content) + NEWLINE + INDENT
                + "</w:p>" + NEWLINE;
    }

    private static String lines(WrittenMarkup elements) {
        return elements.pieces().stream().map(element -> INDENT + element + NEWLINE).collect(Collectors.joining());
    }
}
