package org.testng.cli.jcommander;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.framework.BundleException;
import org.osgi.framework.Constants;
import org.osgi.framework.launch.Framework;
import org.osgi.framework.launch.FrameworkFactory;
import org.testng.annotations.AfterClass;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.testng.cli.jcommander.samples.PassingSample;

/**
 * Runs the packaged jar in an OSGi framework, as a fragment of the TestNG bundle. The types of the
 * bundle are not those of this test, so the test calls them by reflection.
 */
public class OsgiIT {

  private static final String SAMPLE = PassingSample.class.getName();

  private Path directory;
  private Framework framework;
  private Bundle testng;

  @BeforeClass
  public void startTestng() throws Exception {
    directory = TestHelper.createRandomDirectory();
    framework =
        ServiceLoader.load(FrameworkFactory.class)
            .findFirst()
            .orElseThrow()
            .newFramework(
                Map.of(
                    Constants.FRAMEWORK_STORAGE,
                    directory.resolve("storage").toString(),
                    // The bundle of slf4j-api needs a service loader mediator: use the class path.
                    Constants.FRAMEWORK_SYSTEMPACKAGES_EXTRA,
                    "org.slf4j;version=\"2.0.0\"",
                    // Otherwise, Felix gives a bundle the TestNG classes that run this test.
                    "felix.bootdelegation.implicit",
                    "false"));
    framework.start();
    BundleContext context = framework.getBundleContext();
    for (String jar : TestHelper.packagedJars()) {
      if (!Path.of(jar).getFileName().toString().startsWith("slf4j-api")) {
        context.installBundle(Path.of(jar).toUri().toString());
      }
    }
    context.installBundle(consumerBundle().toUri().toString());
    testng = bundle("org.testng");
    testng.start();
  }

  @AfterClass(alwaysRun = true)
  public void stopFramework() throws BundleException, InterruptedException {
    if (framework != null) {
      framework.stop();
      framework.waitForStop(TimeUnit.SECONDS.toMillis(30));
    }
  }

  @Test
  public void theFragmentIsAttached() {
    assertThat(bundle("org.testng.cli.jcommander").getState()).isEqualTo(Bundle.RESOLVED);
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
    String arguments = write("command.txt", "-verbose 1", "-testclass " + SAMPLE);
    return new Object[][] {
      {List.of("-testclass", SAMPLE)}, {List.of(xml)}, {List.of(yaml)}, {List.of("@" + arguments)}
    };
  }

  /** The status is 8 when no test runs, so 0 also shows that the sample ran. */
  @Test(dataProvider = "commandLines")
  public void testngFindsTheRunnerAndRunsTheTests(List<String> commandLine) throws Exception {
    Class<?> spi = testng.loadClass("org.testng.ITestNGCliRunner");
    List<?> runners =
        ServiceLoader.load(spi, spi.getClassLoader()).stream()
            .map(ServiceLoader.Provider::get)
            .toList();
    assertThat(runners)
        .extracting(runner -> runner.getClass().getName())
        .containsExactly(JCommanderCliRunner.class.getName());

    String[] arguments = commandLine.toArray(new String[0]);
    Object run =
        inTheBundle(() ->
            spi.getMethod("run", String[].class, testng.loadClass("org.testng.ITestListener"))
                .invoke(runners.get(0), arguments, null));

    assertThat(run.getClass().getMethod("getStatus").invoke(run)).isEqualTo(0);
  }

  @Test
  public void theConverterWritesYaml() throws Exception {
    String xml = write("convert.xml", "<suite name=\"converted\"><test name=\"t\"/></suite>");
    Path output = directory.resolve("converted");
    String[] arguments = {"-d", output.toString(), xml};

    inTheBundle(() ->
        testng
            .loadClass(Converter.class.getName())
            .getMethod("main", String[].class)
            .invoke(null, (Object) arguments));

    assertThat(output.resolve("convert.yaml")).content().contains("name: converted");
  }

  /** TestNG tries the context class loader first, and that of this test has another TestNG. */
  private Object inTheBundle(Callable<Object> action) throws Exception {
    Thread thread = Thread.currentThread();
    ClassLoader before = thread.getContextClassLoader();
    thread.setContextClassLoader(testng.loadClass("org.testng.ITestNGCliRunner").getClassLoader());
    try {
      return action.call();
    } finally {
      thread.setContextClassLoader(before);
    }
  }

  private Bundle bundle(String symbolicName) {
    return List.of(framework.getBundleContext().getBundles()).stream()
        .filter(bundle -> symbolicName.equals(bundle.getSymbolicName()))
        .findFirst()
        .orElseThrow();
  }

  /** A bundle with the tests of a user. It imports TestNG, and exports its tests to it. */
  private Path consumerBundle() throws IOException {
    Manifest manifest = new Manifest();
    Attributes attributes = manifest.getMainAttributes();
    attributes.put(Attributes.Name.MANIFEST_VERSION, "1.0");
    attributes.putValue(Constants.BUNDLE_MANIFESTVERSION, "2");
    attributes.putValue(Constants.BUNDLE_SYMBOLICNAME, "consumer");
    attributes.putValue(Constants.IMPORT_PACKAGE, "org.testng.annotations");
    attributes.putValue(Constants.EXPORT_PACKAGE, PassingSample.class.getPackageName());
    Path jar = directory.resolve("consumer.jar");
    String entry = SAMPLE.replace('.', '/') + ".class";
    try (OutputStream file = Files.newOutputStream(jar);
        JarOutputStream output = new JarOutputStream(file, manifest);
        InputStream sample = PassingSample.class.getResourceAsStream("/" + entry)) {
      output.putNextEntry(new ZipEntry(entry));
      sample.transferTo(output);
    }
    return jar;
  }

  private String write(String name, String... lines) throws IOException {
    return Files.write(directory.resolve(name), List.of(lines)).toString();
  }
}
