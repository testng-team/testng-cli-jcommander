package com.example.consumer;

import java.util.ServiceLoader;
import org.testng.ITestNGCliRunner;
import org.testng.TestNG;

/** Lists the runners, then TestNG prints the usage text of the one that it finds. */
public class NothingToRun {
  public static void main(String[] args) {
    ServiceLoader.load(ITestNGCliRunner.class).stream()
        .map(ServiceLoader.Provider::type)
        .forEach(
            type -> System.out.println("RUNNER " + type.getName() + " IN " + type.getModule()));
    TestNG testng = new TestNG();
    testng.run();
    System.out.println("STATUS " + testng.getStatus());
  }
}
