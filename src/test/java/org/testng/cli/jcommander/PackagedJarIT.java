package org.testng.cli.jcommander;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.testng.cli.CliOptions;
import org.testng.cli.jcommander.samples.PassingSample;
import org.testng.xml.SuiteFileReader;

/** Runs the packaged jar on the class path. {@link ModulePathIT} is for the module path. */
public class PackagedJarIT {

  private static final String SAMPLE = PassingSample.class.getName();

  private Path directory;

  @BeforeClass
  public void createWorkDirectory() throws IOException {
    directory = TestHelper.createRandomDirectory();
  }

  @DataProvider
  public Object[][] commandLines() throws IOException {
    String xml =
        write(
            "run.xml",
            "<suite name=\"s\"><test name=\"t\"><classes><class name=\"" + SAMPLE + "\"/>",
            "</classes></test></suite>");
    String yaml =
        write("run.yaml", "name: s", "tests:", "  - name: t", "    classes:", "      - " + SAMPLE);
    String arguments = write("command.txt", "# a comment", "-verbose 1", "-testclass " + SAMPLE);
    return new Object[][] {
      {List.of("-usedefaultlisteners", "false", "-testclass", SAMPLE)},
      {List.of(xml)},
      {List.of(yaml)},
      {List.of("@" + arguments)}
    };
  }

  @Test(dataProvider = "commandLines")
  public void theRunnerWorksOnTheClassPath(List<String> commandLine) throws Exception {
    TestHelper.ForkResult result = run(JCommanderCliRunner.class, commandLine);

    assertThat(result.exitStatus()).as(result.stdout() + result.stderr()).isZero();
    assertThat(result.stdout()).contains("Total tests run: 1, Passes: 1");
  }

  @Test
  public void anUnknownOptionIsRejected() throws Exception {
    TestHelper.ForkResult result = run(JCommanderCliRunner.class, List.of("-testclas", SAMPLE));

    assertThat(result.exitStatus()).isEqualTo(1);
    assertThat(result.stderr()).contains("Unknown options: -testclas");
  }

  /** The class does not exist: the converter reads a suite without its classes. */
  @Test
  public void theConverterConvertsBothWays() throws Exception {
    String source =
        write(
            "convert.xml",
            "<suite name=\"converted\" thread-count=\"7\">",
            "  <parameter name=\"browser\" value=\"off\"/>",
            "  <test name=\"t\"><classes><class name=\"not.Found\"><methods>",
            "    <include name=\"kept\"/>",
            "  </methods></class></classes></test>",
            "</suite>");
    Path yaml = directory.resolve("yaml");
    Path xml = directory.resolve("xml");

    convert(yaml, source);
    convert(xml, yaml.resolve("convert.yaml").toString());

    assertThat(SuiteFileReader.read(xml.resolve("convert.xml").toString(), false).toXml())
        .isEqualTo(SuiteFileReader.read(source, false).toXml())
        .contains("not.Found", "kept", "off");
  }

  private void convert(Path output, String suite) throws Exception {
    TestHelper.ForkResult result = run(Converter.class, List.of("-d", output.toString(), suite));
    assertThat(result.exitStatus()).as(result.stderr()).isZero();
  }

  private static TestHelper.ForkResult run(Class<?> main, List<String> args) throws Exception {
    String testClasses =
        Path.of(PassingSample.class.getProtectionDomain().getCodeSource().getLocation().toURI())
            .toString();
    String classPath =
        String.join(File.pathSeparator, TestHelper.packagedJars())
            + File.pathSeparator
            + testClasses;
    return TestHelper.runJava(List.of("-cp", classPath, main.getName()), args);
  }

  private String write(String name, String... lines) throws IOException {
    return Files.write(directory.resolve(name), List.of(lines)).toString();
  }

  /** testng-cli 8.0.0-beta1 still has them, and a user must not get two copies. */
  @Test
  public void testngCliHasNoCopyOfTheseClasses() throws IOException {
    String name = JCommanderCliRunner.class.getName().replace('.', '/') + ".class";
    List<URL> copies = Collections.list(getClass().getClassLoader().getResources(name));

    assertThat(copies).as("testng.version has to name a testng-cli without these").hasSize(1);
  }

  /** Read from the POM next to the jar in the local repository: the jar does not have it. */
  @Test
  public void testngCliDoesNotDependOnJCommander() throws Exception {
    Path jar =
        Path.of(CliOptions.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    Path pom = Path.of(jar.toString().replaceFirst("\\.jar$", ".pom"));

    assertThat(pom).content().doesNotContain("<artifactId>jcommander</artifactId>");
  }
}
