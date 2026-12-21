#!/usr/bin/env bash
# Install packages and create .venv (first dlib build takes several minutes).
set -euo pipefail
cd "$(dirname "$0")/.."
sudo dnf install -y python3 python3-devel python3-tkinter gcc-c++ cmake make dejavu-sans-fonts
python3 -m venv .venv
.venv/bin/pip install -r requirements.txt
echo "Run: .venv/bin/python main.py"
