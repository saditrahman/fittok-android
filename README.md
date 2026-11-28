# FitTok Mobile

The Android Studio version of FitTok. This first mobile slice includes:

- Home dashboard with streak and workout prompt
- Calorie tracker with goal/progress summary
- Meal sections with visible food images, calories and protein
- Add-food demo interaction and delete controls
- Profile placeholder for the next mobile feature pass
- FitTok web palette: cream background, ink text, lime highlights, mint surfaces and coral accents
- Remote food-image loading with a friendly fallback tile when an image cannot load

## Current API status

The Android UI is currently running on local sample data. It is not yet authenticated against the FitTok server, so adding or deleting food only changes the current session in the app.

The existing backend does expose the calorie API used by the web client:

- `GET /api/calories/:date`
- `POST /api/calories/:date/:meal`
- `PUT /api/calories/:date/goal`
- `GET /api/calories/food-search?q=...`

Those endpoints require a FitTok bearer token. The next integration pass should add Android login/token storage and map the existing `imageUrl` field into these requests. The server-side model already supports food images.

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
