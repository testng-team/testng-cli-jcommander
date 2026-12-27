module com.example.consumer {
  requires org.testng;
  requires org.testng.cli.jcommander;

  uses org.testng.ITestNGCliRunner;

  opens com.example.consumer to
      org.testng;
}
