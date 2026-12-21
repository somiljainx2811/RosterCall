"""Markdown and JSON daily reports."""
import json
import os
from datetime import datetime


def export_today(logger, known_names, out_dir):
    day = datetime.now().strftime("%Y-%m-%d")
    records = logger.get_today_records()
    present = {r["Name"] for r in records}
    absent = sorted(set(known_names) - present)
    os.makedirs(out_dir, exist_ok=True)
    base = os.path.join(out_dir, f"attendance-{day}")
    with open(base + ".json", "w", encoding="utf-8") as f:
        json.dump({"date": day, "present": records, "absent": absent}, f, indent=2)
    lines = [f"# Attendance {day}", "", "| Name | Time |", "| --- | --- |"]
    lines += [f"| {r['Name']} | {r['Time']} |" for r in records]
    lines += ["", "## Absent", ""] + [f"- {n}" for n in absent]
    with open(base + ".md", "w", encoding="utf-8") as f:
        f.write("\n".join(lines) + "\n")
    return base + ".md"
