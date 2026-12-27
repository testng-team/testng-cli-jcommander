"""Run with: python3 -m unittest discover -s .github/scripts -p '*_test.py'"""
import unittest
import xml.etree.ElementTree as ElementTree

from release_preflight import problems

CENTRAL = "<id>central</id><url>https://repo.maven.apache.org/maven2</url>"
SNAPSHOTS = "<id>s</id><url>https://central.sonatype.com/repository/maven-snapshots/</url>"


def check(testng="8.0.0", jcommander="3.0", repository="", plugin_repository=""):
    def dependency(group, artifact, version):
        return (
            f"<dependency><groupId>{group}</groupId><artifactId>{artifact}</artifactId>"
            f"<version>{version}</version></dependency>"
        )

    def repositories(name, extra):
        added = f"<{name}>{extra}</{name}>" if extra else ""
        return f"{added}<{name}>{CENTRAL}</{name}>"

    return problems(
        ElementTree.fromstring(
            '<project xmlns="http://maven.apache.org/POM/4.0.0">'
            # The place where snapshots are published is not a repository to read from.
            f"<distributionManagement><snapshotRepository>{SNAPSHOTS}</snapshotRepository>"
            "</distributionManagement><dependencies>"
            + dependency("org.testng", "testng-cli", testng)
            + dependency("org.jcommander", "jcommander", jcommander)
            + f"</dependencies><repositories>{repositories('repository', repository)}</repositories>"
            "<pluginRepositories>"
            + repositories("pluginRepository", plugin_repository)
            + "</pluginRepositories></project>"
        )
    )


class ReleasePreflightTest(unittest.TestCase):
    def test_accepts_a_published_compatible_version(self):
        for version in ("8.0.0-beta2", "8.0.0-beta10", "8.0.0-rc1", "8.0.0", "8.0.1", "10.0.0"):
            with self.subTest(version):
                self.assertEqual([], check(testng=version))

    def test_refuses_an_incompatible_version(self):
        for version in ("8.0.0-beta1", "8.0.0-alpha2", "7.13.0"):
            with self.subTest(version):
                self.assertRegex("\n".join(check(testng=version)), "is not compatible")

    def test_refuses_a_version_that_is_not_published(self):
        for version in ("8.0.0-SNAPSHOT", "8.0.0-20261227.205758-53", "[8.0,)", ""):
            with self.subTest(version):
                self.assertRegex("\n".join(check(testng=version)), "not a published version")

    def test_refuses_another_snapshot(self):
        self.assertEqual(
            ["org.jcommander:jcommander:3.1-SNAPSHOT is a snapshot"],
            check(jcommander="3.1-SNAPSHOT"),
        )

    def test_refuses_another_repository(self):
        for place in ("repository", "plugin_repository"):
            with self.subTest(place):
                self.assertRegex("\n".join(check(**{place: SNAPSHOTS})), "remove the repository s ")

    def test_refuses_a_pom_that_it_cannot_read(self):
        self.assertEqual(
            ["no TestNG dependency found"], problems(ElementTree.fromstring("<project/>"))
        )


if __name__ == "__main__":
    unittest.main()
