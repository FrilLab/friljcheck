"""Synthetic local CLI timing, not a comparison to other tools."""
import argparse
import json
import pathlib
import statistics
import subprocess
import tempfile
import time

parser = argparse.ArgumentParser()
parser.add_argument("--files", type=int, default=100)
parser.add_argument("--runs", type=int, default=3)
options = parser.parse_args()
if options.files < 1 or options.runs < 1:
    parser.error("--files and --runs must be positive")
root = pathlib.Path(__file__).resolve().parent.parent
jar = root / "build" / "friljcheck.jar"
with tempfile.TemporaryDirectory(prefix="friljcheck-bench-") as name:
    folder = pathlib.Path(name)
    for i in range(options.files):
        (folder / f"C{i}.java").write_text(f"class C{i} {{ int value() {{ return {i}; }} }}\n", encoding="utf-8")
    for args in (["lint"], ["lint", "--compile"]):
        times = []
        for _ in range(options.runs):
            start = time.perf_counter()
            p = subprocess.run(["java", "-jar", str(jar), *args, "--output=json", str(folder)],
                               cwd=folder, capture_output=True, text=True, check=True)
            times.append(time.perf_counter() - start)
            report = json.loads(p.stdout)
            assert report["coverage"]["javaFiles"] == options.files and report["summary"]["errors"] == 0
        print(json.dumps({"mode": " ".join(args), "files": options.files,
                          "seconds": [round(x, 3) for x in times],
                          "medianSeconds": round(statistics.median(times), 3)}))
