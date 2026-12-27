package com.example.consumer;

import org.testng.annotations.Test;

public class ConsumerTest {
  @Test
  public void passes() {
    System.out.println("RAN IN " + getClass().getModule().getName());
  }
}
