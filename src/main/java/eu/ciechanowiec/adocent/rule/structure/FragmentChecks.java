package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.config.EffectiveConfiguration;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;

/**
 * The structure rules about the required document fragments.
 *
 * @param configuration the effective configuration of the run, which carries the fragments
 */
record FragmentChecks(EffectiveConfiguration configuration) {

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    List<BuiltInCheck> all() {
        return List.of(
            new DocumentHeader(this.configuration()),
            new HtmlPreamble(this.configuration()),
            new AboutSection(this.configuration()),
            new HtmlFooter(this.configuration())
        );
    }
}
