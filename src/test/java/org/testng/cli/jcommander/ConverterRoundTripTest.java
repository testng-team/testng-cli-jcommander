package org.testng.cli.jcommander;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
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
  public Object[][] mixedSuites() {
    String xmlParent =
        TestHelper.SUITE_XML_HEADER
            + "<suite name=\"parent\"><suite-files><suite-file path=\"child.yml\"/>"
            + "</suite-files></suite>";
    String xmlChild = TestHelper.SUITE_XML_HEADER + "<suite name=\"child\"/>";
    String yamlParent = "name: parent\nsuiteFiles:\n  - child.xml\n";
    return new Object[][] {
      {"parent.xml", xmlParent, "child.yml", "name: child\n", "parent.yaml", "child.xml"},
      {"parent.yaml", yamlParent, "child.xml", xmlChild, "parent.xml", "child.yaml"}
    };
  }

  @Test(dataProvider = "mixedSuites")
  public void eachSuiteIsConvertedToTheOtherFormat(
      String parent,
      String parentContent,
      String child,
      String childContent,
      String convertedParent,
      String convertedChild)
      throws Exception {
    Path directory = Files.createTempDirectory("converter");
    Path input = Files.writeString(directory.resolve(parent), parentContent);
    Files.writeString(directory.resolve(child), childContent);
    Path output = directory.resolve("output");

    Converter.main(new String[] {"-d", output.toString(), input.toString()});

    try (Stream<Path> files = Files.list(output)) {
      assertThat(files.map(file -> file.getFileName().toString()))
          .containsExactlyInAnyOrder(convertedParent, convertedChild);
    }
    for (String file : List.of(convertedParent, convertedChild)) {
      assertThat(Files.readString(output.resolve(file)).startsWith("<?xml"))
          .as(file)
          .isEqualTo(file.endsWith(".xml"));
    }
  }

  /** The converted files are in one folder, and TestNG can read them from the parent. */
  @Test
  public void aConvertedSuiteNamesTheConvertedSuiteFiles() throws Exception {
    Path directory = Files.createTempDirectory("converter");
    Path parent = directory.resolve("parent.xml");
    Files.writeString(
        parent,
        TestHelper.SUITE_XML_HEADER
            + "<suite name=\"parent\"><suite-files><suite-file path=\"children/a.xml\"/>"
            + "<suite-file path=\"./b.yml\"/></suite-files></suite>");
    Files.createDirectory(directory.resolve("children"));
    Files.writeString(
        directory.resolve("children/a.xml"),
        TestHelper.SUITE_XML_HEADER + "<suite name=\"child a\"/>");
    Files.writeString(directory.resolve("b.yml"), "name: child b\n");
    Path once = directory.resolve("once");
    Path twice = directory.resolve("twice");

    Converter.main(new String[] {"-d", once.toString(), parent.toString()});
    Converter.main(new String[] {"-d", twice.toString(), once.resolve("parent.yaml").toString()});

    assertNamesItsChildren(once.resolve("parent.yaml"), "a.yaml", "b.xml");
    assertNamesItsChildren(twice.resolve("parent.xml"), "a.xml", "b.yaml");
  }

  private static void assertNamesItsChildren(Path parent, String... files) throws Exception {
    XmlSuite suite = SuiteFileReader.read(parent.toString(), false);
    assertThat(suite.getSuiteFiles()).containsExactly(files);
    assertThat(suite.getChildSuites())
        .extracting(XmlSuite::getName)
        .containsExactly("child a", "child b");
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
            PrintCharsetAndConvert.class,
            List.of("-Dfile.encoding=ISO-8859-1"),
            List.of("-d", directory.toString(), directory.resolve(input).toString()));

    assertThat(result.exitStatus()).as(result.stderr()).isZero();
    assertThat(result.stdout()).startsWith("Default charset: ISO-8859-1");
    // It throws for bytes that are not valid UTF-8, and does not depend on a suite parser.
    assertThat(Files.readString(directory.resolve(output), StandardCharsets.UTF_8)).contains(name);
    assertThat(SuiteFileReader.read(directory.resolve(output).toString(), false).getName())
        .isEqualTo(name);
  }

  /** Shows the charset of the JVM that runs the converter. */
  public static class PrintCharsetAndConvert {
    public static void main(String[] args) throws Exception {
      System.out.println("Default charset: " + Charset.defaultCharset());
      Converter.main(args);
    }
  }
}
