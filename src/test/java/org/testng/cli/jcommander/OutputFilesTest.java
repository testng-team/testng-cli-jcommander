package org.testng.cli.jcommander;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

/**
 * On Windows, the start of a path such as {@code C:/suites/child.xml} looks like the scheme of a
 * URI. TestNG does not read such a suite file yet (GITHUB-4069 of TestNG), so these tests do not
 * run the converter.
 */
public class OutputFilesTest {

  private Path directory;
  private OutputFiles outputs;
  private String parent;

  @BeforeClass
  public void createTheSuiteFiles() throws IOException {
    directory = TestHelper.createRandomDirectory().toRealPath();
    parent = Files.createFile(directory.resolve("parent.xml")).toString();
    String child = Files.createFile(directory.resolve("child.xml")).toString();
    outputs =
        new OutputFiles(Path.of("output"), List.of(parent, child, "memory:/suites/other.xml"));
  }

  private static String withSlashes(String path) {
    return path.replace('\\', '/');
  }

  @Test
  public void anAbsolutePathCanHaveForwardSlashes() throws IOException {
    String child = withSlashes(directory.resolve("child.xml").toString());

    assertThat(outputs.reference(parent, child)).isEqualTo("child.yaml");
  }

  /** The child is beside its parent, and not in the current folder. */
  @Test
  public void theParentCanHaveForwardSlashes() throws IOException {
    assertThat(Path.of("child.xml")).doesNotExist();
    assertThat(outputs.reference(withSlashes(parent), "child.xml")).isEqualTo("child.yaml");
  }

  /** A suite parser can read a suite that is not a file. */
  @Test
  public void aUriThatIsNotAFileIsNotResolved() throws IOException {
    assertThat(outputs.reference(parent, "memory:/suites/other.xml")).isEqualTo("other.yaml");
  }
}
