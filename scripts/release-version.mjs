#!/usr/bin/env node

import { execFileSync } from "node:child_process";
import { fileURLToPath } from "node:url";

const SEMVER = /^(\d+)\.(\d+)\.(\d+)$/;
const BETA = /^(\d+)\.(\d+)\.(\d+)-beta\.(\d+)$/;

function parseVersion(value) {
  const match = BETA.exec(value) ?? SEMVER.exec(value);
  if (!match) return null;
  return {
    major: Number(match[1]),
    minor: Number(match[2]),
    patch: Number(match[3]),
    beta: match.length > 4 ? Number(match[4]) : null,
  };
}

function compareVersions(left, right) {
  for (const key of ["major", "minor", "patch"]) {
    if (left[key] !== right[key]) return left[key] - right[key];
  }
  if (left.beta === right.beta) return 0;
  if (left.beta === null) return 1;
  if (right.beta === null) return -1;
  return left.beta - right.beta;
}

function runGit(args) {
  return execFileSync("git", args, { encoding: "utf8" }).trim();
}

function tags(prefix) {
  return runGit(["tag", "--list", `${prefix}*`])
    .split("\n")
    .filter(Boolean)
    .map((tag) => ({ tag, version: parseVersion(tag.slice(prefix.length)) }))
    .filter((entry) => entry.version);
}

function latestStable(prefix) {
  return tags(prefix)
    .filter(({ version }) => version.beta === null)
    .sort((a, b) => compareVersions(b.version, a.version))[0];
}

function classify(title, body = "") {
  const match = /^([a-z][a-z0-9-]*)(?:\([^\r\n)]*\))?(!)?: .+$/i.exec(title.trim());
  if (!match) throw new Error(`PR title must follow Conventional Commits: ${title}`);
  if (match[2] || /BREAKING CHANGE:/i.test(body)) return "major";
  if (match[1].toLowerCase() === "feat") return "minor";
  return "patch";
}

function bump(base, level) {
  const { major, minor, patch } = parseVersion(base);
  if (level === "major") return `${major + 1}.0.0`;
  if (level === "minor") return `${major}.${minor + 1}.0`;
  return `${major}.${minor}.${patch + 1}`;
}

function prerelease({ prefix = "v", baseline = "2.0.0", title, body = "", sha }) {
  if (!parseVersion(baseline) || baseline.includes("-beta.")) {
    throw new Error(`Invalid stable baseline: ${baseline}`);
  }
  const stable = latestStable(prefix);
  const baselineVersion = parseVersion(baseline);
  const stableVersion = stable && parseVersion(stable.tag.slice(prefix.length));
  let candidate =
    !stableVersion || compareVersions(stableVersion, baselineVersion) < 0
      ? baseline
      : bump(stable.tag.slice(prefix.length), classify(title, body));

  if (sha) {
    const reachable = tags(prefix)
      .filter(({ version }) => version.beta !== null)
      .filter(({ tag }) => {
        try {
          runGit(["merge-base", "--is-ancestor", tag, sha]);
          return true;
        } catch {
          return false;
        }
      })
      .sort((a, b) => compareVersions(b.version, a.version));
    const latest = reachable[0];
    if (latest && compareVersions(latest.version, parseVersion(candidate)) >= 0) {
      candidate = latest.tag.slice(prefix.length).replace(/-beta\.\d+$/, "");
    }
  }

  const sameCore = tags(prefix).filter(
    ({ version }) =>
      version.beta !== null &&
      `${version.major}.${version.minor}.${version.patch}` === candidate,
  );
  const existingForSha = sha
    ? sameCore.find(({ tag }) => {
        try {
          return runGit(["rev-parse", `${tag}^{commit}`]) === runGit(["rev-parse", sha]);
        } catch {
          return false;
        }
      })
    : null;
  if (existingForSha) return existingForSha.tag.slice(prefix.length);
  const nextBeta = Math.max(0, ...sameCore.map(({ version }) => version.beta)) + 1;
  return `${candidate}-beta.${nextBeta}`;
}

function stable({ prefix = "v", sourceSha, baseline = "2.0.0" }) {
  if (!parseVersion(baseline) || baseline.includes("-beta.")) {
    throw new Error(`Invalid stable baseline: ${baseline}`);
  }
  if (!sourceSha) throw new Error("A preproduction source SHA is required for a stable release.");
  const candidates = tags(prefix)
    .filter(({ version }) => version.beta !== null)
    .filter(({ tag }) => {
      try {
        runGit(["merge-base", "--is-ancestor", tag, sourceSha]);
        return true;
      } catch {
        return false;
      }
    })
    .sort((a, b) => compareVersions(b.version, a.version));
  if (candidates.length === 0) {
    throw new Error(`No beta release tag is reachable from ${sourceSha}.`);
  }
  return candidates[0].tag.slice(prefix.length).replace(/-beta\.\d+$/, "");
}

export { classify, compareVersions, parseVersion, prerelease, stable };

if (process.argv[1] && fileURLToPath(import.meta.url) === process.argv[1]) {
  const [mode, ...args] = process.argv.slice(2);
  const options = Object.fromEntries(
    args.flatMap((argument) => {
      const match = /^--([^=]+)=(.*)$/.exec(argument);
      return match ? [[match[1], match[2]]] : [];
    }),
  );
  try {
    const result =
      mode === "beta"
        ? prerelease({
            prefix: options.prefix ?? "v",
            baseline: options.baseline ?? "2.0.0",
            title: options.title ?? "",
            body: options.body ?? "",
            sha: options.sha,
          })
        : mode === "stable"
          ? stable({
              prefix: options.prefix ?? "v",
              baseline: options.baseline ?? "2.0.0",
              sourceSha: options.source,
            })
          : (() => {
              throw new Error("Expected mode 'beta' or 'stable'.");
            })();
    process.stdout.write(`${result}\n`);
  } catch (error) {
    process.stderr.write(`${error.message}\n`);
    process.exitCode = 1;
  }
}
