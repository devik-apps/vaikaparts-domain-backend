#!/usr/bin/env bash

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
readonly SCRIPT_DIR

PROJECT_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
readonly PROJECT_ROOT

readonly GENERATED_DIR="${PROJECT_ROOT}/build/generated/openapi-ts-client"
readonly PACKAGE_JSON_FILE="${GENERATED_DIR}/package.json"
readonly VERSION_OUTPUT_FILE="${PROJECT_ROOT}/build/published-ts-client-version.txt"
readonly REQUIRED_ENV_VARS=("GITHUB_ACTOR" "GITHUB_TOKEN" "GITHUB_REPOSITORY" "RELEASE_VERSION" "NPM_DIST_TAG")

readonly NPM_REGISTRY="https://npm.pkg.github.com"

readonly NPMRC_FILE="${PROJECT_ROOT}/build/.npmrc-ts-publish"

log_info() { echo "[INFO]  $*" >&2; }
log_warn() { echo "[WARN]  $*" >&2; }
log_error() { echo "[ERROR] $*" >&2; }

validate_environment() {
	log_info "Validating environment..."

	for var in "${REQUIRED_ENV_VARS[@]}"; do
		if [[ -z "${!var:-}" ]]; then
			log_error "Required environment variable '${var}' is not set."
			exit 1
		fi
	done

	if [[ ! -f "${PACKAGE_JSON_FILE}" ]]; then
		log_error "Generated package.json not found at '${PACKAGE_JSON_FILE}'."
		log_error "Run './gradlew generateTypeScriptClient' first."
		exit 1
	fi

	if ! command -v node >/dev/null 2>&1; then
		log_error "Node.js is not installed or not on PATH."
		exit 1
	fi

	if ! command -v npm >/dev/null 2>&1; then
		log_error "npm is not installed or not on PATH."
		exit 1
	fi

	log_info "Environment validation passed."
}

validate_token_format() {
	local token="${GITHUB_TOKEN}"

	if [[ ${#token} -lt 20 ]]; then
		log_error "GITHUB_TOKEN appears to be invalid (too short)."
		exit 1
	fi

	if [[ ! "${token}" =~ ^(ghp_|ghs_|github_pat_|gho_) ]]; then
		log_warn "GITHUB_TOKEN does not match a known GitHub token prefix."
		log_warn "Proceeding, but authentication may fail."
	fi
}

resolve_github_org() {
	local org="${GITHUB_REPOSITORY%%/*}"

	if [[ ! "${org}" =~ ^[a-zA-Z0-9]([a-zA-Z0-9-]{0,37}[a-zA-Z0-9])?$ ]]; then
		log_error "Derived GitHub org '${org}' from GITHUB_REPOSITORY does not match expected format."
		exit 1
	fi

	echo "${org}"
}

patch_package_json() {
	local version="${1}"
	local scope="${2}"

	log_info "Patching package.json (version: '${version}', scope: '@${scope}')..."

	PATCH_VERSION="${version}" \
		PATCH_SCOPE="${scope}" \
		PATCH_REGISTRY="${NPM_REGISTRY}/" \
		PATCH_FILE="${PACKAGE_JSON_FILE}" \
		node <<'EOF'
const fs   = require('fs');
const path = require('path');

const filePath = process.env.PATCH_FILE;
const version  = process.env.PATCH_VERSION;
const scope    = process.env.PATCH_SCOPE;
const registry = process.env.PATCH_REGISTRY;

if (!/^\d+\.\d+\.\d+(?:-beta\.\d+)?$/.test(version)) {
    process.stderr.write('[ERROR] Invalid version format: ' + version + '\n');
    process.exit(1);
}
if (!/^[a-zA-Z0-9]([a-zA-Z0-9-]{0,37}[a-zA-Z0-9])?$/.test(scope)) {
    process.stderr.write('[ERROR] Invalid scope format: ' + scope + '\n');
    process.exit(1);
}

let raw;
try {
    raw = fs.readFileSync(filePath, 'utf8');
} catch (err) {
    process.stderr.write('[ERROR] Cannot read package.json: ' + err.message + '\n');
    process.exit(1);
}

let pkg;
try {
    pkg = JSON.parse(raw);
} catch (err) {
    process.stderr.write('[ERROR] package.json is not valid JSON: ' + err.message + '\n');
    process.exit(1);
}

const baseName = pkg.name.replace(/^@[^/]+\//, '');
pkg.name          = '@' + scope + '/' + baseName;
pkg.version       = version;
pkg.publishConfig = { registry: registry };
delete pkg.repository;

fs.writeFileSync(filePath, JSON.stringify(pkg, null, 2) + '\n', { mode: 0o644 });
process.stdout.write('[INFO]  package.json patched successfully.\n');
EOF
}

configure_npm_auth() {
	log_info "Writing temporary npm credentials file..."

	local build_dir
	build_dir="$(dirname "${NPMRC_FILE}")"
	mkdir -p "${build_dir}"

	(umask 177 && touch "${NPMRC_FILE}")

	{
		printf 'registry=%s/\n' "${NPM_REGISTRY}"
		printf '//npm.pkg.github.com/:_authToken=%s\n' "${GITHUB_TOKEN}"
	} >>"${NPMRC_FILE}"

	log_info "npm credentials file written to '${NPMRC_FILE}'."
}

cleanup_npm_auth() {
	if [[ -f "${NPMRC_FILE}" ]]; then
		dd if=/dev/zero of="${NPMRC_FILE}" bs=1 count="$(wc -c <"${NPMRC_FILE}")" conv=notrunc 2>/dev/null || true
		rm -f "${NPMRC_FILE}"
		log_info "npm credentials file securely removed."
	fi
}

write_version_output() {
	local version="${1}"
	local output_dir
	output_dir="$(dirname "${VERSION_OUTPUT_FILE}")"

	mkdir -p "${output_dir}"
	echo "${version}" >"${VERSION_OUTPUT_FILE}"
	log_info "Published version written to '${VERSION_OUTPUT_FILE}'."
}

publish() {
	local version="${1}"
	local scope="${2}"
	local dist_tag="${3}"
	local output
	local exit_code=0
	local package_name

	if [[ ! "${version}" =~ ^[0-9]+\.[0-9]+\.[0-9]+(-beta\.[0-9]+)?$ ]]; then
		log_error "Invalid release version '${version}'."
		exit 1
	fi
	if [[ "${dist_tag}" != "beta" && "${dist_tag}" != "latest" ]]; then
		log_error "Unsupported npm dist-tag '${dist_tag}'."
		exit 1
	fi

	patch_package_json "${version}" "${scope}"
	package_name=$(node -p "require(process.argv[1]).name" "${PACKAGE_JSON_FILE}")
	log_info "Publishing TypeScript client to GitHub Packages (npm)..."
	log_info "Registry : ${NPM_REGISTRY}"
	log_info "Version  : ${version}"
	log_info "Dist-tag : ${dist_tag}"

	output=$(
		cd "${GENERATED_DIR}"
		npm publish --tag "${dist_tag}" --access restricted --userconfig "${NPMRC_FILE}" 2>&1
	) || exit_code=$?

	if [[ ${exit_code} -ne 0 ]]; then
		if echo "${output}" | grep -q "409\|Cannot publish over\|already exists"; then
			log_info "The package version already exists; updating its dist-tag."
			npm dist-tag add "${package_name}@${version}" "${dist_tag}" --userconfig "${NPMRC_FILE}"
		else
			log_error "Publish failed with exit code ${exit_code}."
			echo "${output}" >&2
			exit "${exit_code}"
		fi
	fi

	log_info "TypeScript client version '${version}' published with dist-tag '${dist_tag}'."
	write_version_output "${version}"
}

main() {
	trap cleanup_npm_auth EXIT

	validate_environment
	validate_token_format

	local github_org
	github_org=$(resolve_github_org)

	configure_npm_auth
	publish "${RELEASE_VERSION}" "${github_org}" "${NPM_DIST_TAG}"
}

main "$@"
