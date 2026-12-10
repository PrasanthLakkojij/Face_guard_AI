"""
FaceGuard — Standalone Python ML Prototype (3-Second Face Verification)

Original desktop/webcam proof-of-concept using InsightFace (`buffalo_l`) + OpenCV.
Loads 1–5 reference face images from `owner_faces/`, extracts L2-normalized 512-d
embeddings, and compares the live webcam feed every 3 seconds via cosine similarity.

Usage:
    1. Place 1–5 clear photos of your face (.jpg / .png) into `ml_prototype/owner_faces/`
    2. Install dependencies: pip install -r requirements.txt
    3. Run: python face_verify_standalone.py
    4. Press 'q' to quit.
"""

from pathlib import Path
import time
import cv2
import numpy as np
from insightface.app import FaceAnalysis

SIMILARITY_THRESHOLD = 0.5
CHECK_INTERVAL_SEC = 3.0
OWNER_DIR = Path(__file__).resolve().parent / "owner_faces"


def load_owner_embeddings(app: FaceAnalysis, owner_dir: Path) -> list[np.ndarray]:
    image_paths = sorted(
        p for p in owner_dir.iterdir()
        if p.suffix.lower() in {".jpg", ".jpeg", ".png"}
    )
    if not image_paths:
        raise FileNotFoundError(
            f"No owner photos found in '{owner_dir}'. "
            "Please add 1-5 clear .jpg/.png photos of your face before running."
        )

    owners: list[np.ndarray] = []
    for path in image_paths:
        img = cv2.imread(str(path))
        if img is None:
            print(f"[WARN] Could not read image: {path.name}")
            continue
        faces = app.get(img)
        if not faces:
            print(f"[WARN] No face detected in: {path.name}")
            continue
        emb = faces[0].embedding
        owners.append(emb / np.linalg.norm(emb))
        print(f"[OK] Loaded embedding from {path.name}")

    if not owners:
        raise RuntimeError("Could not extract any valid face embedding from owner_faces/.")
    return owners


def main() -> None:
    OWNER_DIR.mkdir(parents=True, exist_ok=True)

    app = FaceAnalysis(name="buffalo_l")
    app.prepare(ctx_id=-1)  # CPU inference (-1); set ctx_id=0 for GPU

    owners = load_owner_embeddings(app, OWNER_DIR)
    cap = cv2.VideoCapture(0)
    if not cap.isOpened():
        raise RuntimeError("Cannot open webcam (VideoCapture(0)).")

    last_check = 0.0
    label = "SCANNING..."
    color = (0, 229, 255)

    try:
        while True:
            ok, frame = cap.read()
            if not ok:
                break

            now = time.time()
            if now - last_check >= CHECK_INTERVAL_SEC:
                last_check = now
                faces = app.get(frame)

                if faces:
                    emb = faces[0].embedding
                    emb = emb / np.linalg.norm(emb)

                    scores = [float(np.dot(owner, emb)) for owner in owners]
                    best_score = max(scores)
                    is_owner = best_score > SIMILARITY_THRESHOLD

                    label = f"{'USER' if is_owner else 'UNKNOWN'} ({best_score:.2f})"
                    color = (0, 255, 102) if is_owner else (0, 59, 255)
                    print(f"scores={scores} best={best_score:.4f} -> {label}")
                else:
                    label = "NO FACE"
                    color = (0, 200, 255)
                    print("No face detected")

            cv2.putText(
                frame,
                label,
                (30, 50),
                cv2.FONT_HERSHEY_SIMPLEX,
                1.0,
                color,
                2,
                cv2.LINE_AA,
            )
            cv2.imshow("FaceGuard ML Prototype (Press 'q' to quit)", frame)

            if cv2.waitKey(1) & 0xFF == ord("q"):
                break
    finally:
        cap.release()
        cv2.destroyAllWindows()


if __name__ == "__main__":
    main()
