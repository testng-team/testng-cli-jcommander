package org.testng.cli.jcommander;

import com.beust.jcommander.JCommander;
import com.beust.jcommander.Parameter;
import com.beust.jcommander.ParameterException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.testng.TestNGException;
import org.testng.xml.SuiteFileReader;
import org.testng.xml.XmlSuite;
import org.testng.yaml.Yaml;

/**
 * Convert XML files to YAML and vice versa.
 *
 * <p>The converter needs {@code org.testng:testng-yaml}, which {@code testng-cli-jcommander} does
 * not bring. Add it next to {@code testng-cli-jcommander}.
 *
 * <p>Moved out of the {@code org.testng} package in 7.13, when the command line front end was
 * extracted from {@code testng-core}.
 *
 * @author cbeust
 */
public class Converter {

  // Not required for JCommander: StrictParser gets the files, and run checks that there is one.
  @Parameter(description = "file1 [file2 file3...]")
  private List<String> m_files = new ArrayList<>();

  @Parameter(names = "-d", description = "The directory where the file(s) will be created")
  private String m_outputDirectory = ".";

  /**
   * Converts the files. This is the entry point of a command line program, so it calls {@link
   * System#exit} with 1 when the command line is not valid. Start it in a process of its own: a
   * call from another program is not supported, because it can stop the JVM of that program.
   *
   * @param args the files, and the options.
   * @throws IOException when a file cannot be written.
   */
  public static void main(String[] args) throws IOException {
    int status = new Converter().run(args);
    if (status != 0) {
      System.exit(status);
    }
  }

  /** Adds a suite and its child suites, by file name. */
  private static void findAllSuites(XmlSuite suite, Map<String, XmlSuite> result) {
    // Both parsers set the name: TestNGContentHandler for XML, Yaml for YAML.
    String fileName = Objects.requireNonNull(suite.getFileName(), "a parsed suite names its file");
    result.putIfAbsent(fileName, suite);
    for (XmlSuite child : suite.getChildSuites()) {
      findAllSuites(child, result);
    }
  }

  /** Returns the exit status. */
  int run(String[] args) throws IOException {
    try {
      m_files = StrictParser.parse(this, () -> m_files, args);
      if (m_files.isEmpty()) {
        throw new ParameterException("No file to convert");
      }
      Path outputDirectory = Files.createDirectories(Path.of(m_outputDirectory));

      // Read everything first, so that nothing is written when a suite cannot be read.
      Map<String, XmlSuite> suites = new LinkedHashMap<>();
      for (String file : m_files) {
        if (!file.endsWith(".xml") && !isYaml(file)) {
          throw new TestNGException("Unknown file type:" + file);
        }
        // Without the classes that the suite names: they might not be on the class path.
        findAllSuites(SuiteFileReader.read(file, false), suites);
      }

      OutputFiles outputs = new OutputFiles(outputDirectory, suites.keySet());
      for (Map.Entry<String, XmlSuite> entry : suites.entrySet()) {
        List<String> suiteFiles = new ArrayList<>();
        for (String suiteFile : entry.getValue().getSuiteFiles()) {
          suiteFiles.add(outputs.reference(entry.getKey(), suiteFile));
        }
        entry.getValue().setSuiteFiles(suiteFiles);
      }
      for (Map.Entry<String, XmlSuite> entry : suites.entrySet()) {
        XmlSuite suite = entry.getValue();
        // A suite can name a suite file in the other format, so each one has its own direction.
        String content = isYaml(entry.getKey()) ? suite.toXml() : toYaml(suite);
        writeFile(outputs.of(entry.getKey()), content);
      }
    } catch (ParameterException ex) {
      System.err.println("Error: " + ex.getMessage());
      new JCommander(new Converter()).usage();
      return 1;
    }
    return 0;
  }

  static boolean isYaml(String file) {
    return file.endsWith(".yaml") || file.endsWith(".yml");
  }

  private static String toYaml(XmlSuite suite) {
    try {
      return Yaml.toYaml(suite).toString();
    } catch (NoClassDefFoundError e) {
      throw new TestNGException(
          "Cannot convert a suite to YAML. Add the org.testng:testng-yaml dependency.", e);
    }
  }

  private void writeFile(Path newFile, String content) throws IOException {
    Files.writeString(newFile, content);
    System.out.println("Wrote " + newFile);
  }
}
