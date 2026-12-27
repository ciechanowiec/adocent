package eu.ciechanowiec.adocent.host.guarded;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The settings an editor reads for the files of a project from its {@code .editorconfig} files.
 *
 * <p>The search ends at the top directory of the Git repository, and no {@code .editorconfig} that is a
 * symbolic link is followed, so nothing outside the repository decides a verdict about it.
 *
 * @param repository the project whose settings are read
 */
record EditorSettings(ProjectRepository repository) implements SettingReader {

    private static final String FILE = ".editorconfig";

    @Override
    public Map<RequiredSetting, String> values(List<RequiredSetting> required) {
        Map<String, Map<String, String>> settings = required.stream().map(RequiredSetting::path).distinct()
            .collect(Collectors.toMap(Function.identity(), this::inForce));
        return required.stream().collect(
            Collectors.toMap(
                Function.identity(),
                setting -> settings.getOrDefault(setting.path(), Map.of()).getOrDefault(setting.name(), UNSPECIFIED)
            )
        );
    }

    /*
     * A file nearer the path decides over one further up, so the settings are laid over one another from
     * the top down.
     */
    private Map<String, String> inForce(String path) {
        Path file = this.repository().root().resolve(path);
        Map<String, String> settings = new HashMap<>();
        this.governing(file).reversed().forEach(
            directory -> settings.putAll(read(directory).settings(directory.relativize(file).toString()))
        );
        return Map.copyOf(settings);
    }

    /*
     * The directories whose file is read, the nearest first, ending with one that declares itself topmost.
     */
    private List<Path> governing(Path file) {
        List<Path> directories = Stream
            .iterate(file.getParent(), directory -> directory.startsWith(this.repository().top()), Path::getParent)
            .filter(directory -> Files.exists(directory.resolve(FILE), LinkOption.NOFOLLOW_LINKS))
            .toList();
        long below = directories.stream().takeWhile(directory -> !read(directory).topmost()).count();
        return directories.stream().limit(below + 1).toList();
    }

    /*
     * Every setting is written in ASCII, so the file is read in an encoding that accepts any byte. An editor
     * reads the settings of a file whose comments are not UTF-8 as well, and passes over the byte order mark
     * some editors on Windows start the file with.
     */
    private static EditorFile read(Path directory) {
        Path file = directory.resolve(FILE);
        if (Files.isSymbolicLink(file)) {
            throw new FailedRunException("%s is a symbolic link. Replace it with a regular file".formatted(file));
        }
        if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
            throw new FailedRunException("%s has to be a regular file".formatted(file));
        }
        try {
            String content = Files.readString(file, StandardCharsets.ISO_8859_1);
            return new EditorFile(content.replaceFirst("^\\P{ASCII}+", "").lines().toList());
        } catch (IOException exception) {
            throw new UncheckedIOException("Reading %s failed".formatted(file), exception);
        }
    }
}
