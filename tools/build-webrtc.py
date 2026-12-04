"""Build the standalone WebRTC AudioProcessing backend for the module's two Android ABIs."""

import hashlib
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tarfile
import tempfile

VERSION = "2.1"
DIST = f"webrtc-audio-processing-{VERSION}"
ARCHIVE_HASH = "ae9302824b2038d394f10213cab05312c564a038434269f11dbf68f511f9f9fe"
ARCHIVE_URL = f"https://gstreamer.freedesktop.org/src/mirror/webrtc-audio-processing/{DIST}.tar.xz"
ABIS = {
    "arm64-v8a": ("aarch64", "aarch64-linux-android"),
    "x86_64": ("x86_64", "x86_64-linux-android"),
}


def run(*command):
    subprocess.run([str(part) for part in command], check=True)


def prepare_sources(cache, addon):
    source = cache / DIST
    if not source.exists():
        with tempfile.TemporaryDirectory(dir=cache) as temp:
            archive = Path(temp) / f"{DIST}.tar.xz"
            run("curl", "-fLsS", "--retry", "2", ARCHIVE_URL, "-o", archive)
            if hashlib.sha256(archive.read_bytes()).hexdigest() != ARCHIVE_HASH:
                raise RuntimeError("WebRTC source archive checksum mismatch")
            with tarfile.open(archive) as tar:
                tar.extractall(temp, filter="data")
            shutil.move(Path(temp) / DIST, source)

    shutil.copytree(addon, source / "tsm-addon", dirs_exist_ok=True)
    meson_build = source / "meson.build"
    addon_target = "subdir('tsm-addon')"
    if addon_target not in meson_build.read_text():
        with meson_build.open("a", encoding="utf-8") as stream:
            stream.write(f"\n{addon_target}\n")
    return source


def configure(cache, source, bin_dir, abi, family, triple):
    cross = cache / f"{abi}.ini"
    suffix = ".exe" if os.name == "nt" else ""
    cross.write_text(f"""[binaries]
c = ['{(bin_dir / ('clang' + suffix)).as_posix()}', '--target={triple}24']
cpp = ['{(bin_dir / ('clang++' + suffix)).as_posix()}', '--target={triple}24']
ar = '{(bin_dir / ('llvm-ar' + suffix)).as_posix()}'
strip = '{(bin_dir / ('llvm-strip' + suffix)).as_posix()}'

[host_machine]
system = 'android'
cpu_family = '{family}'
cpu = '{family}'
endian = 'little'

[properties]
needs_exe_wrapper = true

[built-in options]
cpp_link_args = ['-static-libstdc++']
""")
    run("meson", "setup", cache / abi, source, "--cross-file", cross,
        "--buildtype=release", "--default-library=static", "-Dgnustl=disabled")


def main():
    ndk, cache, output, addon = [Path(arg).resolve() for arg in sys.argv[1:]]
    cache.mkdir(parents=True, exist_ok=True)
    source = prepare_sources(cache, addon)
    toolchains = ndk / "toolchains" / "llvm" / "prebuilt"
    bin_dir = next(path / "bin" for path in toolchains.iterdir() if (path / "bin").is_dir())
    target = Path("tsm-addon/libteamspeakmodern_webrtc.so")
    for abi, (family, triple) in ABIS.items():
        build = cache / abi
        if not (build / "build.ninja").exists():
            configure(cache, source, bin_dir, abi, family, triple)
        run("ninja", "-C", build, "-j", min(8, os.cpu_count() or 1), target)
        destination = output / abi / target.name
        destination.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(build / target, destination)


if __name__ == "__main__":
    main()
