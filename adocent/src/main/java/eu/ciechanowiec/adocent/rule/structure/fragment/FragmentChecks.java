package eu.ciechanowiec.adocent.rule.structure.fragment;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * The structure rules about what the configuration file settles for a document.
 *
 * <p>The required document fragments are the text a document has to carry, and the attributes the
 * conversion settings own are the declarations it must leave to the configuration file. Both say the
 * same thing from opposite ends: the configuration file decides, and the document complies.
 *
 * @param configuration the effective configuration of the run, which carries the fragments
 */
public record FragmentChecks(EffectiveConfiguration configuration) {

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return List.of(
            new DocumentHeader(this.configuration()),
            new HtmlPreamble(this.configuration()),
            new AboutSection(this.configuration()),
            new HtmlFooter(this.configuration()),
            new ConfiguredAttribute()
        );
    }
}
