package eu.ciechanowiec.adocent.convert.docx.writer;

import lombok.experimental.UtilityClass;

/**
 * The namespaces the parts of the archive declare, and what opens every part.
 */
@UtilityClass
final class WordNamespaces {

    /**
     * The declaration every part opens with.
     */
    static final String DECLARATION = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>";

    /**
     * The main namespace of word processing markup.
     */
    static final String MAIN = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";

    /**
     * The namespace of the relationships between parts.
     */
    static final String RELATIONSHIPS = "http://schemas.openxmlformats.org/package/2006/relationships";

    /**
     * The namespace of the types of relationship of the document.
     */
    static final String RELATIONSHIP_TYPES = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";

    /**
     * The declarations the document, its notes and its comments open with.
     */
    static final String CONTENT = " xmlns:w=\"" + MAIN + "\""
        + " xmlns:m=\"http://schemas.openxmlformats.org/officeDocument/2006/math\""
        + " xmlns:r=\"" + RELATIONSHIP_TYPES + "\""
        + " xmlns:o=\"urn:schemas-microsoft-com:office:office\""
        + " xmlns:v=\"urn:schemas-microsoft-com:vml\""
        + " xmlns:w10=\"urn:schemas-microsoft-com:office:word\""
        + " xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\""
        + " xmlns:pic=\"http://schemas.openxmlformats.org/drawingml/2006/picture\""
        + " xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\"";
}
