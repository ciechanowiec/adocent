package eu.ciechanowiec.adocent.host.guarded;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.GitProgram;
import eu.ciechanowiec.adocent.host.GitReply;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The attributes Git reads for the files of a project.
 *
 * <p>Git is asked as a document run asks it, so an attribute the account declares for all its
 * repositories does not pass for one the project declares.
 *
 * @param repository the project whose attributes are read
 * @param git        the Git that reads them
 */
record GitAttributes(ProjectRepository repository, GitProgram git) implements SettingReader {

    private static final int FIELDS = 3;

    GitAttributes {
        git = unindexed(repository, git.documentary());
    }

    /*
     * Git reads an attributes file missing from the working tree from its index instead, so a deleted file
     * would count here and be missing from the next clone. The index is therefore named as a file that
     * cannot exist, in a directory where adocent allows no file of that name.
     */
    private static GitProgram unindexed(ProjectRepository repository, GitProgram git) {
        Map<String, String> environment = new HashMap<>(git.environment());
        environment.put("GIT_INDEX_FILE", repository.root().resolve(".adocent/no-index").toString());
        return new GitProgram(git.program(), environment);
    }

    /*
     * Git answers with three fields closed by a zero byte each, the path, the attribute, and its value,
     * for every path and every attribute it was asked about.
     */
    @Override
    public Map<RequiredSetting, String> values(List<RequiredSetting> required) {
        List<String> arguments = Stream.concat(
            Stream.of("check-attr", "-z", "--stdin"), required.stream().map(RequiredSetting::name).distinct()
        ).toList();
        String asked = required.stream().map(RequiredSetting::path).distinct().map(path -> path + "\0")
            .collect(Collectors.joining());
        GitReply reply = this.git().answer(this.repository().root(), arguments, asked);
        if (reply.code() != 0) {
            throw new FailedRunException("Git could not tell which attributes it reads: %s".formatted(reply.reason()));
        }
        Map<List<String>, String> answers = reply.records(FIELDS).stream()
            .collect(Collectors.toMap(fields -> fields.subList(0, FIELDS - 1), List::getLast));
        return required.stream().collect(
            Collectors.toMap(
                Function.identity(),
                setting -> answers.getOrDefault(List.of(setting.path(), setting.name()), UNSPECIFIED)
            )
        );
    }
}
