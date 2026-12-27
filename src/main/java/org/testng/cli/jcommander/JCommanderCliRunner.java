package org.testng.cli.jcommander;

import com.beust.jcommander.JCommander;
import com.beust.jcommander.ParameterException;
import java.util.ArrayList;
import java.util.List;
import org.testng.TestNG;
import org.testng.TestNGException;
import org.testng.cli.AbstractCliRunner;
import org.testng.cli.CliOptions;
import org.testng.cli.CliParseException;

/**
 * The JCommander backed implementation of {@link org.testng.ITestNGCliRunner}, wired in through
 * {@code META-INF/services}.
 *
 * @since 7.13
 */
public class JCommanderCliRunner extends AbstractCliRunner {

  /**
   * Runs the command line and exits with the status of the run.
   *
   * @param args the TestNG command line arguments.
   */
  public static void main(String[] args) {
    JCommanderCliRunner runner = new JCommanderCliRunner();
    int status;
    try {
      status = runner.run(args, null).getStatus();
    } catch (TestNGException ex) {
      // This also prints the chain of causes, for example the exception of a listener comparator
      // that TestNG cannot create.
      new TestNG(false).reportRunFailure(ex);
      runner.usage();
      status = 1;
    }
    System.exit(status);
  }

  @Override
  protected CliOptions parse(String[] argv) {
    try {
      return parseStrictly(argv).toCliOptions();
    } catch (ParameterException ex) {
      throw new CliParseException(ex.getMessage(), ex);
    }
  }

  /**
   * Parses the command line, and rejects an argument before {@code --} that starts with {@code -}
   * and is not an option.
   *
   * <p>By default, JCommander takes such an argument for a suite file, the parameter without an
   * option name (<a href="https://github.com/cbeust/jcommander/issues/365">JCommander issue 365</a>).
   * When it accepts unknown options, it sets apart each argument before {@code --} that is neither
   * an option nor the value of one, suite files included. Only the arguments after {@code --} are
   * then in {@link JCommanderOptions#suiteFiles}. So JCommander itself tells them apart, after it
   * read the option values and the argument files. A strict mode in JCommander can replace this.
   */
  private static JCommanderOptions parseStrictly(String[] argv) {
    JCommanderOptions options = new JCommanderOptions();
    JCommander parser = new JCommander(options);
    parser.setAcceptUnknownOptions(true);
    parser.parse(argv);

    List<String> suiteFiles = readAsSuiteFiles(parser.getUnknownOptions());
    List<String> unknown = suiteFiles.stream().filter(name -> name.startsWith("-")).toList();
    if (!unknown.isEmpty()) {
      throw new ParameterException("Unknown options: " + String.join(", ", unknown));
    }
    suiteFiles.addAll(options.suiteFiles);
    options.suiteFiles = suiteFiles;
    return options;
  }

  /** JCommander removes spaces and quotes around a suite file, but not from what it sets apart. */
  private static List<String> readAsSuiteFiles(List<String> arguments) {
    JCommanderOptions options = new JCommanderOptions();
    JCommander parser = new JCommander(options);
    // The argument files are already read.
    parser.setExpandAtSign(false);
    List<String> argv = new ArrayList<>(arguments);
    argv.add(0, "--");
    parser.parse(argv.toArray(new String[0]));
    return new ArrayList<>(options.suiteFiles);
  }

  @Override
  public void usage() {
    new JCommander(new JCommanderOptions()).usage();
  }
}
