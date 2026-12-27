package org.testng.cli.jcommander;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** The parts of the TestNG test kit, which is not published, that the tests here need. */
final class TestHelper {

  static final String SUITE_XML_HEADER =
      "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
          + "<!DOCTYPE suite SYSTEM \"https://testng.org/testng-1.0.dtd\">\n";

  private TestHelper() {}

  /** Runs the main class in a new JVM, with the class path of this one. */
  static ForkResult runTestNG(Class<?> main, List<String> jvmArgs, List<String> args)
      throws IOException, InterruptedException {
    Path directory = createRandomDirectory();
    Path stdout = directory.resolve("stdout.txt");
    Path stderr = directory.resolve("stderr.txt");
    List<String> command = new ArrayList<>();
    command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
    command.addAll(jvmArgs);
    command.addAll(
        List.of(
            "-Dstdout.encoding=UTF-8",
            "-Dstderr.encoding=UTF-8",
            "-cp",
            // Surefire puts the real class path here: java.class.path can hold only its own jar.
            System.getProperty("surefire.test.class.path", System.getProperty("java.class.path")),
            main.getName()));
    command.addAll(args);
    Process process =
        new ProcessBuilder(command)
            .directory(directory.toFile())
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
