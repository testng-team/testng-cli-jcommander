package org.testng.cli.jcommander;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.ToolProvider;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.testng.xml.SuiteFileReader;

/**
 * Runs the packaged jar on the module path, for the tests of a named module. The module is in
 * {@code src/test/resources/modules}. It is compiled against the packaged jar, then a child JVM
 * runs it with each jar as a module and nothing on the class path.
 */
public class ModulePathIT {

  private static final String MODULE = "org.testng.cli.jcommander";
  private static final String RUNNER = MODULE + "/" + JCommanderCliRunner.class.getName();
  private static final String CONVERTER = MODULE + "/" + Converter.class.getName();
  private static final String CONSUMER = "com.example.consumer";
  private static final String TEST_CLASS = CONSUMER + ".ConsumerTest";

  private Path directory;
  private String modulePath;

  @BeforeClass
  public void compileTheConsumer() throws Exception {
    directory = TestHelper.createRandomDirectory();
    String jars = String.join(File.pathSeparator, TestHelper.packagedJars());
    Path sources = Path.of(ModulePathIT.class.getResource("/modules").toURI());
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    int status =
        ToolProvider.getSystemJavaCompiler()
            .run(
                null,
                output,
                output,
                "-d",
                directory.toString(),
                "--module-path",
                jars,
                "--module-source-path",
                sources.toString(),
                "--module",
                CONSUMER);
    assertThat(status).as(output.toString(StandardCharsets.UTF_8)).isZero();
    modulePath = jars + File.pathSeparator + directory.resolve(CONSUMER);
  }

  private TestHelper.ForkResult run(String main, String... args) throws Exception {
    // Nothing requires the consumer, testng-yaml or the runner, so name them all.
    return TestHelper.runJava(
        List.of("-p", modulePath, "--add-modules", "ALL-MODULE-PATH", "-m", main), List.of(args));
  }

  private String suite(String name, String... lines) throws Exception {
    return Files.write(directory.resolve(name), List.of(lines)).toString();
  }

  @DataProvider
  public Object[][] commandLines() throws Exception {
    String xml =
        suite(
            "run.xml",
            "<!DOCTYPE suite SYSTEM \"https://testng.org/testng-1.1.dtd\">",
            "<suite name=\"s\"><test name=\"t\"><classes>",
            "  <class name=\"" + TEST_CLASS + "\"/>",
            "</classes></test></suite>");
    String yaml =
        suite(
            "run.yaml",
            "name: s",
            "tests:",
            "  - name: t",
            "    classes:",
            "      - " + TEST_CLASS);
    String arguments = suite("arguments.txt", "-verbose 1", "-testclass " + TEST_CLASS);
    return new Object[][] {
      {List.of("-testclass", TEST_CLASS)},
      {List.of(xml)},
      {List.of(yaml)},
      {List.of("@" + arguments)}
    };
  }

  @Test(dataProvider = "commandLines")
  public void theRunnerRunsTheTestsOfANamedModule(List<String> commandLine) throws Exception {
    TestHelper.ForkResult result = run(RUNNER, commandLine.toArray(new String[0]));

    assertThat(result.exitStatus()).as(result.stdout() + result.stderr()).isZero();
    assertThat(result.stdout())
        .contains("RAN IN " + CONSUMER, "Total tests run: 1, Passes: 1, Failures: 0, Skips: 0");
  }

  @Test
  public void aNamedModuleCallsTheRunner() throws Exception {
    TestHelper.ForkResult result =
        run(CONSUMER + "/" + CONSUMER + ".RunFromJava", "-testclass", TEST_CLASS);

    assertThat(result.exitStatus()).as(result.stdout() + result.stderr()).isZero();
    assertThat(result.stdout()).contains("RAN IN " + CONSUMER, "STATUS 0 FROM " + MODULE);
  }

  /** The descriptor brings testng-cli and JCommander. */
  @Test
  public void aNamedModuleNeedsNoAddModules() throws Exception {
    TestHelper.ForkResult result =
        TestHelper.runJava(
            List.of("-p", modulePath, "-m", CONSUMER + "/" + CONSUMER + ".RunFromJava"),
            List.of("-testclass", TEST_CLASS));

    assertThat(result.exitStatus()).as(result.stdout() + result.stderr()).isZero();
    assertThat(result.stdout()).contains("RAN IN " + CONSUMER, "STATUS 0 FROM " + MODULE);
  }

  /**
   * The module org.testng uses the service. This jar has the only provider, so the usage text, with
   * the program name and the options of JCommander, comes from it.
   */
  @Test
  public void testngFindsTheRunner() throws Exception {
    TestHelper.ForkResult result = run(CONSUMER + "/" + CONSUMER + ".NothingToRun");

    assertThat(result.exitStatus()).as(result.stdout() + result.stderr()).isZero();
    assertThat(result.stdout().lines().filter(line -> line.startsWith("RUNNER ")))
        .containsExactly("RUNNER " + JCommanderCliRunner.class.getName() + " IN module " + MODULE);
    assertThat(result.stdout()).contains("Usage:", "-testclass", "STATUS 8");
  }

  @Test
  public void anUnknownOptionIsRejected() throws Exception {
    TestHelper.ForkResult result = run(RUNNER, "-testclas", TEST_CLASS);

    assertThat(result.exitStatus()).isEqualTo(1);
    assertThat(result.stderr()).contains("Unknown options: -testclas");
  }

  @Test
  public void theConverterConvertsBothWays() throws Exception {
    String source = suite("convert.yaml", "name: converted");
    Path output = directory.resolve("output");

    TestHelper.ForkResult toXml = run(CONVERTER, "-d", output.toString(), source);
    assertThat(toXml.exitStatus()).as(toXml.stderr()).isZero();
    TestHelper.ForkResult toYaml =
        run(CONVERTER, "-d", output.toString(), output.resolve("convert.xml").toString());
    assertThat(toYaml.exitStatus()).as(toYaml.stderr()).isZero();

    assertThat(SuiteFileReader.read(output.resolve("convert.yaml").toString(), false).getName())
        .isEqualTo("converted");
  }
}
