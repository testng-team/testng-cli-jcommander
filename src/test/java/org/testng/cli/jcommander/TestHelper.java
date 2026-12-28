package org.testng.cli.jcommander;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** The parts of the TestNG test kit, which is not published, that the tests here need. */
final class TestHelper {

  static final String SUITE_XML_HEADER =
      """
      <?xml version="1.0" encoding="UTF-8"?>
      <!DOCTYPE suite SYSTEM "https://testng.org/testng-1.0.dtd">
      """;

  private TestHelper() {}

  /** The class path of this JVM. */
  static List<String> classPath() {
    // Surefire puts the real class path here: java.class.path can hold only its own jar.
    String path =
        System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
    return List.of(path.split(Pattern.quote(File.pathSeparator)));
  }

  /** The packaged jar and its dependencies, for an integration test. */
  static List<String> packagedJars() {
    List<String> jars = new ArrayList<>();
    jars.add(System.getProperty("bundle.jar"));
    for (String entry : classPath()) {
      if (new File(entry)
          .getName()
          .matches(
              "(testng|testng-cli|testng-yaml|jcommander|jspecify|slf4j-api|snakeyaml)-\\d.*")) {
        jars.add(entry);
      }
    }
    assertThat(jars).hasSize(8);
    return jars;
  }

  /** Runs the main class in a new JVM, with the class path of this one. */
  static ForkResult runTestNG(Class<?> main, List<String> jvmArgs, List<String> args)
      throws IOException, InterruptedException {
    return runTestNG(createRandomDirectory(), main, jvmArgs, args);
  }

  /** Same, in a given folder: a path that starts with a dash is relative to it. */
  static ForkResult runTestNG(
      Path workingDirectory, Class<?> main, List<String> jvmArgs, List<String> args)
      throws IOException, InterruptedException {
    List<String> launch = new ArrayList<>(jvmArgs);
    launch.addAll(List.of("-cp", String.join(File.pathSeparator, classPath()), main.getName()));
    return runJava(workingDirectory, launch, args);
  }

  /** Runs a new JVM. The launch arguments end with the main class. */
  static ForkResult runJava(List<String> launch, List<String> args)
      throws IOException, InterruptedException {
    return runJava(createRandomDirectory(), launch, args);
  }

  private static ForkResult runJava(Path workingDirectory, List<String> launch, List<String> args)
      throws IOException, InterruptedException {
    Path directory = createRandomDirectory();
    Path stdout = directory.resolve("stdout.txt");
    Path stderr = directory.resolve("stderr.txt");
    List<String> command = new ArrayList<>();
    command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
    command.addAll(List.of("-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8"));
    command.addAll(launch);
    command.addAll(args);
    Process process =
        new ProcessBuilder(command)
            .directory(workingDirectory.toFile())
            .redirectOutput(stdout.toFile())
            .redirectError(stderr.toFile())
            .start();
    try {
      if (!process.waitFor(1, TimeUnit.MINUTES)) {
        throw new AssertionError(
            "The forked run did not finish within a minute. stdout: "
                + Files.readString(stdout)
                + " stderr: "
                + Files.readString(stderr));
      }
      return new ForkResult(
          process.exitValue(), Files.readString(stdout), Files.readString(stderr));
    } finally {
      process.destroyForcibly().waitFor();
    }
  }

  /** Writes a suite to a temporary file and returns its absolute path. */
  static String writeSuiteToTempFile(String suiteXml) throws IOException {
    File file = Files.createTempFile("testng", ".xml").toFile();
    file.deleteOnExit();
    Files.writeString(file.toPath(), suiteXml);
    return file.getAbsolutePath();
  }

  static Path createRandomDirectory() throws IOException {
    return Files.createTempDirectory("testng-tmp-");
  }

  record ForkResult(int exitStatus, String stdout, String stderr) {}
}
