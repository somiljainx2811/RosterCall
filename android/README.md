# RosterCall for Android

Private, offline face-recognition attendance, ported from the desktop RosterCall (Python + dlib) to a native Android app.
Built on the Nexus Gallery Android project: same Gradle setup, GitHub Actions APK workflow, Compose UI and palette.

- **Scan**: live camera, named boxes, attendance marked once per person per day (a person must match in two consecutive frames first)
- **Register**: five camera photos (each must contain exactly one face), or import photos from the gallery
- **Attendance**: any day, present and absent lists, share a Markdown report, save `attendance.csv`
- **People**: thumbnails, add more photos, delete
- **Settings**: light/dark, accent colour, match strictness, default camera
- Nothing leaves the phone. No internet permission is requested.

## How it differs from the desktop app

| Desktop | Android |
| --- | --- |
| dlib `face_recognition` (128-d) | ML Kit face detection and landmarks, eyes aligned to the 112x112 template, then MobileFaceNet TFLite (192-d) |
| Euclidean distance, tolerance 0.5 | Cosine similarity, threshold 0.60 (adjustable in Settings) |
| Webcam | Front or back camera, flip button |
| Files in the run folder | Same layout in the app's private storage: `known_faces/<Name>/N.jpg`, `attendance.csv`, `exports/attendance-<date>.md|.json` |

Registered photos are embedded once and cached in `encodings.json`; "Reload known faces" picks up changes.

## Build

Open this folder in Android Studio, or download `RosterCall.apk` from the **Android** run under the **Actions** tab
(workflow: `.github/workflows/android.yml`, which also runs the unit tests).

## Moving your desktop data over

Photos: Register -> type the person's name -> **Import photos from gallery**, and pick the pictures from `known_faces/<Name>/`
(copy them to the phone first). Past attendance is not imported; the CSV format is identical if you ever need to.

## Code map

| File | What it does |
| --- | --- |
| `Store.kt`, `Matching.kt` | Pure Kotlin: people, photos, attendance CSV, reports, cosine matching (unit-tested) |
| `FaceEngine.kt` | ML Kit detection, eye alignment, MobileFaceNet embedding, gallery cache |
| `Camera.kt` | CameraX preview and analyzer, permission gate, face-box overlay |
| `Screens.kt` | Home, Scan, Register, Attendance, People, Settings |
| `MainActivity.kt`, `Ui.kt` | State, navigation, theme (Nexus palette plus a light variant) |

## Limitations

- **No liveness check**: a printed photo can be accepted. Do not use it for access control.
- Face photos are biometric data. Get each person's consent. They stay in the app's private storage (backup is disabled).
- Accuracy depends on lighting and registration photos. If a registered person shows as Unknown, lower the strictness in Settings; if the wrong name appears, raise it.

## Credits

Face embedding model: MobileFaceNet (TensorFlow Lite) from MCarlomagno/FaceRecognitionAuth, BSD 3-Clause, see [`third_party/`](../third_party/).

Copyright © 2026 Somil Jain. All rights reserved.
