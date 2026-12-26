package eu.ciechanowiec.adocent.convert.tree;

import eu.ciechanowiec.adocent.convert.rendering.ConvertWorkspace;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.host.SafePath;
import eu.ciechanowiec.adocent.rule.NativeRecords;
import java.util.List;
import lombok.experimental.UtilityClass;

/**
 * Matching English and Polish export scenarios retain identical quoted evidence.
 */
@UtilityClass
public final class LegalQuotationFixture {

    public static final String UNITS
        = "Art. 21^2^, art. 300^97^, § 1^1^; art. 21^1^-21^16^; art. 4^1^ i 4^2^. art. 212.";

    public static final List<String> RAISED = List.of("2", "97", "1", "1", "16", "1", "2");

    public static final String LITERALS = "_italic_ *bold* `code` {probe} link:https://example.invalid[name] "
        + "image::absent.png[image] pass:[<sup>9</sup>] [brackets] <script>unsafe</script> & &#93; + ++ +++ x^2^ end.";

    static final String RECORD = """

        [[sources]]
        == Sources

        . [[record,Act Record]]_Act Record_
        [horizontal.source-fields]
        Type:: Report
        """;

    static String source(String body) {
        return "= Quotation export\n:probe: SHOULD-NOT-EXPAND\n\n" + body + RECORD;
    }

    public static String citation(String quote) {
        return "Claim.footnote:evidence[<<record>>, page 1: \"+" + quote.replace("]", "\\]") + "+\".]\n\n";
    }

    public static SafePath written(ConvertWorkspace workspace, Language language, String body) {
        return workspace.written(
            "quotation." + language.label() + ".adoc", new NativeRecords(language).text(source(body))
        );
    }
}
