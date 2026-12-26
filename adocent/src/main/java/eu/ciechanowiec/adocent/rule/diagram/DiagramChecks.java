package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.diagram.drawio.DrawioCheck;
import eu.ciechanowiec.adocent.rule.diagram.drawio.DrawioEvidence;
import java.util.List;
import java.util.stream.Stream;

/**
 * Every rule of the diagram group.
 *
 * <p>The group is closed: the rules named here are the diagram rules adocent has, and a run reads a
 * document with all of them or with the subset the configuration leaves enabled. No diagram rule
 * reads a numeric setting, so none of them is given the configuration to read one from.
 *
 * @param repository the writing repository containing referenced diagram images
 */
public record DiagramChecks(ProjectRepository repository) {

    private static final String GROUP = "Diagram";

    /**
     * Gives every rule of the group.
     *
     * @return the rules, each ready to read a document
     */
    public List<BuiltInCheck> all() {
        return Stream.of(
            List.<BuiltInCheck>of(new TitleLanguage(), new Tabs(), new TrailingSpace(), new Charset()),
            this.geometry(), this.drawio()
        ).flatMap(List::stream).toList();
    }

    private List<BuiltInCheck> drawio() {
        DrawioEvidence evidence = new DrawioEvidence(this.repository());
        return Stream.of("DrawioParse", "DrawioDuplicateId", "DrawioReference", "DrawioHierarchy", "DrawioGeometry")
            .<BuiltInCheck>map(name -> new DrawioCheck(rule(name), evidence)).toList();
    }

    private List<BuiltInCheck> geometry() {
        return List.of(
            new ElementLabels(),
            new ArrowDirection(),
            new ArrowEndpoints(),
            new BoxAlignment(),
            new CornerSupport(),
            new JunctionSupport(),
            new LifelineAlignment()
        );
    }

    /**
     * Names one rule of the diagram group.
     *
     * @param name the name of the rule inside the group
     * @return the rule ID the catalog carries that rule under
     */
    static RuleId rule(String name) {
        return RuleId.of(GROUP, name);
    }
}
