package eu.ciechanowiec.adocent.convert.docx.wordml;

/**
 * One correction made to one part of a converted DOCX.
 *
 * <p>A DOCX is a zip archive of XML parts, and every correction adocent makes to one is a rewrite of
 * the text of that part. The corrections are text rewrites rather than tree edits because Word writes
 * the same tree in more than one way and the markup a conversion produces is the narrow shape one
 * converter writes, so matching that shape is both simpler and less likely to disturb what it did not
 * mean to touch.
 */
@FunctionalInterface
public interface PartTransform {

    /**
     * Corrects one part.
     *
     * @param xml the part as it stands
     * @return the part as it is to stand
     */
    String applied(String xml);
}
