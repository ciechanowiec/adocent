package eu.ciechanowiec.adocent.convert.docx.note;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import eu.ciechanowiec.adocent.convert.docx.wordml.PartTransform;
import eu.ciechanowiec.adocent.convert.docx.wordml.XmlRewrite;
import java.util.regex.Pattern;

/**
 * Word's explicit placement and continuous counters, independent of reference-document sections.
 *
 * @param placement the requested note location
 */
public record WordNoteProperties(FootnotePlacement placement) implements PartTransform {

    private static final Pattern NOTES = Pattern.compile(
        "(?U)<w:(?:footnotePr|endnotePr)\\b[^>]*(?:/>|>.*?</w:(?:footnotePr|endnotePr)>)", Pattern.DOTALL
    );

    private static final XmlRewrite SECTION = new XmlRewrite("(?U)<w:sectPr\\b([^>]*?)(/?>)");

    @Override
    public String applied(String xml) {
        return SECTION.in(
            NOTES.matcher(xml).replaceAll(""),
            section -> "<w:sectPr" + section.group(1) + ">" + this.properties()
                + ("/>".equals(section.group(2)) ? "</w:sectPr>" : "")
        );
    }

    /**
     * Removes the note properties from the settings part, so that only the section properties
     * this writes place the notes.
     *
     * @param xml the settings part
     * @return the settings part without note properties
     */
    public String settings(String xml) {
        return NOTES.matcher(xml).replaceAll("");
    }

    private String properties() {
        boolean end = this.placement() == FootnotePlacement.END;
        String name = end ? "endnotePr" : "footnotePr";
        String position = end ? "docEnd" : "pageBottom";
        return "<w:" + name + "><w:pos w:val=\"" + position + "\" />"
            + "<w:numFmt w:val=\"decimal\" /><w:numStart w:val=\"1\" />"
            + "<w:numRestart w:val=\"continuous\" /></w:" + name + ">";
    }
}
