#!/usr/bin/env python3
"""Static compatibility checks for a built ParCool jar.

This does not replace an in-game client test. It verifies the parts that can be checked without
starting Minecraft: the optional TaCZ mixin target really exists in the TaCZ jar, the ParCool
members used by KINETIC's compatibility layer still exist, and the jar is packaged correctly.
"""
from __future__ import annotations

import argparse
import json
import subprocess
import sys
import zipfile
from pathlib import Path


def javap(javap: str, jar: Path, class_name: str) -> str:
    result = subprocess.run(
        [javap, "-p", "-classpath", str(jar), class_name],
        capture_output=True,
        text=True,
    )
    if result.returncode != 0:
        raise RuntimeError(f"javap failed for {class_name}: {result.stderr.strip()}")
    return result.stdout


def require(text: str, needle: str, description: str, failures: list[str]) -> None:
    if needle not in text:
        failures.append(description)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--parcool-jar", required=True, type=Path)
    parser.add_argument("--tacz-jar", type=Path)
    parser.add_argument("--kinetic-jar", type=Path)
    parser.add_argument("--javap", default="javap")
    args = parser.parse_args()

    failures: list[str] = []

    with zipfile.ZipFile(args.parcool_jar) as jar:
        names = set(jar.namelist())
        for required in (
            "parcool.mixins.json",
            "parcool.refmap.json",
            "com/alrex/parcool/mixin/compat/tacz/TaczCrawlInputMixin.class",
            "com/alrex/parcool/common/action/CrawlDecision.class",
            "com/alrex/parcool/extern/tacz/TaczCompat.class",
        ):
            if required not in names:
                failures.append(f"ParCool jar is missing {required}")
        if any("tacz" in name and "stub" in name for name in names):
            failures.append("ParCool jar contains the compile-only TaCZ stub")
        mixins = json.loads(jar.read("parcool.mixins.json"))
        if "compat.tacz.TaczCrawlInputMixin" not in mixins.get("client", []):
            failures.append("TaCZ crawl mixin is not registered in parcool.mixins.json client list")
        manifest = jar.read("META-INF/MANIFEST.MF").decode("utf-8", "replace")
        if "Implementation-Version: 3.3.1.1" not in manifest:
            failures.append("ParCool jar manifest is not 3.3.1.1")

    if args.tacz_jar:
        tacz = javap(args.javap, args.tacz_jar, "com.tacz.guns.client.input.CrawlKey")
        require(tacz, "CRAWL_KEY", "TaCZ CrawlKey.CRAWL_KEY is missing", failures)
        require(tacz, "private static boolean onCrawlInput(boolean)", "TaCZ CrawlKey.onCrawlInput(boolean) is missing", failures)
        operator = javap(args.javap, args.tacz_jar, "com.tacz.guns.api.entity.IGunOperator")
        require(operator, "void crawl(boolean)", "TaCZ IGunOperator.crawl(boolean) is missing", failures)

    if args.kinetic_jar:
        kinetic_classes = (
            "com.alrex.parcool.client.animation.Animator",
            "com.alrex.parcool.client.animation.impl.CrawlAnimator",
            "com.alrex.parcool.client.animation.impl.SlidingAnimator",
            "com.alrex.parcool.client.animation.impl.DodgeAnimator",
            "com.alrex.parcool.client.animation.impl.ExaggeratedSideDodgeAnimator",
            "com.alrex.parcool.client.animation.impl.FlippingAnimator",
            "com.alrex.parcool.client.animation.impl.HorizontalWallRunAnimator",
            "com.alrex.parcool.client.animation.impl.RollAnimator",
            "com.alrex.parcool.client.animation.impl.SpeedVaultAnimator",
            "com.alrex.parcool.client.animation.impl.WallJumpAnimator",
            "com.alrex.parcool.client.animation.impl.ClingToCliffAnimator",
            "com.alrex.parcool.client.animation.impl.HangAnimator",
            "com.alrex.parcool.client.animation.impl.WallSlideAnimator",
            "com.alrex.parcool.common.capability.Animation",
            "com.alrex.parcool.common.capability.Parkourability",
            "com.alrex.parcool.utilities.VectorUtil",
            "com.alrex.parcool.common.action.impl.Crawl",
            "com.alrex.parcool.common.action.impl.Slide",
        )
        for class_name in kinetic_classes:
            try:
                javap(args.javap, args.parcool_jar, class_name)
            except RuntimeError as error:
                failures.append(str(error))

        checks = (
            ("com.alrex.parcool.common.capability.Animation", "Animator animator", "KINETIC AnimationAccessor target is missing"),
            ("com.alrex.parcool.client.animation.impl.DodgeAnimator", "direction", "KINETIC DodgeAnimatorAccessor target is missing"),
            ("com.alrex.parcool.client.animation.impl.ExaggeratedSideDodgeAnimator", "direction", "KINETIC ExaggeratedSideDodgeAnimatorAccessor target is missing"),
            ("com.alrex.parcool.client.animation.impl.FlippingAnimator", "direction", "KINETIC FlippingAnimatorAccessor target is missing"),
            ("com.alrex.parcool.client.animation.impl.HorizontalWallRunAnimator", "wallIsRightSide", "KINETIC HorizontalWallRunAnimatorAccessor target is missing"),
            ("com.alrex.parcool.client.animation.impl.RollAnimator", "direction", "KINETIC RollAnimatorAccessor target is missing"),
            ("com.alrex.parcool.client.animation.impl.SpeedVaultAnimator", " type;", "KINETIC SpeedVaultAnimatorAccessor target is missing"),
            ("com.alrex.parcool.client.animation.impl.WallJumpAnimator", "wallRightSide", "KINETIC WallJumpAnimatorAccessor target is missing"),
        )
        for class_name, needle, description in checks:
            require(javap(args.javap, args.parcool_jar, class_name), needle, description, failures)


    if failures:
        print("FAILED:")
        for failure in failures:
            print(" - " + failure)
        return 1
    print("PASS: ParCool jar packaging and optional TaCZ/KINETIC signatures verified")
    return 0


if __name__ == "__main__":
    sys.exit(main())
