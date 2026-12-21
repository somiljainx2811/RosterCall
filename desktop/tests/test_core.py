from attendance_logger import AttendanceLogger
from exporter import export_today


def test_mark_once_and_export(tmp_path):
    log = AttendanceLogger(str(tmp_path / "a.csv"))
    assert log.mark_attendance("Asha")
    assert not log.mark_attendance("Asha")
    assert not log.mark_attendance("Unknown")
    report = open(export_today(log, ["Asha", "Ravi"], str(tmp_path))).read()
    assert "| Asha |" in report and "- Ravi" in report


def test_non_ascii_name_is_stored_as_utf8(tmp_path):
    path = tmp_path / "a.csv"
    assert AttendanceLogger(str(path)).mark_attendance("Zoë")
    assert "Zoë" in path.read_text(encoding="utf-8")
