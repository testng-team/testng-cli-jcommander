package org.testng.cli.jcommander;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.lang.module.ModuleFinder;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/** Checks the manifest and the service file of the packaged jar, the one that ships. */
public class BundleManifestIT {

  private File jar;
  private Attributes attributes;

  @BeforeClass
  public void readManifest() throws IOException {
    jar = new File(System.getProperty("bundle.jar"));
    try (JarFile file = new JarFile(jar)) {
      attributes = file.getManifest().getMainAttributes();
    }
  }

  /** TestNG looks for the runner with the class loader of its own bundle. */
  @Test
  public void theJarIsAFragmentOfTheTestngBundle() {
    assertThat(attributes.getValue("Bundle-SymbolicName")).isEqualTo("org.testng.cli.jcommander");
    assertThat(attributes.getValue("Fragment-Host"))
        .isEqualTo("org.testng;bundle-version=\"[8,9)\"");
  }

  @Test
  public void onlyJCommanderIsImported() {
    assertThat(attributes.getValue("Import-Package"))
        .isEqualTo("com.beust.jcommander;version=\"3.0\"");
  }

  @Test
  public void onlyTheRunnerPackageIsExported() {
    assertThat(attributes.getValue("Export-Package"))
        .startsWith("org.testng.cli.jcommander;")
        .doesNotContain(",org.testng");
  }

  @Test
  public void theModuleDescriptorShips() {
    assertThat(attributes.getValue("Automatic-Module-Name")).isNull();
    assertThat(ModuleFinder.of(jar.toPath()).find("org.testng.cli.jcommander"))
        .hasValueSatisfying(
            module -> assertThat(module.descriptor().isAutomatic()).as("automatic").isFalse());
  }

  @Test
  public void theServiceFileShips() throws IOException {
    try (JarFile file = new JarFile(jar)) {
      assertThat(file.getEntry("META-INF/services/org.testng.ITestNGCliRunner")).isNotNull();
    }
  }
}
