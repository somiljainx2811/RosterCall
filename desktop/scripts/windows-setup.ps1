# Create .venv and install RosterCall on Windows.
$ErrorActionPreference = "Stop"
Set-Location (Join-Path $PSScriptRoot "..")

function Check { if ($LASTEXITCODE -ne 0) { throw "Installation step failed." } }

python -m venv .venv; Check
$py = ".\.venv\Scripts\python.exe"
& $py -m pip install --upgrade pip; Check
& $py -m pip install -r requirements-windows.txt; Check
& $py -m pip install --no-deps "face_recognition>=1.3.0"; Check
Write-Host "Run: .venv\Scripts\python.exe main.py"
