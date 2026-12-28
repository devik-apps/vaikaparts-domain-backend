import test from "node:test";
import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import {
  classify,
  compareVersions,
  parseVersion,
  prerelease,
  stable,
} from "./release-version.mjs";

test("classifies feature and fix commits according to the release policy", () => {
  assert.equal(classify("feat: add chat"), "minor");
  assert.equal(classify("fix(api): handle empty descriptions"), "patch");
});

test("classifies all conventional breaking markers as major", () => {
  assert.equal(classify("feat!: remove legacy endpoint"), "major");
  assert.equal(classify("fix(auth): change token format", "BREAKING CHANGE: tokens changed"), "major");
});

test("rejects titles outside Conventional Commits", () => {
  assert.throws(() => classify("promote preproduction"), /Conventional Commits/);
});

test("parses stable and beta versions", () => {
  assert.deepEqual(parseVersion("2.0.0"), {
    major: 2,
    minor: 0,
    patch: 0,
    beta: null,
  });
  assert.deepEqual(parseVersion("2.1.0-beta.12"), {
    major: 2,
    minor: 1,
    patch: 0,
    beta: 12,
  });
  assert.equal(parseVersion("2.1.0-rc.1"), null);
});

test("sorts beta numbers numerically and stable after prereleases", () => {
  assert.ok(compareVersions(parseVersion("2.1.0-beta.10"), parseVersion("2.1.0-beta.2")) > 0);
  assert.ok(compareVersions(parseVersion("2.1.0"), parseVersion("2.1.0-beta.99")) > 0);
});

test("assigns beta counters, preserves the highest pending bump, and promotes it", () => {
  const repo = mkdtempSync(join(tmpdir(), "vaikaparts-release-version-"));
  const originalCwd = process.cwd();
  const git = (...args) => execFileSync("git", args, { cwd: repo, encoding: "utf8" }).trim();
  const commit = (name, subject) => {
    writeFileSync(join(repo, name), subject);
    git("add", name);
    git("commit", "-m", subject);
    return git("rev-parse", "HEAD");
  };

  try {
    git("init", "-b", "main");
    git("config", "user.name", "Release test");
    git("config", "user.email", "release-test@example.invalid");
    process.chdir(repo);

    const bootstrap = commit("bootstrap.txt", "chore: bootstrap release");
    assert.equal(
      prerelease({ prefix: "v", baseline: "2.0.0", title: "chore: bootstrap release", sha: bootstrap }),
      "2.0.0-beta.1",
    );
    git("tag", "v2.0.0-beta.1", bootstrap);

    const firstFix = commit("fix.txt", "fix: correct validation");
    assert.equal(
      prerelease({ prefix: "v", baseline: "2.0.0", title: "fix: correct validation", sha: firstFix }),
      "2.0.0-beta.2",
    );
    assert.equal(stable({ prefix: "v", baseline: "2.0.0", sourceSha: firstFix }), "2.0.0");
    git("tag", "v2.0.0", firstFix);

    const feature = commit("feature.txt", "feat: add search");
    assert.equal(
      prerelease({ prefix: "v", baseline: "2.0.0", title: "feat: add search", sha: feature }),
      "2.1.0-beta.1",
    );
    git("tag", "v2.1.0-beta.1", feature);

    const followUpFix = commit("follow-up.txt", "fix: handle empty search");
    assert.equal(
      prerelease({ prefix: "v", baseline: "2.0.0", title: "fix: handle empty search", sha: followUpFix }),
      "2.1.0-beta.2",
    );
    assert.equal(stable({ prefix: "v", baseline: "2.0.0", sourceSha: followUpFix }), "2.1.0");

    const breaking = commit("breaking.txt", "feat!: remove old search contract");
    assert.equal(
      prerelease({ prefix: "v", baseline: "2.0.0", title: "feat!: remove old search contract", sha: breaking }),
      "3.0.0-beta.1",
    );
  } finally {
    process.chdir(originalCwd);
    rmSync(repo, { recursive: true, force: true });
  }
});
