# FaceGuard — On-Device AI Face App Locker

> **Imagine you're using your phone and a friend asks to borrow it—and they already know your PIN or password. What do you do?**  
> Or maybe your phone (like stock Android / **Moto G34 5G**) doesn't even come with a built-in App Lock.
>
> **FaceGuard (PB Face AI)** gives you **virtual vision protection**: it doesn't just lock once—it scans your face **every 3 seconds** while you're inside protected apps. Even if someone knows your fallback PIN, the moment your face leaves and theirs appears, FaceGuard locks them out immediately.

**FaceGuard** is a 100% on-device Android privacy & app-locking application powered by **ML Kit Face Detection** and **MobileFaceNet ONNX embeddings**, featuring a **3-second continuous verification loop**, **eyes-closed liveness check**, and **isolated PIN/Pattern fallback locks**.

---

## 📥 Download & Install (Recommended: APK)

You do **not** need Android Studio to install FaceGuard on an Android phone.

### 1. Download the APK
- Open the **[Latest FaceGuard Release](https://github.com/PrasanthLakkojij/Face_guard_AI/releases/latest)** on your Android phone.
- Under **Assets**, tap **`app-debug.apk`** to download it.

### 2. Install on Android
1. Open the downloaded `app-debug.apk` from your browser downloads or **Files** app.
2. If prompted with *"For your security, your phone isn't allowed to install unknown apps from this source"*:
   - Tap **Settings** → enable **Allow from this source** → go back and tap **Install**.
3. If Google Play Protect asks for confirmation (because this is a self-built debug APK), tap **More details → Install anyway**.

---

## ⚙️ First-Time Setup on Your Phone

1. **Create Your Two Independent Locks & Secret Question (3-Step Setup):**
   - **Step 1 — FaceGuard App Lock:** Create and confirm the Pattern or PIN used to open FaceGuard itself.
   - **Step 2 — Protected Apps Lock:** Create and confirm a separate backup PIN/Pattern used to unlock protected apps when the camera cannot see your face.
   - **Step 3 — Secret Recovery Question:** Choose a memorable security question (or write your own) and answer so you can reset a forgotten PIN/Pattern anytime.
2. **Grant Required Permissions:**
   - **Camera** & **Notifications** permissions when prompted.
   - **Accessibility Service (`FaceGuard`)** in Android Settings → Accessibility.
   > **Android 13 / 14 / 15 Note ("Restricted setting"):**  
   > If Android grays out the Accessibility toggle for FaceGuard because it was installed via APK:
   > 1. Open phone **Settings → Apps → See all apps → FaceGuard**.
   > 2. Tap the **3-dot menu (`⋮`)** in the top-right corner → tap **Allow restricted settings**.
   > 3. Return to **Settings → Accessibility → FaceGuard** and turn it **ON**.
3. **Enroll Your Face:** Tap **Enroll Face (5 Photos)** and capture 5 angles of your face.
4. **Select Apps & Activate:** Tap **Choose Protected Apps**, toggle the apps you want to guard, and turn **Face AI Protection** **ON**.

---

## 📱 App Interface

| First-Run Setup (Step 1: App Lock) | First-Run Setup (Step 2: Apps Lock) | Master Security Gate |
| :---: | :---: | :---: |
| <img src="audit/shots/change_d_step1_fresh.png" width="220"/> | <img src="audit/shots/change_d_fresh_setup_step1.png" width="220"/> | <img src="audit/shots/change_d_appgate_opened.png" width="220"/> |

| Home Dashboard & Controls | Protected Apps Picker | Face Verification Overlay | Fail-Closed Paused Overlay |
| :---: | :---: | :---: | :---: |
| <img src="audit/shots/change_d_home_fallback_section.png" width="200"/> | <img src="audit/shots/change_a_search_2player.png" width="200"/> | <img src="audit/shots/gate_change_b_reg1.png" width="200"/> | <img src="audit/shots/gate_change_b_reg3_paused.png" width="200"/> |

---

## 🔒 Key Features & Security Design

- **100% On-Device AI:** Face detection via Google ML Kit and 512-d embedding matching via MobileFaceNet (`ONNX Runtime`). No face photos are stored—only encrypted embeddings.
- **3.0s Continuous Protection Loop:** Actively verifies the user in front of the camera every 3 seconds, even after unlocking with a fallback PIN/Pattern.
- **Instant Stranger & Liveness Lock:** Immediately locks on unrecognized faces (`ACCESS DENIED`) or 2 consecutive eyes-closed frames (`EYES CLOSED`).
- **Fail-Closed Architecture:** If Android stops the camera foreground service, FaceGuard still blocks protected apps with a `PROTECTION PAUSED` overlay and a one-tap resume button.
- **3D Floating Glassmorphic Lock UI & Smooth Pattern Pad:** Parallax 3D perspective grid and floating holographic orbs, tactile circular PIN keypad with shake-on-error, and custom `PatternLockView` (collinear dot auto-connect, jelly-wave accept, and haptic buzz reject).
- **Secret Question Recovery & Simple 3-Step Change Lock:** Forgot your App Lock or Protected Apps PIN/Pattern? Reset it directly from the lock screen using your encrypted Security Question, or update locks in 3 clear steps.
- **Credential Isolation & Encrypted Storage:** Separate salted SHA-256 hashes for the FaceGuard entrance lock, protected-apps backup lock, and recovery answer stored in `EncryptedSharedPreferences` (AES-256-GCM) with `android:allowBackup="false"`.

---

## 🧠 Standalone Python ML Prototype

Want to test or study the core face-matching algorithm on your PC without Android? Check out [`ml_prototype/`](ml_prototype/README.md):

- Runs standalone **InsightFace (`buffalo_l`)** + **OpenCV** webcam verification every **3 seconds** using L2-normalized 512-d cosine similarity (`score > 0.5`).
- Place your own reference face photos in `ml_prototype/owner_faces/` and run `python ml_prototype/face_verify_standalone.py`.

---

## 🛠️ Build from Source (For Developers)

```bash
git clone https://github.com/PrasanthLakkojij/Face_guard_AI.git
cd Face_guard_AI
```

Open in **Android Studio** and click **Run ▶**, or build & install via Gradle with USB Debugging enabled:

```powershell
# Windows PowerShell
.\gradlew.bat installDebug
```

```bash
# macOS / Linux
./gradlew installDebug
```

---

## 🤝 Contributing (PRs Welcome!)

Contributions, bug reports, UI improvements, and feature **Pull Requests (PRs)** are always welcome!

1. **Fork** the repository
2. Create your feature branch (`git checkout -b feature/your-feature`)
3. Commit your changes (`git commit -m "Add your feature"`)
4. Push to your branch (`git push origin feature/your-feature`)
5. Open a **Pull Request** on GitHub

If you find a bug or have an idea (e.g., new device compatibility or performance tweaks), feel free to open an **Issue**!

