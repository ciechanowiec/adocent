package eu.ciechanowiec.adocent.report;

import java.util.List;
import java.util.Optional;

/**
 * What an initialization did to set a new project up, beside the files it synchronized.
 *
 * @param repositoryCreated whether the run created the Git repository
 * @param commit            the abbreviated name and the subject of the initial commit, when one was made
 * @param tree              the lines of the file tree after the initial commit, empty when none was made
 */
public record ProjectSetup(boolean repositoryCreated, Optional<String> commit, List<String> tree) {

    /**
     * Copies the tree so that the setup states the tree it was given.
     */
    public ProjectSetup {
        tree = List.copyOf(tree);
    }

    @Override
    public List<String> tree() {
        return List.copyOf(this.tree);
    }

    /**
     * Gives the setup of a run that set nothing up.
     *
     * @return a setup with no repository, no commit, and no tree
     */
    public static ProjectSetup none() {
        return new ProjectSetup(false, Optional.empty(), List.of());
    }
}
