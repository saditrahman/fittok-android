# FitTok Mobile

The Android Studio version of FitTok. This first mobile slice includes:

- Home dashboard with streak and workout prompt
- Calorie tracker with goal/progress summary
- Meal sections with visible food images, calories and protein
- Add-food demo interaction and delete controls
- Profile placeholder for the next mobile feature pass
- FitTok web palette: cream background, ink text, lime highlights, mint surfaces and coral accents
- Remote food-image loading with a friendly fallback tile when an image cannot load
- Pre-upload video editor with video/audio pickers, trim range, mute/replace audio, speed, rotation, export and authenticated upload
- Workout tracker with live timer, distance, pace, steps, calories and authenticated jog-session saving
- Strava-style activity cards with share-to-system action and recent workout history

## Current API status

The Android app authenticates against the FitTok server and syncs calorie data. Video creation also exports the edited file locally before uploading it to the authenticated video endpoint.

Workout sessions use the existing `/api/workouts/jog-sessions` and `/api/workouts/sessions` endpoints.

The existing backend does expose the calorie API used by the web client:

- `GET /api/calories/:date`
- `POST /api/calories/:date/:meal`
- `PUT /api/calories/:date/goal`
- `GET /api/calories/food-search?q=...`

Those endpoints require a FitTok bearer token. The Android client stores that token locally and maps the existing `imageUrl` field into the calorie UI. The server-side model already supports food images.

## Video editor

The Create tab uses Jetpack Media3 Transformer. The edited file is exported locally first, then uploaded to `POST /api/videos/upload` with the existing editor metadata fields (`trimStart`, `trimEnd`, `muted`, and `playbackRate`). Added audio is composed into the exported video before upload. Rotation is baked into the export.

Open this folder in Android Studio and run the `app` configuration on an emulator or connected device.

## Run from a terminal

With Android Studio's bundled JDK available:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. To launch it from Android Studio, open this folder, let Gradle sync, choose an emulator/device, and press Run.

The default API is the deployed FitTok server. For a locally running server, Android Emulator uses `10.0.2.2` to reach the host machine:

```powershell
.\gradlew.bat assembleDebug -PfittokApiBaseUrl=http://10.0.2.2:5000/api/
```

## Current scope and next integration

The Android workout tracker and share cards are implemented. The existing backend and web client already have Socket.IO signaling for collaborative workout invites and WebRTC calls, but Android still needs a native WebRTC client, Socket.IO session layer, foreground call service, runtime camera/microphone permissions, and FCM or equivalent incoming-call delivery before background video calling can be considered production-ready.
