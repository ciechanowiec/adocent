package eu.ciechanowiec.adocent.convert.docx.writer.reading;

import eu.ciechanowiec.adocent.convert.docx.writer.body.Inlines;
import org.w3c.dom.Element;

/**
 * The reading of one DocBook element that stands in running text.
 *
 * <p>A family of elements registers its readings in {@link Vocabulary}, under the local names of the
 * elements. A reading gives the running text the element stands for, which is put together with the
 * text around it where the two meet.
 */
@FunctionalInterface
interface InlineElement {

    /**
     * Reads one element.
     *
     * @param element the element
     * @param reading the reading of the document, which reads what the element holds
     * @return the running text the element stands for
     */
    Inlines inlines(Element element, Reading reading);
}
