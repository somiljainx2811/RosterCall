<div align="center">

<img src="assets/banner.svg" alt="RosterCall: look at the camera and you are marked present" width="100%">

<br>

<img src="https://img.shields.io/badge/Desktop-Python_3-5468F0?style=for-the-badge&logo=python&logoColor=white&labelColor=1A1C23" alt="Python">
<img src="https://img.shields.io/badge/Android-Kotlin_%2B_Compose-9B6BFF?style=for-the-badge&logo=kotlin&logoColor=white&labelColor=1A1C23" alt="Kotlin">
<img src="https://img.shields.io/badge/Vision-OpenCV_%2B_dlib-5468F0?style=for-the-badge&logo=opencv&logoColor=white&labelColor=1A1C23" alt="OpenCV">
<img src="https://img.shields.io/badge/Windows-supported-5468F0?style=for-the-badge&labelColor=1A1C23" alt="Windows">
<img src="https://img.shields.io/badge/Tested_on-Fedora_Linux-F5A525?style=for-the-badge&logo=fedora&logoColor=white&labelColor=1A1C23" alt="Fedora">
<img src="https://img.shields.io/badge/Privacy-on--device-3ED68C?style=for-the-badge&labelColor=1A1C23" alt="Privacy">
<img src="https://img.shields.io/badge/%C2%A9-All_rights_reserved-F5606B?style=for-the-badge&labelColor=1A1C23" alt="Rights">

<br><br>

<img src="assets/typing.svg" alt="Register a face with five photos. Attendance marks itself, once a day. See who is absent. Nothing is uploaded." width="900">

<br>

<b>
<a href="#why">Why</a> &nbsp;·&nbsp;
<a href="#features">Features</a> &nbsp;·&nbsp;
<a href="#how-it-works">How it works</a> &nbsp;·&nbsp;
<a href="#screenshots">Screenshots</a> &nbsp;·&nbsp;
<a href="#quick-start">Quick start</a> &nbsp;·&nbsp;
<a href="#configuration">Configuration</a> &nbsp;·&nbsp;
<a href="#privacy">Privacy</a> &nbsp;·&nbsp;
<a href="#testing">Testing</a> &nbsp;·&nbsp;
<a href="#faq">FAQ</a>
</b>

<br><br>

<img src="assets/divider.svg" alt="" width="80%">

<br>

<img src="assets/stats.svg" alt="3 platforms, 5 photos to register, 1 mark per person per day, 2 report formats, 6 Android accent colours, 100% on-device" width="900">

</div>

<br>

**RosterCall** is a private face-recognition attendance app for **Windows, Linux and Android**. It watches a
camera, recognises the people you have registered, and records each of them once per day. At the end you know
who came and who did not.

> **Faces stay on your device.** Recognition runs locally. No account, no cloud, no uploads.

The desktop app is Python (Tkinter, OpenCV, dlib through `face_recognition`). The Android app is native Kotlin
(Jetpack Compose, ML Kit, MobileFaceNet). Both use the same folder layout and attendance file format.

<a id="why"></a>

## Why RosterCall?

Calling names takes time, paper registers get lost, and sign-in sheets are easy to fill in for a friend.
Hosted face-attendance services ask you to upload biometric data. RosterCall does the job on hardware you
already have.

<table>
<tr>
<td width="25%" valign="top">

### Private
Photos, matching and records never leave the machine. The Android app requests no internet permission.

</td>
<td width="25%" valign="top">

### Hands-free
Start the camera and attendance fills itself in. Nobody taps or signs anything.

</td>
<td width="25%" valign="top">

### Portable
A desktop app for Windows and Linux, and a phone app for when there is no computer in the room.

</td>
<td width="25%" valign="top">

### Open records
Plain CSV, Markdown and JSON files that you can read, back up or delete.

</td>
</tr>
</table>

<a id="features"></a>

## Features

### From face to report

<div align="center">
<img src="assets/journey.svg" alt="Four steps: register, recognise, mark, report" width="900">
</div>

| Screen or action | What it does |
| --- | --- |
| **Register** | Takes five camera photos and checks that each contains exactly one face. |
| **Scan** | Draws a named box on every recognised face and marks attendance automatically. |
| **Attendance** | Lists today's records. Android can also browse other days and show who is absent. |
| **Export** | Writes a Markdown and a JSON report with present and absent people. |

### Platforms

<div align="center">
<img src="assets/platforms.svg" alt="Windows, Linux and Android 8.0 or newer" width="900">
</div>

| Feature | Windows and Linux | Android |
| --- | :---: | :---: |
| Live recognition | ✅ | ✅ |
| Five-photo registration | ✅ | ✅ |
| Import photos from the gallery | | ✅ |
| Browse past days | | ✅ |
| Manage and delete people in the app | | ✅ |
| Front and back camera switch | | ✅ |
| Adjustable match strictness | | ✅ |
| Markdown and JSON reports | ✅ | ✅ |
| Light and dark themes | ✅ | ✅ |

### Match strictness

On Android you can tune how sure the app must be before it names someone.

<div align="center">
<img src="assets/strictness.svg" alt="Strictness slider from 0.40 to 0.80, default 0.60" width="900">
</div>

The desktop app uses a fixed distance tolerance of `0.5` (lower is stricter).

<a id="how-it-works"></a>

## How it works

<div align="center">
<img src="assets/flow.svg" alt="Camera frames are detected, embedded and matched against known faces; matches are written to attendance.csv and reports" width="100%">
</div>

Each face becomes a list of numbers (an *embedding*). Faces of the same person land close together, so
recognition means finding the nearest registered photo and checking that it is near enough.

```mermaid
flowchart LR
  subgraph Desktop["Windows and Linux"]
    D1[dlib detection] --> D2[128-d embedding] --> D3[Euclidean distance]
  end
  subgraph Phone["Android"]
    A1[ML Kit detection] --> A2[Eye alignment] --> A3[MobileFaceNet 192-d] --> A4[Cosine similarity]
  end
  D3 --> CSV[(attendance.csv)]
  A4 --> CSV
```

The diagram shows a shared **format**, not a shared file: each device keeps its own records and there is no sync.

<details>
<summary><b>What happens when a face appears on Android (sequence diagram)</b></summary>
<br>

```mermaid
sequenceDiagram
  autonumber
  actor P as Person
  participant C as CameraX
  participant E as FaceEngine
  participant G as Gallery
  participant S as Store
  P->>C: looks at the camera
  C->>E: frame
  E->>E: detect, align, embed
  E->>G: nearest registered photo
  G-->>E: name and similarity
  E->>S: mark after two consecutive matching frames
  S->>S: skip if already marked today
```

</details>

<details>
<summary><b>The data on disk</b></summary>
<br>

```text
known_faces/<Name>/N.jpg              registered photos
attendance.csv                        Name,Date,Time (UTF-8)
exports/attendance-<date>.md|.json    reports
encodings.json                        Android only: cached embeddings
```

</details>

<a id="screenshots"></a>

## Screenshots

> These are placeholders. Replace each file in [`docs/screenshots/`](docs/screenshots/) with a real screenshot
> of the same name. Show only people who have agreed to appear.

<table>
<tr>
<td width="50%"><img src="docs/screenshots/desktop.png" alt="Desktop live recognition"><br><sub><b>Desktop.</b> Live recognition.</sub></td>
<td width="50%"><img src="docs/screenshots/register.png" alt="Desktop registration"><br><sub><b>Desktop.</b> Guided registration.</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/screenshots/android-scan.png" alt="Android scan screen" width="60%"><br><sub><b>Android.</b> Scan.</sub></td>
<td align="center"><img src="docs/screenshots/android-attendance.png" alt="Android attendance screen" width="60%"><br><sub><b>Android.</b> Attendance.</sub></td>
</tr>
</table>

<a id="quick-start"></a>

## Quick start

| Platform | You need |
| --- | --- |
| **Windows** | Python 3.10 or newer, a webcam |
| **Linux** | Fedora (the tested path), a webcam, a C++ compiler (installed by the script) |
| **Android** | Android 8.0 or newer with a camera; Android Studio to build |

### Windows

Install [Python](https://www.python.org/downloads/) (tick **Add to PATH**), then in PowerShell:

```powershell
cd desktop
powershell -ExecutionPolicy Bypass -File scripts\windows-setup.ps1
.venv\Scripts\python.exe main.py
```

### Linux (Fedora)

```bash
cd desktop
scripts/fedora-setup.sh      # the first dlib build takes several minutes
.venv/bin/python main.py
```

### Docker (Linux, X11 or XWayland)

```bash
cd desktop
xhost +SI:localuser:root     # allow the container to open a window
docker compose up --build
xhost -SI:localuser:root     # revoke afterwards
```

### Android

Open `android/` in Android Studio and run it, or download `RosterCall.apk` from the latest **Android** run under
the **Actions** tab. More in [android/README.md](android/README.md).

### First run

Start the camera, choose **Register New Person**, capture five photos with small changes of angle, and you are done.

<a id="configuration"></a>

## Configuration

### Desktop

| Setting | Effect |
| --- | --- |
| `ROSTERCALL_DATA_DIR` | Folder for photos, attendance and exports. Default: the folder you run from. |

| Key | Action |
| --- | --- |
| <kbd>Ctrl</kbd>+<kbd>Enter</kbd> | Capture photo |
| <kbd>Ctrl</kbd>+<kbd>E</kbd> | Export today |
| <kbd>Ctrl</kbd>+<kbd>D</kbd> | Light / dark |
| <kbd>Ctrl</kbd>+<kbd>Q</kbd> | Quit |

### Android

**Settings** offers light or dark mode, six accent colours, match strictness and the default camera.

<a id="privacy"></a>

## Privacy

- **Local by design.** Recognition and storage happen on your device.
- **Consent first.** Face photos are biometric data. Get each person's permission before registering them.
- **Never commit personal data.** `.gitignore` excludes photos, attendance and exports.
- **You can erase it.** Delete a person's folder on desktop, or delete them from **People** on Android. Past
  attendance rows stay in `attendance.csv` until you remove them.

> ⚠️ **No liveness check.** A printed photo or a screen can be accepted. Do not use RosterCall for access control.

<a id="testing"></a>

## Testing

```bash
cd desktop && python -m pip install pytest && python -m pytest
cd android && gradle testDebugUnitTest        # Gradle 8.11.1
```

| Suite | What it checks |
| --- | --- |
| `desktop/tests/test_core.py` | Marked only once, "Unknown" ignored, absentees in the report, non-English names stored as UTF-8 |
| `StoreTest.kt` | Marked only once, report contents, name clean-up, closest match and rejection of far faces |

GitHub Actions runs the desktop tests on Linux and Windows, builds the Docker image, and tests and builds the APK.

<details>
<summary><b>Code map</b></summary>
<br>

| Path | What |
| --- | --- |
| `desktop/gui_app.py` | Window, camera loop, registration |
| `desktop/face_recognizer.py` | Loading known faces and matching |
| `desktop/attendance_logger.py`, `exporter.py` | CSV records and reports |
| `android/.../FaceEngine.kt` | Detection, alignment, embedding |
| `android/.../Store.kt`, `Matching.kt` | Files, records, cosine matching |
| `android/.../Screens.kt`, `Camera.kt` | Interface and camera |
| `docs/`, `assets/` | Documentation and README graphics |

</details>

<details>
<summary><b>Troubleshooting</b></summary>
<br>

| Symptom | Remedy |
| --- | --- |
| "Could not access the webcam" | Close other apps using the camera and check the system camera permission |
| `dlib` fails to build on Linux | Run `scripts/fedora-setup.sh`, which installs the compiler and CMake |
| PowerShell refuses to run the script | Use the `-ExecutionPolicy Bypass` command shown above |
| Registered person shows as Unknown | Improve lighting, register again; on Android lower the strictness |
| Wrong name appears | Register clearer photos; on Android raise the strictness |
| No window from Docker | Run the `xhost` command first |

</details>

## Roadmap

**Done**

- [x] Desktop and Android apps in one repository
- [x] Once-a-day marking and absentee reports
- [x] Docker image and CI workflows

**Not included yet**

- [ ] Verification on a physical Windows machine
- [ ] Liveness detection
- [ ] Sync between devices
- [ ] Signed release APK and Windows installer

<a id="faq"></a>

## FAQ

<details>
<summary><b>Is any face data uploaded?</b></summary>
<br>
No. Recognition runs on your device.
</details>

<details>
<summary><b>Does it work offline?</b></summary>
<br>
Yes, once it is installed.
</details>

<details>
<summary><b>Can I move people from desktop to Android?</b></summary>
<br>
Copy their photos to the phone, then use <b>Register → Import photos from gallery</b>. Attendance history is not imported.
</details>

<details>
<summary><b>Can a photo fool it?</b></summary>
<br>
Yes. There is no liveness check yet, so use it for attendance with someone present, not for security.
</details>

## Built with

[OpenCV](https://opencv.org) · [dlib](http://dlib.net) · [face_recognition](https://github.com/ageitgey/face_recognition) ·
[Pillow](https://python-pillow.org) · [NumPy](https://numpy.org) · [Jetpack Compose](https://developer.android.com/compose) ·
[CameraX](https://developer.android.com/media/camera/camerax) · [ML Kit](https://developers.google.com/ml-kit) ·
[TensorFlow Lite](https://ai.google.dev/edge/litert) · [MobileFaceNet model](https://github.com/MCarlomagno/FaceRecognitionAuth) (BSD 3-Clause)

Each component is used under its own licence, which remains with its authors.

<br>

<div align="center">

<img src="assets/divider.svg" alt="" width="80%">

<br>

## © Copyright

**Copyright © 2026 Somil Jain. All rights reserved.**

No licence is granted. You may not copy, modify, distribute, sell or create derivative works from this software
without prior written permission. Third-party components remain under their own licences.

<sub>For permissions and enquiries: jainsomil2006@gmail.com</sub>

<br>

<sub>Made with care, so roll call takes no time.</sub>

</div>
