package eu.ciechanowiec.adocent.convert.docx.note;

import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Endnote styles inherit the formatted footnote appearance unless the reference already defines them.
 */
public record EndnoteStyles() implements PartTransform {

    private static final Pattern STYLES = Pattern.compile(
        "(?U)<w:style\\b[^>]*w:styleId=\"Footnote(Text|BlockText|Reference|Anchor)\"[^>]*>.*?</w:style>", Pattern.DOTALL
    );

    @Override
    public String applied(String xml) {
        String added = STYLES.matcher(xml).results()
            .filter(style -> !xml.contains("w:styleId=\"Endnote" + style.group(1) + "\""))
            .map(MatchResult::group)
            .map(
                style -> style.replaceAll(
                    "((?:w:styleId|w:val)=\")Footnote(Text|BlockText|Reference|Anchor)(\")", "$1Endnote$2$3"
                ).replace("w:val=\"footnote ", "w:val=\"endnote ")
            ).collect(Collectors.joining());
        return XmlRewrite.once(xml, "</w:styles>", added + "</w:styles>");
    }
}
