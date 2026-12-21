# Architecture

| Stage | Desktop | Android |
| --- | --- | --- |
| Detection | dlib `face_recognition` | ML Kit face detection and landmarks |
| Embedding | 128-d | MobileFaceNet TFLite, 192-d, eyes aligned to 112x112 |
| Match | Euclidean distance, tolerance 0.5 | Cosine similarity, threshold 0.60 (adjustable) |
| Confirmation | Single match | Two consecutive frames |

Embeddings are not interchangeable between platforms. Photos are.

## Data layout

```text
known_faces/<Name>/N.jpg
attendance.csv                        Name,Date,Time (UTF-8)
exports/attendance-<date>.md|.json
```

Desktop stores this in the folder it is run from, or in `ROSTERCALL_DATA_DIR`. Android uses private app storage.

There is no sync. To move people to Android, copy their photos to the phone and use **Register → Import photos from gallery**.
