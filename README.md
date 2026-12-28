# TestNG CLI for JCommander

The command line of [TestNG](https://testng.org), with [JCommander](https://jcommander.org) as the
parser. It is published as `org.testng:testng-cli-jcommander`.

## Why a separate project

The tests of JCommander run on TestNG, and the command line of TestNG uses JCommander. With both in
the same release, each project would have to wait for the other
([cbeust/jcommander#651](https://github.com/cbeust/jcommander/pull/651)). Here, the integration has
its own releases:

| Artifact | Content | Depends on |
| --- | --- | --- |
| `org.testng:testng` | TestNG | no command line parser |
| `org.testng:testng-cli` | the options and how they configure TestNG, for any parser | `testng` |
| `org.testng:testng-cli-jcommander` | the runner and its options for JCommander | `testng-cli`, `jcommander` |

`testng-cli` 8.0.0-beta1 still contains the classes of this project and depends on JCommander, so this
project needs a later version of TestNG. Until one is published, it builds with the snapshot of
TestNG 8.0.0, and the `Release` workflow refuses a snapshot or 8.0.0-beta1.

## Usage

It needs Java 21 and TestNG 8, after 8.0.0-beta1. No version is published yet.

```xml
<dependency>
    <groupId>org.testng</groupId>
    <artifactId>testng-cli-jcommander</artifactId>
    <version>1.0.0-SNAPSHOT</version>
</dependency>
```

Run a suite:

```shell
java -cp <class path> org.testng.cli.jcommander.JCommanderCliRunner testng.xml
```

An argument that starts with `-` and is not an option is refused. Everything after `--` is a suite
file, so a suite file whose name starts with `-` goes there: `-verbose 2 -- -suite.xml`.

Or from Java, without ending the JVM:

```java
int status = new JCommanderCliRunner().run(new String[] {"testng.xml"}, null).getStatus();
```

Convert a suite from XML to YAML, or back. Both directions also need `org.testng:testng-yaml`:

```shell
java -cp <class path> org.testng.cli.jcommander.Converter -d output testng.xml
```

It also converts the suites that `<suite-files>` names. All the converted files go into the output
directory, without their folders, so two suite files with the same name are refused.

It reads `-` and `--` as the runner does, and exits with 1 when the command line is not valid.
Start `Converter` in a process of its own, for example with `JavaExec` in Gradle. A call to its `main`
method from another program is not supported: `System.exit` would stop that program too.

A project that runs its tests with Maven Surefire or Gradle does not need this artifact.

## OSGi and the module path

The jar is a fragment of the TestNG bundle, so TestNG finds the runner without a service loader
mediator.

On the module path, it is the module `org.testng.cli.jcommander`. A module that requires it also reads
`org.testng` and `org.testng.cli`. JCommander does not name its module, so the descriptor requires
`jcommander`, the name that Java makes from `jcommander-3.0.jar`: do not rename this jar.

## Build

```shell
./mvnw clean verify                    # with the TestNG version of pom.xml
./mvnw -Ptestng-snapshot clean verify  # with the last snapshot of TestNG
./mvnw spotless:apply                  # formats the code
```

The build uses the same tools as TestNG, and fails when one of them reports a problem:

- [google-java-format](https://github.com/google/google-java-format), through Spotless, checks the
  format in `verify`.
- [Error Prone](https://errorprone.info) and [NullAway](https://github.com/uber/NullAway) check the code
  when it is compiled. A warning also fails the build.

## Release

Run the `Release` workflow from `main`. It needs the secrets `NEXUS_USERNAME`, `NEXUS_PASSWORD`,
`GPG_PRIVATE_KEY`, `GPG_PASSPHRASE` and `RELEASE_DEPLOY_KEY`. The last one is a deploy key with write
access, which the rules of `main` let push. Each push to `main` publishes a snapshot, with the first
four secrets.

If a release stops after it pushed its tag, run the workflow again with `resumeTag`, from the branch of
that release. It does only what is missing.
