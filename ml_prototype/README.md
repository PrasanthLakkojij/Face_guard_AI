# FaceGuard — Standalone ML Prototype (Python)

This folder contains the standalone desktop webcam proof-of-concept that powers FaceGuard's core **3-second continuous face verification** logic before it was ported on-device to Android (ML Kit + MobileFaceNet ONNX).

## How It Works

1. **Owner Enrollment:** Loads 1–5 reference face images from `owner_faces/`, runs **InsightFace (`buffalo_l`)**, and L2-normalizes each 512-dimensional face embedding.
2. **Continuous 3-Second Scan:** Every `3.0` seconds, detects the face in front of the webcam, extracts its 512-d embedding, and computes cosine similarity (`np.dot(owner, live_emb)`) against all enrolled embeddings.
3. **Decision Threshold:**
   - Best cosine score `> 0.5` → **`USER`**
   - Best cosine score `<= 0.5` → **`UNKNOWN`**
   - No face detected → **`NO FACE`**

## Quick Start

1. Install dependencies (Python 3.9+):
   ```bash
   pip install -r requirements.txt
   ```
2. Add 1 to 5 clear `.jpg` / `.png` photos of your own face into `owner_faces/`.
3. Run the verifier:
   ```bash
   python face_verify_standalone.py
   ```
4. Press **`q`** inside the preview window to quit.
