package org.testng.cli.jcommander;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;

/** {@code testng-yaml} is optional, so each direction has to name it when it is missing. */
public class ConverterWithoutYamlTest {

  @DataProvider
  public Object[][] suites() {
    return new Object[][] {
      {"suite.xml", TestHelper.SUITE_XML_HEADER + "<suite name=\"s\"><test name=\"t\"/></suite>"},
      {"suite.yaml", "name: s\n"},
      {"suite.yml", "name: s\n"}
    };
  }

  @Test(dataProvider = "suites")
  public void theMissingArtifactIsNamed(String name, String content) throws Exception {
    Path directory = TestHelper.createRandomDirectory();
    Path suite = Files.writeString(directory.resolve(name), content);
    Path output = directory.resolve("output");
    List<String> all = TestHelper.classPath();
    String classPath =
        all.stream()
            .filter(entry -> !new File(entry).getName().matches("(testng-yaml|snakeyaml)-.*"))
            .collect(Collectors.joining(File.pathSeparator));
    assertThat(classPath.split(File.pathSeparator)).hasSize(all.size() - 2);

    TestHelper.ForkResult result =
        TestHelper.runJava(
            List.of("-cp", classPath, Converter.class.getName()),
            List.of("-d", output.toString(), suite.toString()));

    assertThat(result.exitStatus()).as(result.stderr()).isEqualTo(1);
    assertThat(result.stderr())
        .contains("Add the org.testng:testng-yaml dependency.")
        .doesNotContain("Exception in thread \"main\" java.lang.NoClassDefFoundError");
    assertThat(output).isEmptyDirectory();
  }
}
