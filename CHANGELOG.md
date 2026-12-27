# Changelog

All notable changes to this project are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- The JCommander command line of TestNG, from `org.testng:testng-cli` 8.0.0-beta1:
  `JCommanderCliRunner`, `JCommanderOptions` and `Converter`. The package, the options and the exit
  codes do not change.

### Changed

- `JCommanderCliRunner` rejects an unknown option and names it. Before, it took the option for a
  suite file that does not exist. A suite file whose name starts with `-` still works if it exists
  ([#2](https://github.com/testng-team/testng-cli-jcommander/issues/2)).
