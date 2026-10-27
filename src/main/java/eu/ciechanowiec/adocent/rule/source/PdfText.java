package eu.ciechanowiec.adocent.rule.source;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * A PDF text layer read with word geometry, preserving page boundaries and raised characters.
 *
 * @param file the archived PDF
 */
record PdfText(Path file) {

    private static final String WORD = "word";

    private static final String LINE = "line";

    private static final String PAGE = "page";

    /**
     * Reads the text layer without flattening superscripts into ordinary digits.
     *
     * @return the text, or nothing when extraction or parsing failed
     */
    Optional<String> read() {
        return new ToolRun(List.of("pdftotext", "-bbox-layout", "-enc", "UTF-8", this.file().toString(), "-"))
            .said().flatMap(PdfText::parsed).filter(text -> !text.isBlank());
    }

    private static Optional<String> parsed(String markup) {
        try {
            XMLStreamReader read = XmlText.streamed(
                new ByteArrayInputStream(markup.getBytes(StandardCharsets.UTF_8))
            );
            StringBuilder text = new StringBuilder();
            List<PdfWord> line = new ArrayList<>();
            while (read.hasNext()) {
                event(read, read.next(), line, text);
            }
            read.close();
            return Optional.of(text.toString());
        } catch (XMLStreamException | IllegalArgumentException _) {
            return Optional.empty();
        }
    }

    private static void event(
        XMLStreamReader read, int event, List<PdfWord> line, StringBuilder text
    ) throws XMLStreamException {
        if (event == XMLStreamConstants.START_ELEMENT && WORD.equals(read.getLocalName())) {
            line.add(PdfWord.of(read));
        } else if (event == XMLStreamConstants.END_ELEMENT) {
            ended(read.getLocalName(), line, text);
        }
    }

    private static void ended(String name, List<PdfWord> line, StringBuilder text) {
        if (LINE.equals(name)) {
            text.append(new PdfLine(line).text()).append('\n');
            line.clear();
        } else if (PAGE.equals(name)) {
            text.append('\f');
        }
    }
}
