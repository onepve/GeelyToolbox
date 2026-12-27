#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""纯 JVM 回归测试执行器。

本仓库的 app/src/test 下都是 main() 直跑的纯 Java 自测（没有 JUnit 注解），
不依赖 Android 运行时。这个脚本负责：找出全部 *Test.java → javac 编译 → java 运行，
逐个读取「==== RESULT: pass=N fail=M ====」并汇总。

为什么不能用 ./gradlew test：这些测试没有 @Test 注解，Gradle 的 JUnit 通道不会执行它们。

用法：
    python3 scripts/run_jvm_tests.py                # 自动找 android.jar 与构建产物
    python3 scripts/run_jvm_tests.py --list         # 只列测试清单
    python3 scripts/run_jvm_tests.py --android-jar /path/android.jar
"""

import glob
import os
import re
import shutil
import subprocess
import sys
import tempfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MAIN_SRC = os.path.join(ROOT, "app", "src", "main", "java")
TEST_SRC = os.path.join(ROOT, "app", "src", "test", "java")
LIBS = os.path.join(ROOT, "app", "libs")
BUILD_DIR = os.path.join(ROOT, "app", "build")


def find_android_jar(explicit=None):
    """按 JDK/CI 常见位置顺序找 android.jar（编译期只要签名，不需要真机）。"""
    if explicit:
        return explicit if os.path.exists(explicit) else None
    env = os.environ.get("ANDROID_JAR")
    if env and os.path.exists(env):
        return env
    cands = []
    for key in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        sdk = os.environ.get(key)
        if sdk:
            cands += sorted(glob.glob(os.path.join(sdk, "platforms", "*", "android.jar")), reverse=True)
    cands += sorted(glob.glob("/data/lmxy_sdk/platforms/*/android.jar"), reverse=True)
    cands += sorted(glob.glob("/usr/lib/android-sdk/platforms/*/android.jar"), reverse=True)
    for c in cands:
        if os.path.exists(c):
            return c
    return None


def find_generated_classes():
    """找 AGP 编译出的 R.class / BuildConfig.class 所在目录（个别测试要引用它们）。"""
    hits = glob.glob(os.path.join(BUILD_DIR, "**", "BuildConfig.class"), recursive=True)
    for h in hits:
        # h = .../classes/app/onepve/geelyconsole/BuildConfig.class
        deep = os.path.join("app", "onepve", "geelyconsole", "BuildConfig.class")
        if h.endswith(os.path.join(*deep.split(os.sep))):
            return h[: -(len(deep) + 1)]
    return None


def discover():
    return sorted(glob.glob(os.path.join(TEST_SRC, "**", "*Test.java"), recursive=True))


def package_of(path):
    with open(path, encoding="utf-8") as f:
        m = re.search(r"^package\s+([\w.]+);", f.read(), re.M)
    return m.group(1) if m else ""


def main():
    args = sys.argv[1:]
    android_jar = None
    if "--android-jar" in args:
        android_jar = args[args.index("--android-jar") + 1]
    android_jar = find_android_jar(android_jar)
    if not android_jar:
        print("[FAIL] 找不到 android.jar，无法编译测试源码")
        return 2

    tests = discover()
    if "--list" in args:
        for t in tests:
            print(os.path.relpath(t, ROOT))
        return 0
    if not tests:
        print("[FAIL] app/src/test 下没有任何 *Test.java")
        return 2

    extra_cp = [android_jar]
    gen = find_generated_classes()
    if gen:
        extra_cp.append(gen)
    for jar in sorted(glob.glob(os.path.join(LIBS, "*.jar"))):
        extra_cp.append(jar)
    cp = os.pathsep.join(extra_cp)
    sourcepath = os.pathsep.join([MAIN_SRC, TEST_SRC])

    total_pass = total_fail = 0
    failed_tests, skipped = [], []
    workdir = tempfile.mkdtemp(prefix="jvm-tests-")
    try:
        for t in tests:
            name = os.path.basename(t)[: -len(".java")]
            src = open(t, encoding="utf-8").read()
            # 只跑 main() 直跑的自测；没有 main 的（含 @Test 的 JUnit 用例）留给 Gradle test 通道
            if "static void main" not in src:
                skipped.append((name, "无 main()，非本脚本负责的用例"))
                print(f"[SKIP] {name} 没有 main()，跳过（JUnit/Gradle 通道）")
                continue
            out = os.path.join(workdir, name)
            os.makedirs(out, exist_ok=True)
            cc = subprocess.run(
                ["javac", "-nowarn", "-encoding", "UTF-8", "-d", out,
                 "-cp", cp, "-sourcepath", sourcepath, t],
                capture_output=True, text=True)
            if cc.returncode != 0:
                reason = next((l.strip() for l in (cc.stdout + cc.stderr).splitlines()
                               if "错误" in l or "error:" in l), "编译失败")
                skipped.append((name, reason))
                print(f"[SKIP] {name} 编译不过：{reason[:120]}")
                continue
            cls = (package_of(t) + "." if package_of(t) else "") + name
            run = subprocess.run(["java", "-cp", os.pathsep.join([out, cp]), cls],
                                 capture_output=True, text=True, timeout=300)
            text = (run.stdout or "") + (run.stderr or "")
            m = re.search(r"RESULT:\s*pass=(\d+)\s*fail=(\d+)", text)
            if not m:
                # 老格式：本仓部分自测打印「测试结果: 通过 N, 失败 M」
                m = re.search(r"测试结果[:：]\s*通过\s*(\d+)\s*[,，]\s*失败\s*(\d+)", text)
            if not m:
                # 没有汇总行：rc==0 视为通过（例如只打印「CI GATE PASSED」的门禁型自测），rc!=0 记为失败
                if run.returncode == 0:
                    print(f"[ OK ] {name} 无汇总行，退出码 0 视为通过")
                    continue
                failed_tests.append((name, -1, run.returncode))
                print(f"[FAIL] {name} 退出码 {run.returncode}（无汇总行）")
                for line in text.splitlines()[-5:]:
                    print("       " + line.strip()[:160])
                continue
            p, f = int(m.group(1)), int(m.group(2))
            total_pass += p
            total_fail += f
            if f or run.returncode != 0:
                failed_tests.append((name, f, run.returncode))
                print(f"[FAIL] {name} pass={p} fail={f} rc={run.returncode}")
                for line in text.splitlines():
                    if "[FAIL]" in line:
                        print("       " + line.strip()[:160])
            else:
                print(f"[ OK ] {name} pass={p} fail=0")
    finally:
        shutil.rmtree(workdir, ignore_errors=True)

    print(f"\n合计：通过 {total_pass} 项，失败 {total_fail} 项；"
          f"执行 {len(tests) - len(skipped)}/{len(tests)} 个测试文件")
    if skipped:
        print("跳过：" + "、".join(f"{n}（{r[:40]}）" for n, r in skipped))
        if not gen:
            print("提示：未找到构建产物（R/BuildConfig），依赖它们的测试会被跳过；"
                  "CI 里先构建 APK 再跑本脚本即可全部执行。")
    if failed_tests or total_fail:
        return 1
    hard_skip = [(n, r) for n, r in skipped if "无 main()" not in r]
    if hard_skip and gen:
        # 有构建产物仍编译不过 → 说明测试与现码脱节，必须修，不能当没看见
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())