package org.testng.cli.jcommander.samples;

import org.testng.annotations.Test;

/** Not in the package of the runner, which belongs to its module on the module path. */
public class PassingSample {
  @Test
  public void passes() {}
}
