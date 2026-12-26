package eu.ciechanowiec.adocent.maven;

import java.nio.file.Path;
import java.util.List;
import org.eclipse.aether.RepositorySystem;
import org.eclipse.aether.RepositorySystemSession;
import org.eclipse.aether.artifact.Artifact;
import org.eclipse.aether.repository.RemoteRepository;
import org.eclipse.aether.resolution.ArtifactRequest;
import org.eclipse.aether.resolution.ArtifactResolutionException;

/**
 * The files of artifacts, fetched the way the build fetches its plugins.
 *
 * <p>Only the named files are asked for, never the project file an artifact is published with. A library
 * can declare a repository of its own there, and Maven would then ask that repository in every build.
 *
 * @param repositories the artifact resolver of Maven
 * @param session      the resolver session of the build, which holds the local repository and the mirrors
 * @param remotes      the repositories the build takes plugins from
 */
record ResolvedFiles(
    RepositorySystem repositories, RepositorySystemSession session, List<RemoteRepository> remotes
) {

    ResolvedFiles {
        remotes = List.copyOf(remotes);
    }

    /**
     * Gives the file of each artifact.
     *
     * @param artifacts the artifacts to resolve
     * @return the files, in the order of the artifacts
     */
    List<Path> of(List<Artifact> artifacts) {
        List<ArtifactRequest> requests = artifacts.stream()
            .map(artifact -> new ArtifactRequest(artifact, this.remotes, ""))
            .toList();
        try {
            return this.repositories.resolveArtifacts(this.session, requests).stream()
                .map(result -> result.getArtifact().getFile().toPath())
                .toList();
        } catch (ArtifactResolutionException exception) {
            throw new IllegalStateException("The files adocent runs from could not be resolved", exception);
        }
    }
}
