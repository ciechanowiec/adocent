package eu.ciechanowiec.adocent.convert;

import eu.ciechanowiec.adocent.config.FootnotePlacement;
import java.util.regex.Pattern;

/**
 * Word's explicit placement and continuous counters, independent of reference-document sections.
 *
 * @param placement the requested note location
 */
record WordNoteProperties(FootnotePlacement placement) implements PartTransform {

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

    String settings(String xml) {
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
