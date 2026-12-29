#!/usr/bin/env bash
set -euo pipefail

repo_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
cd "$repo_root"

version=$(sed -n 's/^version=//p' gradle.properties)
if [[ -z "$version" ]]; then
	printf 'Could not read version from gradle.properties\n' >&2
	exit 1
fi

main_jar="build/libs/dekubs-storage-${version}.jar"
sources_jar="build/libs/dekubs-storage-${version}-sources.jar"
status=0

fail() {
	printf '%s\n' "$*" >&2
	status=1
}

for jar in "$main_jar" "$sources_jar"; do
	if [[ ! -f "$jar" ]]; then
		fail "Missing build output: $jar"
	fi
done

if (( status != 0 )); then
	exit 1
fi

jar_version=$(unzip -p "$main_jar" fabric.mod.json | jq -r '.version // empty')
if [[ "$jar_version" != "$version" ]]; then
	fail "fabric.mod.json version '$jar_version' does not match gradle.properties version '$version'"
fi

if ! unzip -p "$main_jar" fabric.mod.json | jq -e '.id == "dekubs_storage"' >/dev/null; then
	fail "fabric.mod.json does not declare mod id dekubs_storage"
fi

if ! unzip -p "$main_jar" fabric.mod.json | jq -e '.entrypoints.jade | index("com.dekubs.dekubsstorage.compat.jade.StorageJadePlugin")' >/dev/null; then
	fail "fabric.mod.json does not declare the optional Jade entrypoint"
fi

if ! unzip -p "$main_jar" waila_plugins.json | jq -e '.["dekubs_storage:overlay"].entrypoints.common == "com.dekubs.dekubsstorage.compat.wthit.StorageWthitCommonPlugin" and .["dekubs_storage:overlay"].entrypoints.client == "com.dekubs.dekubsstorage.client.compat.wthit.StorageWthitClientPlugin"' >/dev/null; then
	fail "waila_plugins.json is missing the optional WTHIT plugin entrypoints"
fi

entries=$(jar tf "$main_jar")

for required in \
	com/dekubs/dekubsstorage/DekubsStorage.class \
	com/dekubs/dekubsstorage/compat/jade/StorageJadeServerDataProvider.class \
	com/dekubs/dekubsstorage/compat/jade/StorageJadePlugin.class \
	com/dekubs/dekubsstorage/client/compat/jade/StorageJadeClientProvider.class \
	com/dekubs/dekubsstorage/compat/wthit/StorageWthitCommonPlugin.class \
	com/dekubs/dekubsstorage/client/compat/wthit/StorageWthitClientPlugin.class \
	waila_plugins.json \
	assets/dekubs_storage/icon.png \
	data/dekubs_storage/recipe/storage_hub.json; do
	if ! grep -Fxq "$required" <<<"$entries"; then
		fail "Main jar is missing required entry: $required"
	fi
done

for forbidden in \
	mezz/jei/ \
	me/shedaniel/ \
	org/anti_ad/ \
	com/terraformersmc/ \
	snownee/jade/ \
	mcp/mobius/waila/ \
	lol/bai/ \
	com/dekubs/dekubsstorage/gametest/ \
	org/junit/; do
	if grep -q "^${forbidden}" <<<"$entries"; then
		fail "Main jar contains unexpected entries under ${forbidden}"
	fi
done

source_entries=$(jar tf "$sources_jar")
if ! grep -Fxq com/dekubs/dekubsstorage/DekubsStorage.java <<<"$source_entries"; then
	fail "Sources jar is missing DekubsStorage.java"
fi

if grep -q '^com/dekubs/dekubsstorage/gametest/' <<<"$source_entries"; then
	fail "Sources jar contains game test sources"
fi

if (( status != 0 )); then
	exit 1
fi

printf 'Jar verification passed for version %s\n' "$version"
