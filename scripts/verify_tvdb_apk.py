#!/usr/bin/env python3
"""Fail if an APK was built without a TVDB API key. Never prints the key."""
import os
import re
import subprocess
import sys
import tempfile
import zipfile


def check_build_config(path: str) -> None:
    text = open(path, encoding="utf-8").read()
    key_match = re.search(r'TVDB_API_KEY\s*=\s*"(.*?)"\s*;', text)
    configured_match = re.search(r"TVDB_CONFIGURED\s*=\s*(true|false)\s*;", text)
    if not key_match:
        raise SystemExit("BuildConfig.java: TVDB_API_KEY field not found")
    key = key_match.group(1)
    print(f"BuildConfig.java: TVDB_API_KEY present={bool(key)} length={len(key)}")
    if not key.strip():
        raise SystemExit("BuildConfig.java: TVDB_API_KEY is empty; refusing TVDB-disabled APK")
    if configured_match:
        print(f"BuildConfig.java: TVDB_CONFIGURED={configured_match.group(1)}")
        if configured_match.group(1) != "true":
            raise SystemExit("BuildConfig.java: TVDB_CONFIGURED is not true")


def check_apk(apk_path: str) -> None:
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or ""
    candidates = [
        os.path.join(sdk, "build-tools", "35.0.0", "dexdump"),
        os.path.join(sdk, "build-tools", "34.0.0", "dexdump"),
    ]
    dexdump = next((p for p in candidates if os.path.isfile(p)), None)
    if dexdump is None:
        raise SystemExit("dexdump was not found under ANDROID_HOME/build-tools")
    with zipfile.ZipFile(apk_path) as archive:
        dex_names = sorted(
            (n for n in archive.namelist() if re.fullmatch(r"classes\d*\.dex", n)),
            key=lambda n: (len(n), n),
        )
        for name in dex_names:
            data = archive.read(name)
            if b"Lcom/delfan/tv/BuildConfig;" not in data:
                continue
            with tempfile.NamedTemporaryFile(suffix=".dex") as temp:
                temp.write(data)
                temp.flush()
                dump = subprocess.run(
                    [dexdump, "-d", temp.name],
                    capture_output=True,
                    text=True,
                    check=False,
                ).stdout
            section = re.search(
                r"Class descriptor\s+:\s+'Lcom/delfan/tv/BuildConfig;'(.*?)(?:Class descriptor\s+:|$)",
                dump,
                re.S,
            )
            if not section:
                continue
            body = section.group(1)
            key_match = re.search(
                r"name\s+:\s+'TVDB_API_KEY'.*?value\s+:\s+\"(.*?)\"", body, re.S
            )
            if not key_match:
                continue
            key = key_match.group(1)
            print(f"APK {name}: BuildConfig.TVDB_API_KEY present={bool(key)} length={len(key)}")
            if not key.strip():
                raise SystemExit("APK BuildConfig.TVDB_API_KEY is empty; TVDB is disabled")
            return
    raise SystemExit("BuildConfig class with TVDB_API_KEY was not found in APK")


def main() -> None:
    if len(sys.argv) < 2:
        raise SystemExit("usage: verify_tvdb_apk.py <apk> [BuildConfig.java]")
    apk = sys.argv[1]
    if not os.path.isfile(apk):
        raise SystemExit(f"APK not found: {apk}")
    check_apk(apk)
    if len(sys.argv) > 2:
        check_build_config(sys.argv[2])
    print("TVDB configuration verified in APK.")


if __name__ == "__main__":
    main()
