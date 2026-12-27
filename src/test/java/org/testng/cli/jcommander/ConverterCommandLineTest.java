package org.testng.cli.jcommander;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.testng.annotations.BeforeMethod;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

/** The converter runs in its own JVM and its own folder, to see its exit status. */
public class ConverterCommandLineTest {

  private Path directory;

  @BeforeMethod
  public void createDirectory() throws Exception {
    directory = TestHelper.createRandomDirectory();
  }

  private TestHelper.ForkResult convert(String... args) throws Exception {
    return TestHelper.runTestNG(Converter.class, List.of(), List.of(args));
  }

  private String suite(String name) throws Exception {
    return Files.writeString(directory.resolve(name), "name: s\n").toString();
  }

  @DataProvider
  public Object[][] invalidCommandLines() {
    return new Object[][] {
      {List.of(), "Error: No file to convert"},
      {List.of("-d"), "Error: Expected a value after parameter -d"},
      {List.of("-o", "out", "a.yaml"), "Error: Unknown options: -o"},
      {List.of("a.yaml", "--output", "-x"), "Error: Unknown options: --output, -x"}
    };
  }

  @Test(dataProvider = "invalidCommandLines")
  public void anInvalidCommandLineExitsWithOne(List<String> args, String message) throws Exception {
    TestHelper.ForkResult result = convert(args.toArray(new String[0]));

    assertThat(result.exitStatus()).as(result.stderr()).isEqualTo(1);
    assertThat(result.stderr()).contains(message).doesNotContain("Exception");
    assertThat(result.stdout()).contains("Usage:", "file1 [file2 file3...]", "-d");
  }

  @Test
  public void nothingIsConvertedWhenAnOptionIsUnknown() throws Exception {
    Path output = directory.resolve("output");

    assertThat(convert("-d", output.toString(), suite("a.yaml"), "-o").exitStatus()).isEqualTo(1);
    assertThat(output).doesNotExist();
  }

  @Test
  public void aMissingFileAfterTwoDashesIsReportedAsMissing() throws Exception {
    TestHelper.ForkResult result = convert("-d", directory.toString(), "--", "-missing.yaml");

    assertThat(result.exitStatus()).isEqualTo(1);
    assertThat(result.stderr()).contains("-missing.yaml").doesNotContain("Unknown options");
  }

  @Test
  public void theFilesBeforeAndAfterTwoDashesAreConverted() throws Exception {
    Path output = directory.resolve("output");
    List<String> args = new ArrayList<>(List.of("-d", output.toString(), suite("a.yaml")));
    args.addAll(List.of("--", suite("b.yaml")));

    TestHelper.ForkResult result = convert(args.toArray(new String[0]));

    assertThat(result.exitStatus()).as(result.stderr()).isZero();
    assertThat(output.resolve("a.xml")).exists();
    assertThat(output.resolve("b.xml")).exists();
  }
}
