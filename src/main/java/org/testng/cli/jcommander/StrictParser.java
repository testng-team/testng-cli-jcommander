package org.testng.cli.jcommander;

import com.beust.jcommander.JCommander;
import com.beust.jcommander.Parameter;
import com.beust.jcommander.ParameterException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Parses a command line, and rejects an argument before {@code --} that starts with {@code -} and
 * is not an option.
 *
 * <p>By default, JCommander takes such an argument for a file, the parameter without an option name
 * (<a href="https://github.com/cbeust/jcommander/issues/365">JCommander issue 365</a>). When it
 * accepts unknown options, it sets apart each argument before {@code --} that is neither an option
 * nor the value of one, files included. Only the arguments after {@code --} are then in the main
 * parameter. So JCommander itself tells them apart, after it read the option values and the
 * argument files. A strict mode in JCommander can replace this class.
 */
final class StrictParser {

  private StrictParser() {}

  /**
   * Fills the options, and returns the files.
   *
   * @param options the object with the JCommander annotations. Its main parameter must not be
   *     required, because it only gets the files after {@code --}.
   * @param mainParameter reads the main parameter of the options.
   * @param argv the command line.
   * @return the files before and after {@code --}, in this order.
   * @throws ParameterException when the command line is not valid.
   */
  static List<String> parse(Object options, Supplier<List<String>> mainParameter, String[] argv) {
    JCommander parser = new JCommander(options);
    parser.setAcceptUnknownOptions(true);
    parser.parse(argv);

    List<String> files = readAsFiles(parser.getUnknownOptions());
    List<String> unknown = files.stream().filter(name -> name.startsWith("-")).toList();
    if (!unknown.isEmpty()) {
      throw new ParameterException("Unknown options: " + String.join(", ", unknown));
    }
    files.addAll(mainParameter.get());
    return files;
  }

  /** JCommander removes spaces and quotes around a file, but not from what it sets apart. */
  private static List<String> readAsFiles(List<String> arguments) {
    Files files = new Files();
    JCommander parser = new JCommander(files);
    // The argument files are already read.
    parser.setExpandAtSign(false);
    List<String> argv = new ArrayList<>(arguments);
    argv.add(0, "--");
    parser.parse(argv.toArray(new String[0]));
    return new ArrayList<>(files.names);
  }

  private static final class Files {
    @Parameter private List<String> names = new ArrayList<>();
  }
}
