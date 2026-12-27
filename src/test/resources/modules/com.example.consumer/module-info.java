module com.example.consumer {
  requires org.testng;
  requires org.testng.cli.jcommander;

  opens com.example.consumer to
      org.testng;
}
