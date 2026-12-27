package org.testng.cli.jcommander;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import org.testng.annotations.Test;
import org.testng.cli.CliOptions;
import org.testng.cli.jcommander.samples.PassingSample;

/** Runs the packaged jar on the class path. {@link ModulePathIT} is for the module path. */
public class PackagedJarIT {

  @Test
  public void theRunnerWorksOnTheClassPath() throws Exception {
    String testClasses =
        Path.of(PassingSample.class.getProtectionDomain().getCodeSource().getLocation().toURI())
            .toString();
    String classPath =
        String.join(File.pathSeparator, TestHelper.packagedJars())
            + File.pathSeparator
            + testClasses;

    TestHelper.ForkResult result =
        TestHelper.runJava(
            List.of("-cp", classPath, JCommanderCliRunner.class.getName()),
            List.of("-usedefaultlisteners", "false", "-testclass", PassingSample.class.getName()));

    assertThat(result.exitStatus()).as(result.stdout() + result.stderr()).isZero();
    assertThat(result.stdout()).contains("Total tests run: 1, Passes: 1");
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
