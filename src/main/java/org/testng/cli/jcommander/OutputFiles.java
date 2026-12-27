package org.testng.cli.jcommander;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.testng.TestNGException;

/** The file that the converter writes for each suite file. All of them are in one folder. */
final class OutputFiles {

  /** By the path that TestNG gives to the suite file: a real path, or a URI that is not a file. */
  private final Map<String, Path> outputs = new HashMap<>();

  /**
   * @param directory the output directory.
   * @param sources the file name of each suite.
   * @throws TestNGException when two suite files have the same output file.
   */
  OutputFiles(Path directory, Collection<String> sources) {
    Map<Path, String> sourceOf = new HashMap<>();
    for (String source : sources) {
      Path output = directory.resolve(outputName(source));
      String other = sourceOf.putIfAbsent(output, source);
      if (other != null) {
        throw new TestNGException(
            "Cannot convert both "
                + other
                + " and "
                + source
                + ": their output file would be "
                + output
                + ". Rename one of them.");
      }
      outputs.put(source, output);
    }
  }

  /** Returns the output file of a suite file. */
  Path of(String source) {
    Path output = outputs.get(source);
    if (output == null) {
      throw new TestNGException("The suite file " + source + " is not converted");
    }
    return output;
  }

  /**
   * Returns the name that a converted suite gives to one of its suite files.
   *
   * @param parent the file name of the suite.
   * @param reference what the suite calls the suite file. It can be a symbolic link.
   */
  String reference(String parent, String reference) throws IOException {
    return of(resolve(parent, reference)).getFileName().toString();
  }

  /** Finds a suite file as TestNG does: beside its parent, then from the current folder. */
  private static String resolve(String parent, String reference) throws IOException {
    if (!isFile(reference)) {
      return reference;
    }
    Path path = toPath(reference);
    if (isFile(parent)) {
      Path besideParent = Path.of(parent).resolveSibling(path);
      if (Files.exists(besideParent)) {
        return besideParent.toRealPath().toString();
      }
    }
    return path.toRealPath().toString();
  }

  private static boolean isFile(String file) {
    try {
      String scheme = URI.create(file).getScheme();
      return scheme == null || scheme.equalsIgnoreCase("file");
    } catch (IllegalArgumentException e) {
      // A path, for example with a space.
      return true;
    }
  }

  private static Path toPath(String file) {
    URI uri;
    try {
      uri = URI.create(file);
    } catch (IllegalArgumentException e) {
      return Path.of(file);
    }
    if (uri.getScheme() == null) {
      return Path.of(file);
    }
    return uri.isOpaque() ? Path.of(uri.getSchemeSpecificPart()) : Path.of(uri);
  }

  private static String outputName(String source) {
    // A URI has "/" on Windows too.
    int separator = Math.max(source.lastIndexOf('/'), source.lastIndexOf(File.separatorChar));
    String name = source.substring(separator + 1);
    int dot = name.lastIndexOf('.');
    String baseName = dot < 0 ? name : name.substring(0, dot);
    return baseName + (Converter.isYaml(source) ? ".xml" : ".yaml");
  }
}
