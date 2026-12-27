#!/usr/bin/env python3
"""Refuses a release that its users could not resolve, or that has classes twice.

    release_preflight.py EFFECTIVE_POM

Reads the output of `mvnw help:effective-pom -Doutput=FILE`, and checks that:
- each TestNG dependency is a published version after 8.0.0-beta1, whose testng-cli still has the
  classes of this project,
- no other dependency is a snapshot,
- Maven Central is the only repository.
"""
import re
import sys
import xml.etree.ElementTree as ElementTree

LAST_INCOMPATIBLE = "8.0.0-beta1"
CENTRAL = ("central", "https://repo.maven.apache.org/maven2")
NAMESPACE = {"m": "http://maven.apache.org/POM/4.0.0"}
VERSION = re.compile(r"(\d+)\.(\d+)\.(\d+)(?:-(alpha|beta|rc)(\d+))?")


def version_key(version):
    """Orders versions, with a pre-release before its release. None if it is not a release version."""
    match = VERSION.fullmatch(version)
    if match is None:
        return None
    major, minor, patch, stage, number = match.groups()
    # "alpha" < "beta" < "rc" < "release"
    return int(major), int(minor), int(patch), stage or "release", int(number or 0)


def problems(project):
    found = []
    testng = 0
    for dependency in project.findall("m:dependencies/m:dependency", NAMESPACE):
        group, artifact, version = (
            dependency.findtext(f"m:{name}", "", NAMESPACE).strip()
            for name in ("groupId", "artifactId", "version")
        )
        name = f"{group}:{artifact}:{version}"
        if group == "org.testng":
            testng += 1
            key = version_key(version)
            if key is None:
                found.append(f"{name} is not a published version of TestNG")
            elif key <= version_key(LAST_INCOMPATIBLE):
                found.append(f"{name} is not compatible: use a version after {LAST_INCOMPATIBLE}")
        elif version.endswith("-SNAPSHOT"):
            found.append(f"{name} is a snapshot")
    if testng == 0:
        found.append("no TestNG dependency found")

    for path in ("m:repositories/m:repository", "m:pluginRepositories/m:pluginRepository"):
        for repository in project.findall(path, NAMESPACE):
            identity = tuple(
                repository.findtext(f"m:{name}", "", NAMESPACE).strip() for name in ("id", "url")
            )
            if identity != CENTRAL:
                found.append(f"remove the repository {identity[0]} ({identity[1]}) from pom.xml")
    return found


def main(path):
    found = problems(ElementTree.parse(path).getroot())
    for problem in found:
        print(f"::error::{problem}")
    return 1 if found else 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1]))
