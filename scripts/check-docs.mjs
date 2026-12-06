import { readFileSync, existsSync } from "node:fs";

const problems = [];

function read(path) {
  return readFileSync(path, "utf8");
}

const version = Object.fromEntries(
  read("version.properties")
    .split("\n")
    .filter((line) => line.includes("="))
    .map((line) => line.split("=").map((part) => part.trim()))
);

const readme = read("README.md");
const security = read("SECURITY.md");
const androidWorkflow = read(".github/workflows/android.yml");
const verifyWorkflow = ".github/workflows/verify.yml";

const docs = { "README.md": readme, "SECURITY.md": security };

for (const [file, content] of Object.entries(docs)) {
  for (const line of content.split("\n")) {
    if (line.includes("→")) continue;
    for (const match of line.matchAll(/\b(\d+\.\d+\.\d+)\b/g)) {
      if (match[1] !== version.versionName) {
        problems.push(`${file}: mentions version ${match[1]}, but version.properties says ${version.versionName}`);
      }
    }
  }
}

if (!readme.includes("version.properties")) {
  problems.push("README.md: must reference version.properties as the version source of truth");
}

const options = [...androidWorkflow.matchAll(/^\s{10}- (debug|release|both)$/gm)].map((m) => m[1]);
for (const option of new Set(options)) {
  if (!readme.includes(`\`${option}\``)) {
    problems.push(`README.md: workflow build_type option '${option}' is not documented`);
  }
}

if (!readme.includes("tag_and_release")) {
  problems.push("README.md: tag_and_release workflow input is not documented");
}

if (!readme.includes("dockhand-android-{")) {
  problems.push("README.md: release asset naming (dockhand-android-{...}-v<version>.apk) is not documented");
}

if (existsSync(verifyWorkflow) && !readme.includes("verify.yml")) {
  problems.push("README.md: standalone verify workflow is not documented");
}

for (const input of ["build_type", "tag_and_release"]) {
  if (!androidWorkflow.includes(input)) {
    problems.push(`.github/workflows/android.yml: expected input '${input}' is missing (update README if removed)`);
  }
}

if (problems.length > 0) {
  console.error("Docs are out of date:");
  for (const problem of problems) console.error(` - ${problem}`);
  process.exit(1);
}

console.log(`Docs check passed for v${version.versionName} (versionCode ${version.versionCode}).`);
