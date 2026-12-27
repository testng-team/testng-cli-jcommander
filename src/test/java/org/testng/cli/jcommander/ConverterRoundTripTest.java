package org.testng.cli.jcommander;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.testng.xml.SuiteFileReader;
import org.testng.xml.XmlSuite;

public class ConverterRoundTripTest {

  @Test(description = "GITHUB-3615")
  public void anXmlSuiteGoesToYamlAndBack() throws Exception {
    Path directory = Files.createTempDirectory("converter");
    Path input = directory.resolve("suite.xml");
    Files.writeString(
        input,
        "<!DOCTYPE suite SYSTEM \"https://testng.org/testng-1.0.dtd\">"
            + "<suite name=\"converted\"><test name=\"kept\"><classes>"
            + "<class name=\"example.NotOnTheClasspath\"/></classes></test></suite>");
    Path yamlDirectory = directory.resolve("yaml");
    Converter.main(new String[] {"-d", yamlDirectory.toString(), input.toString()});
    Path yaml = yamlDirectory.resolve("suite.yaml");
    assertThat(yaml).exists();

    Path xmlDirectory = directory.resolve("xml");
    Converter.main(new String[] {"-d", xmlDirectory.toString(), yaml.toString()});
    XmlSuite suite = SuiteFileReader.read(xmlDirectory.resolve("suite.xml").toString(), false);
    assertThat(suite.getName()).isEqualTo("converted");
    assertThat(suite.getTests().get(0).getName()).isEqualTo("kept");
    assertThat(suite.getTests().get(0).getXmlClasses().get(0).getName())
        .isEqualTo("example.NotOnTheClasspath");
  }

  @Test
  public void theOutputDirectoryIsCreatedWithItsParents() throws Exception {
    Path directory = Files.createTempDirectory("converter");
    Path input = directory.resolve("suite.yaml");
    Files.writeString(input, "name: converted\n");
    Path output = directory.resolve("missing").resolve("xml");

    Converter.main(new String[] {"-d", output.toString(), input.toString()});

    assertThat(output.resolve("suite.xml")).content().contains("converted");
  }

  @Test
  public void theSuiteFilesOfASuiteAreConvertedToo() throws Exception {
    Path directory = Files.createTempDirectory("converter");
    Files.writeString(
        directory.resolve("child.xml"), TestHelper.SUITE_XML_HEADER + "<suite name=\"child\"/>");
    Path parent = directory.resolve("parent.xml");
    Files.writeString(
        parent,
        TestHelper.SUITE_XML_HEADER
            + "<suite name=\"parent\"><suite-files><suite-file path=\"child.xml\"/>"
            + "</suite-files></suite>");

    Converter.main(new String[] {"-d", directory.toString(), parent.toString()});

    assertThat(directory.resolve("parent.yaml")).content().contains("name: parent");
    assertThat(directory.resolve("child.yaml")).content().contains("name: child");
  }

  @DataProvider
  public Object[][] encodings() {
    return new Object[][] {{"suite.xml", "suite.yaml"}, {"suite.yaml", "suite.xml"}};
  }

  /** The files are in UTF-8, whatever the default charset of the JVM is. */
  @Test(dataProvider = "encodings")
  public void theOutputIsInUtf8(String input, String output) throws Exception {
    String name = "caf\u00e9 \u65e5\u672c";
    Path directory = Files.createTempDirectory("converter");
    Files.writeString(
        directory.resolve(input),
        input.endsWith(".xml")
            ? TestHelper.SUITE_XML_HEADER + "<suite name=\"" + name + "\"/>"
            : "name: " + name + "\n");

    TestHelper.ForkResult result =
        TestHelper.runTestNG(
            Converter.class,
            List.of("-Dfile.encoding=ISO-8859-1"),
            List.of("-d", directory.toString(), directory.resolve(input).toString()));

    assertThat(result.exitStatus()).as(result.stderr()).isZero();
    assertThat(SuiteFileReader.read(directory.resolve(output).toString(), false).getName())
        .isEqualTo(name);
  }
}
