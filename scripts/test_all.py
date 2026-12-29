#!/usr/bin/env python3
"""Runs everything: the build with its unit tests, then every in-game test, several games at a time.
What fails while the computer is busy runs once more on its own, which tells a real failure from a slow machine.
Works on Windows, macOS and Linux and needs only Python 3.9 and a JDK. Logs go to build/test-all.

    python3 scripts/test_all.py                      everything, four games at a time
    python3 scripts/test_all.py -j 6 --memory 3      six games with 3 GB each
    python3 scripts/test_all.py --only combat pack   just these; --list shows the names
"""
import argparse, glob, json, os, re, signal, subprocess, sys, threading, time
from concurrent.futures import ThreadPoolExecutor, as_completed
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "build" / "test-all"
TIMES = OUT / "times.json"
WINDOWS = os.name == "nt"
RUNNING, LOCK, STOP = set(), threading.RLock(), threading.Event()


def java_home():
    """The JDK the project asks for: JAVA_HOME if it fits, otherwise the usual places."""
    wanted = re.search(r"^java_version=(\d+)", (ROOT / "gradle.properties").read_text(encoding="utf-8", errors="replace"), re.M)[1]
    places = [os.environ.get("JAVA_HOME", "")]
    for pattern in ("/Library/Java/JavaVirtualMachines/*/Contents/Home", "/usr/lib/jvm/*", str(Path.home() / ".gradle/jdks/*"), str(Path.home() / ".gradle/jdks/*/*/Contents/Home"),
                    str(Path.home() / ".jdks/*"), "C:/Program Files/*/jdk*", "C:/Program Files/Java/*"):
        places += sorted(glob.glob(pattern), reverse=True)
    for place in filter(None, places):
        release = Path(place) / "release"
        if release.is_file() and re.search(rf'JAVA_VERSION="{wanted}\b', release.read_text(encoding="utf-8", errors="replace")): return place
    sys.exit(f"找不到 JDK {wanted}，請先安裝，或把 JAVA_HOME 指到它。")


def suites():
    """Name -> (Gradle task, extra environment). The cultivation test is split into its parts, each with a run folder of its own."""
    found = {}
    for project in sorted((ROOT / "mods").iterdir()) + [ROOT / "pack"]:
        build = project / "build.gradle"
        if not build.is_file() or not re.search(r"enableClientGameTests\s*=\s*true", build.read_text(encoding="utf-8")): continue
        path = ":pack" if project.name == "pack" else f":mods:{project.name}"
        parts = []
        if project.name == "cultivation":
            for source in (project / "src" / "gametest").rglob("*.java"): parts += re.findall(r'\bpart\.equals\("(\w+)"\)', source.read_text(encoding="utf-8"))
        if project.name == "atlas":
            # Some parts need the other mods. The measurement ("bench") only makes sense on its own.
            for source in (project / "src" / "gametest").rglob("*.java"):
                for part, mods in re.findall(r'\bwanted\("(\w+)", (true|false)\)', source.read_text(encoding="utf-8")):
                    if part != "bench": found[f"atlas-{part}"] = (path, {"ATLAS_PART": part, **({"ATLAS_WITH_MODS": "1"} if mods == "true" else {})})
            continue
        if project.name == "mechanism":
            for source in (project / "src" / "gametest").rglob("*.java"):
                for part in re.findall(r'\bwanted\("(\w+)"\)', source.read_text(encoding="utf-8")):
                    if not part.endswith("bench"): found[f"mechanism-{part}"] = (path, {"MECHANISM_PART": part, **({"MECHANISM_WITH_MODS": "1"} if part.endswith("_mods") else {})})
            continue
        for part in dict.fromkeys(parts): found[f"{project.name}-{part}"] = (path, {"CULTIVATION_PART": part})
        if not parts: found[project.name] = (path, {})
    return found


def stop(process):
    """Ends Gradle together with the game it started."""
    if WINDOWS: subprocess.run(["taskkill", "/F", "/T", "/PID", str(process.pid)], capture_output=True)
    else:
        try: os.killpg(process.pid, signal.SIGKILL)
        except ProcessLookupError: pass


def gradle(tasks, log, env, minutes):
    """@return (ok, seconds, why not)"""
    if STOP.is_set(): return False, 0, "已中止"
    command = [str(ROOT / ("gradlew.bat" if WINDOWS else "gradlew")), *tasks, "--no-daemon", "--console=plain"]
    start, late = time.time(), False
    with open(log, "wb") as out:
        with LOCK:
            process = subprocess.Popen(command, cwd=ROOT, env=env, stdin=subprocess.DEVNULL, stdout=out, stderr=subprocess.STDOUT, start_new_session=not WINDOWS)
            RUNNING.add(process)
        try: code = process.wait(minutes * 60)
        except subprocess.TimeoutExpired:
            late = True
            stop(process)
            code = process.wait()
        finally:
            with LOCK: RUNNING.discard(process)
    return code == 0, time.time() - start, f"超過 {minutes} 分鐘沒有結束" if late else "" if code == 0 else reason(log)


def reason(log):
    """The most telling line of a failed run."""
    text = log.read_text(encoding="utf-8", errors="replace")
    for pattern in (r"AssertionError: (.+)", r"\] FAILED: (.+)", r"^(.+ FAILED)$", r"error: (.+)", r"What went wrong:\s*(.+)"):
        hits = re.findall(pattern, text, re.M)
        if hits: return "; ".join(dict.fromkeys(h.strip() for h in hits[:3]))[:400]
    return "看紀錄檔"


def clock(seconds): return f"{int(seconds) // 60}:{int(seconds) % 60:02d}"


def main():
    sys.stdout.reconfigure(encoding="utf-8", line_buffering=True)
    available = suites()
    parser = argparse.ArgumentParser(description="完整建置＋所有遊戲內測試，同時跑多個遊戲。")
    parser.add_argument("-j", "--jobs", type=int, default=4, help="同時開幾個遊戲（預設 4）")
    parser.add_argument("--memory", type=int, default=3, help="每個遊戲最多幾 GB 記憶體（預設 3）")
    parser.add_argument("--timeout", type=int, default=30, help="每組最多幾分鐘（預設 30）")
    parser.add_argument("--only", nargs="+", metavar="名稱", choices=list(available), help="只跑這幾組")
    parser.add_argument("--list", action="store_true", help="列出所有測試組")
    options = parser.parse_args()
    if options.jobs < 1 or options.memory < 1 or options.timeout < 1: parser.error("數字至少要是 1")
    if options.list: return print("\n".join(available))
    chosen = {name: available[name] for name in options.only or available}

    OUT.mkdir(parents=True, exist_ok=True)
    env = {**os.environ, "JAVA_HOME": java_home()}
    for name in ("CULTIVATION_PART", "ATLAS_PART", "ATLAS_WITH_MODS", "MECHANISM_PART", "MECHANISM_WITH_MODS"): env.pop(name, None)
    # Gradle sets its own limit on the command line, which wins; the game has none and takes this one.
    game = {**env, "JAVA_TOOL_OPTIONS": f"{env.get('JAVA_TOOL_OPTIONS', '')} -Xmx{options.memory}G".strip()}
    begin = time.time()

    # Compile everything first, so that the games running side by side find nothing left to write.
    print("建置與單元測試…")
    ok, seconds, why = gradle(["build", *dict.fromkeys(path + ":gametestClasses" for path, _ in chosen.values())], OUT / "build.log", env, options.timeout)
    print(f"{'✔' if ok else '✘'} 建置 {clock(seconds)} {why}")
    if not ok: sys.exit(f"建置失敗，沒有開始遊戲內測試。紀錄：{OUT / 'build.log'}")

    try: times = json.loads(TIMES.read_text())
    except (OSError, ValueError): times = {}
    # The longest first, so that none of them is left running alone at the end.
    order = sorted(chosen, key=lambda name: -times.get(name, 1e9))
    run = lambda name, suffix="": gradle([chosen[name][0] + ":runClientGameTest"], OUT / f"{name}{suffix}.log", {**game, **chosen[name][1]}, options.timeout)
    print(f"遊戲內測試：{len(order)} 組，同時 {options.jobs} 個遊戲")
    failed = {}
    with ThreadPoolExecutor(options.jobs) as pool:
        waiting = {pool.submit(run, name): name for name in order}
        for count, done in enumerate(as_completed(waiting), 1):
            name, (ok, seconds, why) = waiting[done], done.result()
            if ok: times[name] = round(seconds)
            else: failed[name] = why
            print(f"{'✔' if ok else '✘'} [{count}/{len(order)}] {name} {clock(seconds)} {why}")
    TIMES.write_text(json.dumps(times, indent=2))

    shaky = {}
    for name in list(failed):
        print(f"單獨重跑 {name}…")
        ok, seconds, why = run(name, "-again")
        print(f"{'✔' if ok else '✘'} {name} {clock(seconds)} {why}")
        if ok: shaky[name] = failed.pop(name)
        else: failed[name] = why

    print(f"\n總共 {clock(time.time() - begin)}：通過 {len(order) - len(failed) - len(shaky)}、不穩定 {len(shaky)}、失敗 {len(failed)}")
    for name, why in shaky.items(): print(f"  不穩定（單獨跑會過）{name}：{why}\n    {OUT / (name + '.log')}")
    for name, why in failed.items(): print(f"  失敗 {name}：{why}\n    {OUT / (name + '-again.log')}")
    if failed: sys.exit(1)


if __name__ == "__main__":
    # Ctrl+C has to take the games along; the pool would otherwise wait for them.
    def interrupted(*_):
        STOP.set()
        with LOCK: left = list(RUNNING)
        for process in left: stop(process)
        print("\n已中止。")
        os._exit(130)
    signal.signal(signal.SIGINT, interrupted)
    main()
