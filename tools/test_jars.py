#!/usr/bin/env python3
"""Tests the finished jars on real servers, through the server's console.

    python3 tools/test_jars.py --accept-eula                 # every jar
    python3 tools/test_jars.py --accept-eula --only neoforge # those with "neoforge" in their name
    python3 tools/test_jars.py --list

Needs the jars of all three branches: this one built with ./build-all.sh, and ../zoetrope-1.21.1 and
../zoetrope-1.20.1 (worktrees of those branches) with ./gradlew build. --accept-eula accepts the Minecraft EULA
(https://aka.ms/MinecraftEULA) for these servers. They only listen on this computer.

Every server gets the newest Create, Create Fabric or Create Fly that the jar accepts, and starts three times:
  1. with the last published version of the mod (built from its commit in releases.json), to make a world
  2. with the new jar, to check that world, to try everything out, and to build something new
  3. with the new jar again, to check that everything was saved, and to break it

Everything it downloads and builds goes in build/test-jars.
"""

import argparse
import concurrent.futures
import glob
import json
import os
import re
import shutil
import signal
import subprocess
import sys
import tarfile
import threading
import time
import tomllib
import urllib.parse
import urllib.request
import zipfile
from io import BytesIO
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
WORK = ROOT / "build" / "test-jars"
FOLDERS = {"latest": ROOT, "1.21.1": ROOT.parent / "zoetrope-1.21.1", "1.20.1": ROOT.parent / "zoetrope-1.20.1"}
AGENT = "create-zoetrope-tests"
SLOTS = 12
# How long to wait for anything. Only a broken server ever takes this long.
PATIENCE = 90
# NeoForge says this about every mod that was updated since the world was last opened, which is the point of the second start
UPDATED = re.compile(r".*The following mods have version differences that were not resolved:\n"
                     r"createzoetrope \(version [\d.]+ -> [\d.]+\)\nThings may not work well\.")
START_PATIENCE = 600


# Targets

class Target:
    def __init__(self, name, branch, loader, minecraft, java, jar, build, old_jar=None, loader_version=None):
        self.name = name
        self.branch = branch
        self.loader = loader
        self.minecraft = minecraft
        self.java = java
        # Where Gradle leaves the jar, and the task that makes it. {v} is the version of the mod.
        self.jar = jar
        self.old_jar = old_jar or jar
        self.build = build
        self.loader_version = loader_version
        self.modern = minecraft != "1.20.1"  # items have components instead of NBT


def properties(text):
    lines = (line.strip() for line in text.splitlines())
    return dict((part.strip() for part in line.split("=", 1)) for line in lines if "=" in line and not line.startswith("#"))


def targets():
    result = []
    for file in sorted((ROOT / "versions").glob("*.properties")):
        version = properties(file.read_text())
        label = version["minecraft_label"]
        name = f"create-zoetrope-fabric-{label}-{{v}}.jar"
        result.append(Target(f"fabric-{label}", "latest", "fabric", version["minecraft_version"], 25,
                             f"build/release/{name}", ["build", f"-Pmc={file.stem}"], f"build/libs/{name}"))
    result.append(Target("neoforge-1.21.1", "1.21.1", "neoforge", "1.21.1", 21,
                         "build/libs/create-zoetrope-neoforge-1.21.1-{v}.jar", ["build"]))
    forge = "forge/build/libs/create-zoetrope-forge-1.20.1-{v}.jar"
    result.append(Target("forge-1.20.1", "1.20.1", "forge", "1.20.1", 17, forge, [":forge:build"]))
    # The last NeoForge for 1.20.1 that ran Forge mods, and the only one this jar is for
    result.append(Target("neoforge-1.20.1", "1.20.1", "neoforge-legacy", "1.20.1", 17, forge, [":forge:build"],
                         loader_version="1.20.1-47.1.106"))
    result.append(Target("fabric-1.20.1", "1.20.1", "fabric", "1.20.1", 17,
                         "fabric/build/libs/create-zoetrope-fabric-1.20.1-{v}.jar", [":fabric:build"]))
    return result


def java_home(version):
    override = os.environ.get(f"JAVA{version}_HOME")
    if override:
        return Path(override)
    for path in sorted(glob.glob(f"/usr/lib/jvm/*{version}*")):
        if Path(path, "bin", "java").exists():
            return Path(path)
    raise RuntimeError(f"Java {version} is missing: install it, or set JAVA{version}_HOME")


# Downloads

download_lock = threading.Lock()


def fetch(url):
    """Reads a URL. The first of a few tries can fail on a busy network."""
    for attempt in range(4):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": AGENT}), timeout=120) as reply:
                return reply.read()
        except OSError as error:
            if attempt == 3:
                raise RuntimeError(f"could not download {url}: {error}") from error
            time.sleep(20 * (attempt + 1))


def download(url, folder, name=None):
    path = WORK / "downloads" / folder / (name or urllib.parse.unquote(url.rsplit("/", 1)[1]))
    with download_lock:
        if not path.exists():
            path.parent.mkdir(parents=True, exist_ok=True)
            part = path.with_name(path.name + ".part")
            part.write_bytes(fetch(url))
            part.rename(path)
    return path


def number(version):
    """The first dotted number in a version, as something that can be compared."""
    return tuple(int(part) for part in re.search(r"\d+(\.\d+)+", version).group().split("."))


def modrinth(project, target, accepts=lambda version: True):
    """The newest version of a mod for a target."""
    loader = "neoforge" if target.loader == "neoforge" else "fabric" if target.loader == "fabric" else "forge"
    query = urllib.parse.urlencode({"loaders": json.dumps([loader]), "game_versions": json.dumps([target.minecraft])})
    versions = json.loads(fetch(f"https://api.modrinth.com/v2/project/{project}/version?{query}"))
    for version in sorted(versions, key=lambda entry: entry["date_published"], reverse=True):
        if accepts(version["version_number"]):
            file = next((file for file in version["files"] if file["primary"]), version["files"][0])
            return download(file["url"], "mods", file["filename"])
    raise RuntimeError(f"no version of {project} for {target.name}")


def create_number(version, target):
    """The version of Create in a file's version: mc1.20.1-6.0.8, 6.0.10+mc1.21.1, 26.3-6.0.9-3 or 6.0.8.1+build.1744-mc1.20.1."""
    return number(version.replace(target.minecraft + "-", "", 1).replace("mc" + target.minecraft, ""))


def accepted_create(jar):
    """The lowest version of Create that a jar accepts, and the first one that it refuses."""
    with zipfile.ZipFile(jar) as file:
        names = file.namelist()
        if "fabric.mod.json" in names:
            wanted = json.loads(file.read("fabric.mod.json"))["depends"]["create"]
        else:
            name = "META-INF/neoforge.mods.toml" if "META-INF/neoforge.mods.toml" in names else "META-INF/mods.toml"
            dependencies = tomllib.loads(file.read(name).decode())["dependencies"]["createzoetrope"]
            wanted = next(entry["versionRange"] for entry in dependencies if entry["modId"] == "create")
    low, high = re.findall(r"\d+(?:\.\d+)+", wanted)
    return number(low), number(high)


def mods(target, jar):
    low, high = accepted_create(jar)
    accepts = lambda version: low <= create_number(version, target) < high
    if target.loader != "fabric":
        return [modrinth("create", target, accepts)]
    return [modrinth("create-fly" if target.modern else "create-fabric", target, accepts), modrinth("fabric-api", target)]


# Jars

build_lock = threading.Lock()


def mod_version(folder):
    return properties((folder / "gradle.properties").read_text())["mod_version"]


def new_jar(target):
    folder = FOLDERS[target.branch]
    jar = folder / target.jar.format(v=mod_version(folder))
    if not jar.exists():
        raise RuntimeError(f"{jar} is missing: build it first")
    return jar


def published_jar(target):
    """The jar of the last published version, built from its commit, or None if this target is newer than that."""
    releases = json.loads((ROOT / "releases.json").read_text())
    version = max((v for v, entry in releases.items() if entry["status"] == "published"), key=number)
    commit = releases[version]["commits"][target.branch]
    source = WORK / "published" / commit
    kept = WORK / "published" / "jars" / commit / target.old_jar.format(v=version).rsplit("/", 1)[1]
    with build_lock:
        if not kept.exists():
            if not source.exists():
                archive = subprocess.run(["git", "archive", commit], cwd=ROOT, check=True, capture_output=True).stdout
                tarfile.open(fileobj=BytesIO(archive)).extractall(source, filter="data")
            mc = next((option.split("=")[1] for option in target.build if option.startswith("-Pmc=")), None)
            if mc and not (source / "versions" / f"{mc}.properties").exists():
                return None
            env = dict(os.environ, JAVA_HOME=str(java_home(max(target.java, 21))))
            for attempt in range(4):
                done = subprocess.run(["./gradlew", *target.build], cwd=source, env=env, stdout=subprocess.PIPE,
                                      stderr=subprocess.STDOUT, text=True)
                if done.returncode == 0:
                    break
                time.sleep(60 if attempt < 3 else 0)
            else:
                raise RuntimeError(f"could not build {version} for {target.name}:\n{done.stdout[-3000:]}")
            kept.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy(source / target.old_jar.format(v=version), kept)
    return kept


# Servers

def install(target):
    """A folder with the server's files, and the arguments for Java that start it."""
    java = java_home(target.java) / "bin" / "java"
    if target.loader == "fabric":
        meta = "https://meta.fabricmc.net/v2/versions"
        loader = target.loader_version or next(
            entry["loader"]["version"] for entry in json.loads(fetch(f"{meta}/loader/{target.minecraft}"))
            if entry["loader"]["stable"])
        installer = next(entry["version"] for entry in json.loads(fetch(f"{meta}/installer")) if entry["stable"])
        jar = download(f"{meta}/loader/{target.minecraft}/{loader}/{installer}/server/jar", "servers",
                       f"fabric-{target.minecraft}-{loader}.jar")
        folder = WORK / "servers" / f"fabric-{target.minecraft}-{loader}"
        folder.mkdir(parents=True, exist_ok=True)
        shutil.copy(jar, folder / "server.jar")
        return folder, ["-jar", "server.jar"], f"Fabric Loader {loader}"

    if target.loader == "neoforge":
        base, prefix = "https://maven.neoforged.net/releases/net/neoforged/neoforge", "21.1."
    elif target.loader == "forge":
        base, prefix = "https://maven.minecraftforge.net/net/minecraftforge/forge", "1.20.1-47."
    else:
        base, prefix = "https://maven.neoforged.net/releases/net/neoforged/forge", "1.20.1-47."
    version = target.loader_version
    if not version:
        listed = re.findall(r"<version>([^<]+)</version>", fetch(f"{base}/maven-metadata.xml").decode())
        version = max((v for v in listed if v.startswith(prefix) and re.fullmatch(r"[\d.-]+", v)),
                      key=lambda v: [int(part) for part in re.split(r"[.-]", v)])
    installer = download(f"{base}/{version}/{base.rsplit('/', 1)[1]}-{version}-installer.jar", "servers")
    folder = WORK / "servers" / f"{target.loader}-{version}"
    if not (folder / "installed").exists():
        for attempt in range(4):
            done = subprocess.run([java, "-jar", installer, "--installServer", folder], text=True,
                                  stdout=subprocess.PIPE, stderr=subprocess.STDOUT, cwd=installer.parent)
            if done.returncode == 0:
                break
            time.sleep(60 if attempt < 3 else 0)
        else:
            raise RuntimeError(f"could not install {target.loader} {version}:\n{done.stdout[-3000:]}")
        (folder / "installed").touch()
    arguments = next(folder.glob("libraries/net/*/*forge/*/unix_args.txt"))
    return folder, [f"@{arguments.relative_to(folder)}", "nogui"], f"{target.loader} {version}"


SERVER_PROPERTIES = """\
online-mode=false
server-ip=127.0.0.1
server-port={port}
level-type=minecraft\\:flat
generate-structures=false
spawn-protection=0
spawn-monsters=false
spawn-animals=false
spawn-npcs=false
max-tick-time=-1
pause-when-empty-seconds=0
view-distance=4
simulation-distance=4
sync-chunk-writes=false
enable-command-block=true
"""


class Server:
    def __init__(self, target, installed, arguments, port, results):
        self.target = target
        self.results = results
        self.arguments = arguments
        self.folder = WORK / "runs" / target.name
        self.lines = []
        self.changed = threading.Condition()
        self.process = None
        self.count = 0
        shutil.rmtree(self.folder, ignore_errors=True)
        self.folder.mkdir(parents=True)
        # Only what the server reads and never changes is shared between runs
        for entry in installed.iterdir():
            if entry.name in ("libraries", "server.jar", ".fabric", "versions"):
                (self.folder / entry.name).symlink_to(entry)
        (self.folder / "eula.txt").write_text("eula=true\n")
        (self.folder / "server.properties").write_text(SERVER_PROPERTIES.format(port=port))

    def start(self, jars, label):
        shutil.rmtree(self.folder / "mods", ignore_errors=True)
        (self.folder / "mods").mkdir()
        for jar in jars:
            shutil.copy(jar, self.folder / "mods")
        java = java_home(self.target.java)
        self.lines = []
        self.label = label
        self.process = subprocess.Popen(
            [java / "bin" / "java", "-Xmx2G", "-XX:+UseSerialGC", *self.arguments, *(["nogui"] if "-jar" in self.arguments else [])],
            cwd=self.folder, env=dict(os.environ, JAVA_HOME=str(java)), stdin=subprocess.PIPE, stdout=subprocess.PIPE,
            stderr=subprocess.STDOUT, text=True, errors="replace", start_new_session=True)
        threading.Thread(target=self.read, args=(self.process,), daemon=True).start()
        self.wait(r"Done \(", START_PATIENCE)
        self.send("forceload add 0 0 63 63")
        self.send("scoreboard objectives add answers dummy")

    def read(self, process):
        for line in process.stdout:
            with self.changed:
                self.lines.append(line.rstrip("\n"))
                self.changed.notify_all()
        with self.changed:
            self.changed.notify_all()

    def wait(self, pattern, patience=PATIENCE, start=0):
        """The first line that matches, from a line number on."""
        regex, deadline, at = re.compile(pattern), time.monotonic() + patience, start
        with self.changed:
            while True:
                while at < len(self.lines):
                    if regex.search(self.lines[at]):
                        return self.lines[at]
                    at += 1
                if self.process.poll() is not None:
                    raise RuntimeError(f"the server stopped ({self.label}):\n" + "\n".join(self.lines[-40:]))
                if time.monotonic() > deadline:
                    raise RuntimeError(f"waited for {pattern!r} ({self.label}):\n" + "\n".join(self.lines[-15:]))
                self.changed.wait(1)

    def send(self, command):
        self.process.stdin.write(command + "\n")
        self.process.stdin.flush()

    def true(self, condition):
        """Whether an "execute" condition holds right now."""
        self.count += 1
        token = f"answer-{self.count}"
        with self.changed:
            start = len(self.lines)
        # Asked only once, or it could change between two questions, and neither would be answered
        self.send(f"execute store success score true answers if {condition}")
        self.send(f"execute if score true answers matches 1 run say {token}-yes")
        self.send(f"execute if score true answers matches 0 run say {token}-no")
        answer = self.wait(rf"{token}-(yes|no)$|<--\[HERE\]", start=start)
        if "[HERE]" in answer:
            raise RuntimeError(f"the server does not understand {condition}: {answer}")
        return answer.endswith("-yes")

    def check(self, what, *conditions, patience=PATIENCE):
        """Records whether all of the conditions come true before the time is up."""
        deadline = time.monotonic() + patience
        missing = list(conditions)
        while True:
            missing = [condition for condition in missing if not self.true(condition)]
            if not missing or time.monotonic() > deadline:
                break
            time.sleep(0.2)
        self.record(what, not missing, "; ".join(missing[:3]))

    def check_poses(self, what, path):
        """Every slot has to have its own pose. Values of 0 may be left out."""
        text = self.data(path) or ""
        found = [dict((key, int(value)) for key, value in re.findall(r'"?(\w+)"?: ?(-?\d+)', entry))
                 for entry in re.findall(r"\{([^{}]*)\}", text)]
        found = [{key: entry.get(key, 0) for key in ("height", "tilt", "turn")} for entry in found]
        self.record(what, found == poses(), text)

    def record(self, what, passed, details=""):
        self.results.append((what, passed))
        print(f"{self.target.name}: {'ok    ' if passed else 'FAILED'} {what}{'' if passed or not details else ' (' + details + ')'}",
              flush=True)

    def data(self, path):
        """What "data get" answers, or None if there is nothing there."""
        self.count += 1
        token = f"answer-{self.count}"
        with self.changed:
            start = len(self.lines)
        self.send(f"data get {path}")
        self.send(f"say {token}")
        self.wait(token, start=start)
        with self.changed:
            for line in self.lines[start:]:
                found = re.search(r"has the following (?:block|entity) data: (.*)", line)
                if found:
                    return found.group(1)
        return None

    def stop(self):
        self.send("save-all flush")
        self.send("stop")
        try:
            self.process.wait(PATIENCE)
        except subprocess.TimeoutExpired:
            self.kill()
            raise RuntimeError(f"the server did not stop ({self.label})") from None
        self.check_log()

    def kill(self):
        if self.process and self.process.poll() is None:
            os.killpg(self.process.pid, signal.SIGKILL)
            self.process.wait()

    def check_log(self):
        """No errors or warnings about the mod, be it in the line itself or in the stack trace below it."""
        bad, entry = [], []
        for line in self.lines + ["[end]"]:
            if line.startswith("["):
                text = "\n".join(entry)
                if entry and re.search(r"[/ ](WARN|ERROR|FATAL)\]", entry[0]) and "createzoetrope" in text.lower() \
                        and not UPDATED.fullmatch(text):
                    bad.append(text)
                entry = []
            entry.append(line)
        self.record(f"no errors or warnings about the mod in the log ({self.label})", not bad, "\n".join(bad)[:2000])
        logs = self.folder / "test-logs"
        logs.mkdir(exist_ok=True)
        (logs / f"{self.label.replace(' ', '-')}.log").write_text("\n".join(self.lines))


# What goes in the world: Y is the block above the grass of a flat world

Y = -60
FRAMES = ["slime_ball", "creeper_head", "apple", "stone", "stick", "diamond_sword", "feather", "oak_log", "map", "egg",
          "clock", "paper"]
FILLED = [slot for slot in range(SLOTS) if slot != 7]  # one is left empty, to see that nothing moves up


def pose(slot):
    return {"height": slot, "tilt": slot * 10, "turn": -slot * 15}


def snbt(value):
    if isinstance(value, dict):
        return "{" + ",".join(f'"{key}":{snbt(entry)}' for key, entry in value.items()) + "}"
    if isinstance(value, list):
        return "[" + ",".join(map(snbt, value)) + "]"
    return json.dumps(value)


def frame_item(target, slot):
    return f'id:"minecraft:{FRAMES[slot]}",' + ("count:1" if target.modern else "Count:1b")


def frame_items(target, slots=FILLED):
    return [f"{{Slot:{slot}b,{frame_item(target, slot)}}}" for slot in slots]


def poses():
    return [pose(slot) for slot in range(SLOTS)]


def filled_item(target):
    """A Zoetrope that was picked up with everything in it, the way the game saves it. Without the outer brackets."""
    if target.modern:
        items = ",".join(f"{{slot:{slot},item:{{{frame_item(target, slot)}}}}}" for slot in FILLED)
        return (f'id:"createzoetrope:zoetrope",count:1,components:{{"minecraft:container":[{items}],'
                f'"createzoetrope:poses":{snbt(poses())}}}')
    return (f'id:"createzoetrope:zoetrope",Count:1b,tag:{{BlockEntityTag:{{Items:[{",".join(frame_items(target))}],'
            f'Poses:{snbt(poses())}}}}}')


def zoetrope_has_frames(target, x, z):
    block = f"data block {x} {Y + 1} {z}"
    return [f"{block} {{Items:[{item}]}}" for item in frame_items(target)] + [f"{block} Items[{len(FILLED) - 1}]"]


def check_item(server, what, where, item):
    """Checks a filled Zoetrope that is an item somewhere."""
    target = server.target
    if target.modern:
        frames, stored = f'{item}.components."minecraft:container"', f'{item}.components."createzoetrope:poses"'
        # A count of 1 is left out here since 26.1, see below for others
        has = [f'data {where} {frames}[{{slot:{slot},item:{{id:"minecraft:{FRAMES[slot]}"}}}}]' for slot in FILLED]
    else:
        frames, stored = f"{item}.tag.BlockEntityTag.Items", f"{item}.tag.BlockEntityTag.Poses"
        has = [f"data {where} {frames}[{part}]" for part in frame_items(target)]
    server.check(f"{what} with every frame", *has, f"data {where} {frames}[{len(FILLED) - 1}]")
    text = server.data(f"{where} {frames}") or ""
    counts = re.findall(r'"?[cC]ount"?: ?(\d+)', text)
    server.record(f"{what} one of each", text != "" and all(count == "1" for count in counts), text)
    server.check_poses(f"{what} with every pose", f"{where} {stored}")


def build(server, x, z, filled=True, rpm=16):
    """A Zoetrope on a creative motor."""
    contents = f'{{Items:[{",".join(frame_items(server.target))}],Poses:{snbt(poses())}}}' if filled else ""
    server.send(f"setblock {x} {Y} {z} create:creative_motor[facing=up]{{ScrollValue:{rpm}}}")
    server.send(f"setblock {x} {Y + 1} {z} createzoetrope:zoetrope{contents}")


def check_footprint(server, what, x, z):
    server.check(what, f"block {x} {Y + 1} {z} createzoetrope:zoetrope", *(
        f"block {x + dx} {Y + 1} {z + dz} createzoetrope:zoetrope_edge[x={dx + 1},z={dz + 1}]"
        for dx in (-1, 0, 1) for dz in (-1, 0, 1) if dx or dz))


def make_old_world(server):
    build(server, 8, 8)
    server.send(f"setblock 8 {Y + 1} 6 createzoetrope:projection_lens[facing=north]{{ScrollValue:9}}")
    server.send(f"setblock 14 {Y} 8 minecraft:chest{{Items:[{{Slot:5b,{filled_item(server.target)}}},"
                f"{{Slot:7b,id:\"createzoetrope:projection_lens\",{'count:3' if server.target.modern else 'Count:3b'}}}]}}")
    check_footprint(server, "the last release makes a world", 8, 8)
    server.check("the last release turns on the strobe", f"block 8 {Y + 1} 8 createzoetrope:zoetrope[powered=true]")


def check_old_world(server):
    check_footprint(server, "a world from the last release keeps its Zoetrope", 8, 8)
    server.check("... with every frame", *zoetrope_has_frames(server.target, 8, 8))
    server.check_poses("... and every pose", f"block 8 {Y + 1} 8 Poses")
    server.check("... which is still turning", f"data block 8 {Y + 1} 8 {{Speed:16.0f}}")
    server.check("... its lens and the size of the picture", f"block 8 {Y + 1} 6 createzoetrope:projection_lens[facing=north,aim=ahead]",
                 f"data block 8 {Y + 1} 6 {{ScrollValue:9}}", f"block 8 {Y + 1} 8 createzoetrope:zoetrope[powered=true]")
    check_item(server, "... and a filled Zoetrope in a chest,", f"block 14 {Y} 8", "Items[{Slot:5b}]")
    server.check("... and lenses in a chest", f"data block 14 {Y} 8 Items[{{Slot:7b,id:\"createzoetrope:projection_lens\"}}]")
    # Its empty slot is the only one with room
    server.send(f"setblock 8 {Y} 8 minecraft:air")
    throw_into_funnel(server, 9, 9, "minecraft:bread")
    server.check("... which a funnel can fill once it stands still", f"data block 8 {Y + 1} 8 {{Items:[{{Slot:7b,id:\"minecraft:bread\"}}]}}",
                 *zoetrope_has_frames(server.target, 8, 8)[:-1])


def throw_into_funnel(server, x, z, item):
    """Puts a funnel on top of an edge, and drops an item in it."""
    server.send(f"setblock {x} {Y + 2} {z} create:andesite_funnel[facing=up,extracting=false]")
    count = "count:1" if server.target.modern else "Count:1b"
    server.send(f"summon minecraft:item {x}.5 {Y + 3} {z}.5 {{Item:{{id:\"{item}\",{count}}}}}")


def check_new_blocks(server):
    build(server, 24, 8)
    check_footprint(server, "a Zoetrope fills its 3x3 space", 24, 8)
    server.check("it turns at the speed of the motor", f"data block 24 {Y + 1} 8 {{Speed:16.0f}}")
    build(server, 32, 8, filled=False, rpm=-64)
    server.check("... also faster and backwards", f"data block 32 {Y + 1} 8 {{Speed:-64.0f}}")

    on, off = (f"block 24 {Y + 1} 8 createzoetrope:zoetrope[powered={state}]" for state in ("true", "false"))
    server.check("the strobe starts off", off)
    server.send(f"setblock 26 {Y + 1} 9 minecraft:redstone_block")
    server.check("redstone at the edge turns the strobe on", on)
    server.send(f"setblock 26 {Y + 1} 9 minecraft:air")
    server.check("... and off", off)
    server.send(f"setblock 24 {Y + 1} 10 createzoetrope:projection_lens[facing=south]")
    server.check("a lens at the side turns the strobe on", on)
    server.send(f"setblock 24 {Y + 1} 10 minecraft:air")
    server.check("... and off", off)

    server.send(f"setblock 26 {Y + 1} 8 createzoetrope:projection_lens[facing=east]{{ScrollValue:12}}")
    # The other Zoetrope gets one that throws its picture on the ceiling
    server.send(f"setblock 32 {Y + 1} 10 createzoetrope:projection_lens[facing=south,aim=up]{{ScrollValue:5}}")
    server.check("so does a lens that is aimed up", f"block 32 {Y + 1} 8 createzoetrope:zoetrope[powered=true]")
    server.check("... and is there before the restart", on, f"data block 26 {Y + 1} 8 {{ScrollValue:12}}")


def check_screen(server, what):
    """Three of them, joined up in a corner."""
    sides = lambda *joined: ",".join(f"{side}={'true' if side in joined else 'false'}" for side in ("north", "south", "up", "down"))
    server.check(what, *(f"block 56 {y} {z} createzoetrope:projection_screen[axis=x,{sides(*joined)}]" for y, z, joined in (
        (Y + 1, 8, ("south", "up")), (Y + 1, 9, ("north",)), (Y + 2, 8, ("down",)))))


def check_machines(server):
    """Hoppers, funnels and comparators, on a Zoetrope that stands still."""
    count = "count:{}" if server.target.modern else "Count:{}b"
    full = ('components:{"minecraft:container":[{slot:0,item:{id:"minecraft:dirt",count:1}}]}' if server.target.modern
            else 'tag:{BlockEntityTag:{Items:[{Slot:0b,id:"minecraft:dirt",Count:1b}]}}')
    package = ('components:{"create:package_contents":[{slot:0,item:{id:"minecraft:dirt",count:1}}]}' if server.target.modern
               else 'tag:{Items:{Size:9,Items:[{Slot:0,id:"minecraft:dirt",Count:1b}]}}')
    server.send(f"setblock 40 {Y + 1} 8 createzoetrope:zoetrope")
    check_footprint(server, "a Zoetrope without a motor", 40, 8)
    server.send(f"setblock 40 {Y + 2} 8 minecraft:hopper[facing=down]{{Items:[{{Slot:0b,id:\"minecraft:shulker_box\",{count.format(1)},{full}}},"
                f"{{Slot:1b,id:\"create:cardboard_package_12x12\",{count.format(1)},{package}}},"
                f"{{Slot:2b,id:\"minecraft:apple\",{count.format(14)}}}]}}")
    slots = f"data block 40 {Y + 1} 8 Items"
    server.check("a hopper fills all twelve slots", f"{slots}[{SLOTS - 1}]",
                 *(f"data block 40 {Y + 1} 8 {{Items:[{{Slot:{slot}b,id:\"minecraft:apple\",{count.format(1)}}}]}}" for slot in range(SLOTS)))
    time.sleep(2)
    server.check("... with one item each, and not with a filled shulker box or package",
                 f"data block 40 {Y + 2} 8 {{Items:[{{Slot:2b,{count.format(2)}}}]}}", f"data block 40 {Y + 2} 8 Items[{{Slot:0b}}]",
                 f"data block 40 {Y + 2} 8 Items[{{Slot:1b,id:\"create:cardboard_package_12x12\"}}]")
    server.send(f"setblock 40 {Y + 2} 8 minecraft:air")
    # A funnel waits until its last item is gone, so something has to catch them
    server.send(f"setblock 38 {Y} 9 minecraft:hopper")
    server.send(f"setblock 38 {Y + 1} 9 create:andesite_funnel[facing=west,extracting=true]")
    server.check("a funnel at the side takes them all out", f"data block 38 {Y} 9 {{Items:[{{Slot:0b,id:\"minecraft:apple\",{count.format(SLOTS)}}}]}}")
    server.record("... and leaves nothing behind", not server.true(f"{slots}[0]"))
    server.send(f"setblock 38 {Y + 1} 9 minecraft:air")
    throw_into_funnel(server, 41, 9, "minecraft:bread")
    server.check("a funnel on top puts one in", f"data block 40 {Y + 1} 8 {{Items:[{{Slot:0b,id:\"minecraft:bread\"}}]}}")

    # The third slot counting back from the south side, which is the first one
    server.send(f"setblock 42 {Y} 7 minecraft:stone")
    # The comparator first: one that a command places only looks at the lens once its frame changes
    server.send(f"setblock 42 {Y + 1} 7 minecraft:comparator[facing=south]")
    server.send(f"setblock 42 {Y + 1} 8 createzoetrope:projection_lens[facing=east]")
    server.check("a comparator reads the frame at a lens", f"data block 42 {Y + 1} 7 {{OutputSignal:10}}")

    server.send(f"setblock 26 {Y} 7 minecraft:stone")
    server.send(f"setblock 26 {Y + 1} 7 minecraft:comparator[facing=south]")
    seen, deadline = set(), time.monotonic() + PATIENCE
    while len(seen) < SLOTS and time.monotonic() < deadline:
        signal = server.data(f"block 26 {Y + 1} 7 OutputSignal")
        if signal not in (None, "0"):  # from before it was connected
            seen.add(signal)
    server.record("... and every frame that passes one that turns", seen == {str(slot + 1) for slot in range(SLOTS)}, str(seen))


def check_after_restart(server):
    check_footprint(server, "the Zoetrope is still there after a restart", 24, 8)
    server.check("... with every frame", *zoetrope_has_frames(server.target, 24, 8))
    server.check_poses("... and every pose", f"block 24 {Y + 1} 8 Poses")
    server.check("... and the size of the picture", f"data block 26 {Y + 1} 8 {{ScrollValue:12}}",
                 f"block 24 {Y + 1} 8 createzoetrope:zoetrope[powered=true]")

    server.check("... and the lens that is aimed up", f"block 32 {Y + 1} 10 createzoetrope:projection_lens[facing=south,aim=up]",
                 f"data block 32 {Y + 1} 10 {{ScrollValue:5}}")
    server.check("... and what machines put in, and the signal",
                 f"data block 40 {Y + 1} 8 {{Items:[{{Slot:0b,id:\"minecraft:bread\"}}]}}", f"data block 42 {Y + 1} 7 {{OutputSignal:10}}")

    check_screen(server, "... and a Projection Screen, all in one piece")
    server.send(f"setblock 56 {Y + 2} 8 minecraft:air destroy")
    server.check("a broken Projection Screen drops itself",
                 f"entity @e[type=item,x=56,y={Y + 2},z=8,distance=..3,nbt={{Item:{{id:\"createzoetrope:projection_screen\"}}}}]",
                 f"block 56 {Y + 1} 8 createzoetrope:projection_screen[axis=x,up=false,south=true]")

    near = f"@e[type=item,x=24,y={Y + 1},z=8,distance=..8"
    # From an edge, as its other blocks have to follow
    server.send(f"setblock 25 {Y + 1} 7 minecraft:air destroy")
    drop = '{Item:{id:"createzoetrope:zoetrope"}}'
    server.check("a broken Zoetrope leaves nothing standing", *(
        f"block {24 + dx} {Y + 1} {8 + dz} minecraft:air" for dx in (-1, 0, 1) for dz in (-1, 0, 1)))
    server.check("it drops itself", f"entity {near},nbt={drop}]")
    time.sleep(2)
    server.send("scoreboard objectives add drops dummy")
    server.send(f"execute store result score count drops if entity {near},nbt={drop}]")
    server.send(f"execute store result score all drops if entity {near}]")
    server.check("... once, and nothing else", "score count drops matches 1", "score all drops matches 1", patience=5)
    check_item(server, "...", f"entity {near},limit=1]", "Item")


# Running

def run(target, port):
    results = []
    server = None
    try:
        jar = new_jar(target)
        others = mods(target, jar)
        old = published_jar(target)
        installed, arguments, loader = install(target)
        print(f"{target.name}: {loader}, {', '.join(other.name for other in others)}", flush=True)
        server = Server(target, installed, arguments, port, results)
        if old:
            server.start([old, *others], "last release")
            make_old_world(server)
            server.stop()
        server.start([jar, *others], "new jar")
        if old:
            check_old_world(server)
        check_new_blocks(server)
        check_machines(server)
        for y, z in ((Y + 1, 8), (Y + 1, 9), (Y + 2, 8)):
            server.send(f"setblock 56 {y} {z} createzoetrope:projection_screen[axis=x]")
        check_screen(server, "Projection Screens next to each other join up")
        server.stop()
        server.start([jar, *others], "after a restart")
        check_after_restart(server)
        server.stop()
    except Exception as error:
        results.append((str(error), False))
        print(f"{target.name}: FAILED {error}", flush=True)
    finally:
        if server:
            server.kill()
    return results


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--accept-eula", action="store_true", help="accept the Minecraft EULA for these servers")
    parser.add_argument("--only", action="append", default=[], metavar="NAME", help="only the servers with this in their name")
    parser.add_argument("--jobs", type=int, default=2, help="how many servers to run at the same time (default: 2)")
    parser.add_argument("--list", action="store_true", help="show the names of the servers")
    options = parser.parse_args()

    chosen = [target for target in targets() if not options.only or any(name in target.name for name in options.only)]
    if options.list:
        print("\n".join(target.name for target in chosen))
        return
    if not chosen:
        sys.exit("No server has that name, see --list")
    if not options.accept_eula:
        sys.exit("Read https://aka.ms/MinecraftEULA, then add --accept-eula")

    with concurrent.futures.ThreadPoolExecutor(options.jobs) as pool:
        results = dict(zip((target.name for target in chosen), pool.map(run, chosen, range(25600, 25600 + len(chosen)))))
    print()
    for name, checks in results.items():
        failed = [what for what, passed in checks if not passed]
        print(f"{name}: {len(checks) - len(failed)} of {len(checks)} checks passed")
    if any(not passed for checks in results.values() for _, passed in checks):
        sys.exit("FAILED")
    print("All checks passed")


if __name__ == "__main__":
    main()
