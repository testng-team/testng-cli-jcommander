module com.example.consumer {
  requires org.testng;
  // The runner extends a class of this module. An automatic module cannot require it for us.
  requires org.testng.cli;
  requires org.testng.cli.jcommander;

  uses org.testng.ITestNGCliRunner;

  opens com.example.consumer to
      org.testng;
}
