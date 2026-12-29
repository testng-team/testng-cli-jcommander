# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- The JCommander command line of TestNG, from `org.testng:testng-cli` 8.0.0-beta1:
  `JCommanderCliRunner`, `JCommanderOptions` and `Converter`. The package and the options
  do not change.

### Changed

- It needs TestNG 8.0.0-beta2 or later. TestNG 8.0.0-beta1 is no longer supported: its `testng-cli` has
  a copy of these classes. `Converter` reads the suites with the public `SuiteFileReader` of TestNG, and
  needs no `--add-exports` on the module path.
- The jar is a named module, `org.testng.cli.jcommander`, with a `module-info`. The name does not change. A
  module that requires it also reads `org.testng.cli`, which TestNG makes a named module too
  ([testng#4048](https://github.com/testng-team/testng/issues/4048)).
- `JCommanderCliRunner` rejects an unknown option and names it. Before, it took the option for a
  suite file that does not exist. A suite file whose name starts with `-` has to come after `--`
  ([#2](https://github.com/testng-team/testng-cli-jcommander/issues/2)).
- `Converter` rejects an unknown option by the same rule. It exits with 1, not 0, when the command
  line is not valid, and prints the error to the standard error. It uses `System.exit`, so a program
  that calls `Converter.main` has to start it in a process of its own
  ([#6](https://github.com/testng-team/testng-cli-jcommander/issues/6)).
- `Converter` picks the output format of each suite from its own file. Before, a YAML suite that an XML
  suite names was written as YAML again.
- `Converter` writes the new names of the suite files in the suite that names them. Before, a converted
  suite named the files from before the conversion. It refuses two suite files that have the same
  output file, because all of them go into one folder. It reads every suite before it writes a file.
