/** The command line of TestNG, with JCommander as the parser. */
// JCommander has no module name of its own, so the name below comes from the name of its jar.
@SuppressWarnings({"requires-automatic", "requires-transitive-automatic"})
module org.testng.cli.jcommander {
  // Transitive: the runner extends AbstractCliRunner, and returns a TestNG.
  requires transitive org.testng.cli;
  requires transitive org.testng;
  requires jcommander;
  // Optional: only Converter needs it. TestNG finds its parser as a service, so it is there at run
  // time when the module path has it.
  requires static org.testng.yaml;
  requires static org.jspecify;

  exports org.testng.cli.jcommander;

  // JCommander sets the fields of the options.
  opens org.testng.cli.jcommander to
      jcommander;

  provides org.testng.ITestNGCliRunner with
      org.testng.cli.jcommander.JCommanderCliRunner;
}
