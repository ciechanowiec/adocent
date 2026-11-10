package eu.ciechanowiec.adocent.rule.diagram.drawio;

import eu.ciechanowiec.adocent.host.FailedRunException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.w3c.dom.Element;

/**
 * Dispatch by the explicitly supported image format, with no speculative decoder fallback.
 *
 * @param suffix the PNG or SVG suffix
 * @param budget the boundaries of the whole asset
 */
record DrawioAsset(String suffix, DrawioBudget budget) {

    private static final String SVG = "svg";

    private static final String CONTENT = "content";

    private static final Set<String> ENCODED_ROOTS = Set.of("%3CmxGraphModel", "%3Cmxfile");

    DrawioAssessment assessed(byte[] bytes) {
        DrawioAssessment result = this.read(bytes);
        this.budget().tick();
        return result;
    }

    private DrawioAssessment read(byte[] bytes) {
        try {
            Optional<String> xml = "png".equals(this.suffix()) ? new DrawioPng(this.budget()).xml(bytes)
                : this.svg(bytes);
            return xml.map(text -> new DrawioModels(this.budget()).assessed(text))
                .orElseGet(() -> new DrawioAssessment(false, List.of()));
        } catch (DrawioMalformedException exception) {
            return DrawioAssessment.malformed("unknown", exception);
        }
    }

    private Optional<String> svg(byte[] bytes) {
        Element root = this.svgRoot(bytes);
        if (!SVG.equals(root.getTagName()) || !root.hasAttribute(CONTENT)) {
            return Optional.empty();
        }
        return this.content(root.getAttribute(CONTENT).strip());
    }

    private Optional<String> content(String content) {
        try {
            String decoded = content.regionMatches(true, 0, "%3C", 0, "%3C".length())
                ? new DrawioText(this.budget()).uri(content) : content;
            return new DrawioXml(this.budget()).firstElement(decoded)
                .filter(name -> Set.of("mxGraphModel", "mxfile").contains(name)).map(_ -> decoded);
        } catch (DrawioMalformedException exception) {
            if (ENCODED_ROOTS.stream().anyMatch(content::startsWith)) {
                throw exception;
            }
            throw new FailedRunException("Draw.io assessment could not identify the encoded SVG content", exception);
        }
    }

    private Element svgRoot(byte[] bytes) {
        try {
            return new DrawioXml(this.budget()).root(new DrawioText(this.budget()).utf8(bytes));
        } catch (DrawioMalformedException exception) {
            throw new FailedRunException("Draw.io assessment could not inspect the SVG container", exception);
        }
    }
}
