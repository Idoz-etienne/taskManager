"""Résume des rapports JUnit XML en Markdown (pour le résumé d'un job GitHub Actions).

Usage : python3 junit_summary.py "<titre>" <dossier> [<dossier>...]
"""
import glob
import os
import sys
import xml.etree.ElementTree as ET


def main() -> int:
    title, folders = sys.argv[1], sys.argv[2:]
    rows, failures = [], []
    total = failed = skipped = 0
    for folder in folders:
        for path in sorted(glob.glob(os.path.join(folder, "**", "*.xml"), recursive=True)):
            try:
                root = ET.parse(path).getroot()
            except ET.ParseError:
                continue
            suites = [root] if root.tag == "testsuite" else root.findall("testsuite")
            for suite in suites:
                for case in suite.findall("testcase"):
                    total += 1
                    name = f"{case.get('classname', '').split('.')[-1]} › {case.get('name')}"
                    problem = case.find("failure")
                    if problem is None:
                        problem = case.find("error")
                    if problem is not None:
                        failed += 1
                        message = (problem.get("message") or problem.text or "").strip().splitlines()
                        failures.append(f"- ❌ **{name}** : {message[0][:300] if message else ''}")
                        # Lignes du projet dans la pile d'appels : situent l'échec sans télécharger les rapports.
                        frames = [l.strip() for l in (problem.text or "").splitlines()
                                  if l.strip().startswith("at com.idoz.")][:5]
                        failures += [f"  - `{f}`" for f in frames]
                        rows.append(f"| ❌ | {name} |")
                    elif case.find("skipped") is not None:
                        skipped += 1
                        rows.append(f"| ⏭️ | {name} |")
                    else:
                        rows.append(f"| ✅ | {name} |")

    lines = [f"## {title}", ""]
    if total == 0:
        lines.append("⚠️ Aucun résultat de test trouvé.")
    else:
        lines.append(f"**{total - failed - skipped}/{total} réussis**, {failed} en échec, {skipped} ignorés.")
        if failures:
            lines += ["", "### Échecs", *failures]
        lines += ["", "<details><summary>Détail</summary>", "", "| | Test |", "|---|---|", *rows, "", "</details>"]
    output = "\n".join(lines) + "\n"
    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        with open(summary, "a", encoding="utf-8") as f:
            f.write(output)
    print(output)
    return 0


if __name__ == "__main__":
    sys.exit(main())
