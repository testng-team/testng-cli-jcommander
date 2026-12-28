package com.example.consumer;

import org.testng.TestNG;
import org.testng.cli.jcommander.JCommanderCliRunner;

/** Runs a command line without ending the JVM. */
public class RunFromJava {
  public static void main(String[] args) {
    TestNG testng = new JCommanderCliRunner().run(args, null);
    System.out.println(
        "STATUS "
            + testng.getStatus()
            + " FROM "
            + JCommanderCliRunner.class.getModule().getName());
  }
}
