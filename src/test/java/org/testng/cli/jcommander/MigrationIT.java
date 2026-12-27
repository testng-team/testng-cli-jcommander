package org.testng.cli.jcommander;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;
import org.testng.cli.CliOptions;
import org.testng.cli.jcommander.samples.PassingSample;

/**
 * The classes of this project come from {@code testng-cli}, and 8.0.0-beta1 still has them. These
 * tests run the packaged jar next to a {@code testng-cli} without them, as a later version will be.
 */
public class MigrationIT {

  private static final String PACKAGE = "org/testng/cli/jcommander/";
  private static final String SERVICE = "META-INF/services/org.testng.ITestNGCliRunner";
  private static final String MODULE = "org.testng.cli.jcommander";

  /** The packaged jar and its dependencies, with the reduced testng-cli. */
  private final List<String> jars = new ArrayList<>();

  private Path directory;
  private Path testngCli;

  @BeforeClass
  public void removeTheCopyOfTestngCli() throws Exception {
    directory = TestHelper.createRandomDirectory();
    testngCli = Path.of(CliOptions.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    jars.add(System.getProperty("bundle.jar"));
    for (String entry : TestHelper.classPath()) {
      String name = new File(entry).getName();
      if (Path.of(entry).equals(testngCli)) {
        jars.add(withoutTheCopy(testngCli).toString());
      } else if (name.matches("(testng|testng-yaml|jcommander|jspecify|slf4j-api|snakeyaml)-\\d.*")) {
        jars.add(entry);
      }
    }
    assertThat(jars).hasSize(8);
  }

  private Path withoutTheCopy(Path jar) throws IOException {
    Path reduced = directory.resolve(jar.getFileName());
    try (JarFile source = new JarFile(jar.toFile());
        OutputStream file = Files.newOutputStream(reduced);
        JarOutputStream target = new JarOutputStream(file)) {
      for (JarEntry entry : Collections.list(source.entries())) {
        if (entry.getName().startsWith(PACKAGE) || entry.getName().equals(SERVICE)) {
          continue;
        }
        target.putNextEntry(new JarEntry(entry.getName()));
        try (InputStream content = source.getInputStream(entry)) {
          content.transferTo(target);
        }
        target.closeEntry();
      }
    }
    return reduced;
  }

  @Test
  public void theRunnerWorksOnTheClassPath() throws Exception {
    String classPath = String.join(File.pathSeparator, jars) + File.pathSeparator + testClasses();

    assertPasses(
        TestHelper.runJava(
            List.of("-cp", classPath, JCommanderCliRunner.class.getName()), runArguments()));
  }

  @Test
  public void theRunnerWorksOnTheModulePath() throws Exception {
    List<String> launch = modulePath();
    launch.addAll(List.of("-cp", testClasses(), "-m", MODULE + "/" + JCommanderCliRunner.class.getName()));

    assertPasses(TestHelper.runJava(launch, runArguments()));
  }

  /** The option that the README gives, until TestNG exports the package to this module. */
  @Test
  public void theConverterWorksOnTheModulePathWithItsOption() throws Exception {
    Path suite = Files.writeString(directory.resolve("suite.yaml"), "name: s\n");
    List<String> launch = modulePath();
    launch.addAll(
        List.of(
            "--add-exports",
            "org.testng/org.testng.xml.internal=" + MODULE,
            "-m",
            MODULE + "/" + Converter.class.getName()));

    TestHelper.ForkResult result =
        TestHelper.runJava(launch, List.of("-d", directory.toString(), suite.toString()));

    assertThat(result.exitStatus()).as(result.stderr()).isZero();
    assertThat(directory.resolve("suite.xml")).exists();
  }

  /** A release must not give its users two copies of the classes. */
  @Test(groups = "release")
  public void testngCliHasNoCopyOfTheseClasses() throws IOException {
    String name = PACKAGE + JCommanderCliRunner.class.getSimpleName() + ".class";
    List<URL> copies = Collections.list(getClass().getClassLoader().getResources(name));

    assertThat(copies).as("testng.version has to name a testng-cli without these").hasSize(1);
  }

  /** Read from the POM next to the jar in the local repository: the jar does not have it. */
  @Test(groups = "release")
  public void testngCliDoesNotDependOnJCommander() throws IOException {
    Path pom = Path.of(testngCli.toString().replaceFirst("\\.jar$", ".pom"));

    assertThat(pom).content().doesNotContain("<artifactId>jcommander</artifactId>");
  }

  private List<String> modulePath() {
    // An automatic module does not say what it requires, so the modules are named here.
    return new ArrayList<>(
        List.of(
            "-p",
            String.join(File.pathSeparator, jars),
            "--add-modules",
            "org.testng,ALL-MODULE-PATH"));
  }

  private static String testClasses() throws Exception {
    return Path.of(PassingSample.class.getProtectionDomain().getCodeSource().getLocation().toURI())
        .toString();
  }

  private static List<String> runArguments() {
    return List.of("-usedefaultlisteners", "false", "-testclass", PassingSample.class.getName());
  }

  private static void assertPasses(TestHelper.ForkResult result) {
    assertThat(result.exitStatus()).as(result.stdout() + result.stderr()).isZero();
    assertThat(result.stdout()).contains("Total tests run: 1, Passes: 1");
  }
}
