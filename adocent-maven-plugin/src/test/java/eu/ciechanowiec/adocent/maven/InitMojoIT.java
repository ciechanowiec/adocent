package eu.ciechanowiec.adocent.maven;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import lombok.SneakyThrows;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The goal that initializes a project, run by Maven where nothing of adocent is installed.
 */
class InitMojoIT {

    private static final String CONFIGURATION = ".adocent/adocent.yaml";

    /*
     * The directory holds no project file, so Maven finds the goal by its coordinates alone. A build that
     * skips its tests still initializes, because initializing checks nothing.
     */
    @Test
    void setsAProjectUpInADirectoryWithoutAProjectFile(@TempDir Path workspace) {
        SampleBuild build = SampleBuild.supplied(workspace);
        SampleBuild.Outcome outcome = build.ran(Map.of(), SampleBuild.INIT_GOAL, "-DskipTests");
        assertEquals(0, outcome.code(), outcome.output());
        assertTrue(Files.isRegularFile(build.project().resolve(CONFIGURATION)), outcome.output());
        assertTrue(Files.isDirectory(build.project().resolve(".git")), outcome.output());
        assertTrue(outcome.output().contains("Set up with adocent "), outcome.output());
        assertFalse(outcome.output().contains("adocent lint"), outcome.output());
    }

    /*
     * A goal that ran in every module would set each of them up as a project of its own.
     */
    @SneakyThrows
    @Test
    void runsOnceForABuildOfSeveralModules(@TempDir Path workspace) {
        SampleBuild build = SampleBuild.supplied(workspace);
        Path module = Files.createDirectory(build.project().resolve("module"));
        String project = """
            <project xmlns="http://maven.apache.org/POM/4.0.0">
              <modelVersion>4.0.0</modelVersion>
              <groupId>sample</groupId>
              <artifactId>%s</artifactId>
              <version>1</version>
              <packaging>pom</packaging>
              %s
            </project>
            """;
        Files.writeString(
            build.project().resolve("pom.xml"), project.formatted("top", "<modules><module>module</module></modules>")
        );
        Files.writeString(module.resolve("pom.xml"), project.formatted("module", ""));
        SampleBuild.Outcome outcome = build.ran(Map.of(), SampleBuild.INIT_GOAL);
        assertEquals(0, outcome.code(), outcome.output());
        assertTrue(Files.isRegularFile(build.project().resolve(CONFIGURATION)), outcome.output());
        assertFalse(Files.exists(module.resolve(".adocent")), outcome.output());
    }

    @SneakyThrows
    @Test
    void failsTheBuildWhenTheProjectCannotBeSetUp(@TempDir Path workspace) {
        SampleBuild build = SampleBuild.supplied(workspace);
        Files.writeString(build.project().resolve(".adocent"), "a file where a directory belongs");
        SampleBuild.Outcome outcome = build.ran(Map.of(), SampleBuild.INIT_GOAL);
        assertEquals(1, outcome.code(), outcome.output());
        assertTrue(outcome.output().contains("adocent could not initialize "), outcome.output());
        assertTrue(outcome.output().contains("has to be a directory"), outcome.output());
    }
}
