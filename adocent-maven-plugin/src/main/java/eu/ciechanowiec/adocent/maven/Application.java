package eu.ciechanowiec.adocent.maven;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.apache.maven.plugin.descriptor.PluginDescriptor;
import org.eclipse.aether.artifact.DefaultArtifact;

/**
 * One version of the application, as Maven repositories hold it.
 *
 * @param files   the files the application and its libraries are resolved to
 * @param version the version of the application
 */
record Application(ResolvedFiles files, String version) {

    private static final String COORDINATES = "eu.ciechanowiec:adocent:jar:";

    /**
     * Gives the application of the version the running plugin has.
     *
     * @param files   the files the application and its libraries are resolved to
     * @param context what Maven tells the goal about itself, the descriptor of its plugin among it
     * @return the application
     */
    static Application of(ResolvedFiles files, Map<?, ?> context) {
        return Optional.ofNullable(context.get("pluginDescriptor"))
            .filter(PluginDescriptor.class::isInstance).map(PluginDescriptor.class::cast)
            .map(plugin -> new Application(files, plugin.getVersion()))
            .orElseThrow(() -> new IllegalStateException("Maven did not describe the running plugin"));
    }

    /**
     * Gives the process the commands of the application run in.
     *
     * <p>The process names the goal that initializes a project by its full coordinates, which Maven
     * accepts in any directory, whether or not a project file there declares the plugin.
     *
     * @param directory the directory the commands run in
     * @return the process
     */
    ApplicationProcess startedIn(Path directory) {
        HostPlatform.current().verified();
        return new ApplicationProcess(
            this.classPath(), directory,
            "mvn eu.ciechanowiec:adocent-maven-plugin:%s:init".formatted(this.version())
        );
    }

    /**
     * Resolves the application and every library its lock names, and checks each library against the lock.
     *
     * <p>The application stands first, because it carries a resource it gives precedence over the one of
     * the same name in a library.
     *
     * @return the class path the application is started with
     */
    private String classPath() {
        Path archive = this.files().of(List.of(new DefaultArtifact(COORDINATES + this.version()))).getFirst();
        List<LockedLibrary> locked = LibraryLock.of(archive).libraries();
        List<Path> libraries = this.files().of(locked.stream().map(LockedLibrary::artifact).toList());
        for (int index = 0; index < locked.size(); index++) {
            locked.get(index).verified(libraries.get(index));
        }
        return Stream.concat(Stream.of(archive), libraries.stream()).map(Path::toString)
            .collect(Collectors.joining(File.pathSeparator));
    }
}
