# DoorVaani - Open Dialer (Sangam Design System)

Native Android app (Kotlin + Jetpack Compose) implementing the DoorVaani PRD with high fidelity to Stitch goldens.

Targeted at Android 17 / API 37 for Vivo X200T on OriginOS 7, with Google Play target-SDK, permission, backup, and cleartext requirements.

## Features (Phases 1-3 complete as prototype)
- Full call experience (simulated): DialPad with T9 suggestions, Incoming, Active Call with 8-hex controls, in-call keypad, Bluetooth route, add/merge conference stubs, PulseRing.
- Recents list with missed/incoming/outgoing filters, live updates after each call, and weekly flow counted from completed calls.
- Contacts: search, add, detail, favorite, call, and SMS.
- Local-first E2EE Knowledge Vault with date-grouped records, Secure/Internal badges, playback, delete, backup/restore from the last encrypted snapshot, journal export.
- Advanced Focus: Dharma Mode (UI quieting + mantra dialog), Vastu Dialing (aligned recents + calendar insert).
- Premium on-device AI insights (local generator for themes/mantras/summaries).
- Community Shield: threat gauge, number lookup, report/unblock spam, federation.
- Persisted settings, auto-record for trusted contacts, English + Hindi.
- Custom shaders (mandala/yantra from GLSL ports), Architectural design system tokens.
- Optimizations: LazyColumn with keys, frame-synced shaders, semantics/a11y.

## Build the APK

### Recommended: Android Studio (easiest, handles everything)
1. Install latest Android Studio.
2. Open this `DoorVaaniAndroid` folder.
3. Let Gradle sync complete (it will download Gradle + Android SDK if needed).
4. Go to menu: **Build > Build Bundle(s)/APK(s) > Build APK(s)**.
5. After success, click the "locate" link in the build notification.

The debug APK will be at:
`app/build/outputs/apk/debug/app-debug.apk`

### Command line (PowerShell on Windows)
First, generate the Gradle wrapper (requires Gradle installed globally, or use AS above):

```powershell
cd "D:\Door Vaani\DoorVaaniAndroid"
gradle wrapper
```

Then build:

```powershell
cd "D:\Door Vaani\DoorVaaniAndroid"
.\gradlew clean assembleDebug
```

APK location:
`app\build\outputs\apk\debug\app-debug.apk`

## Run & Test
- Install the APK on emulator or device (API 26+, including Vivo X200T / OriginOS 7).
- JVM tests (unit, repository API, vault integration, Robolectric UI, X200T layout):
  ```bash
  ./gradlew testDebugUnitTest
  ```
- On OriginOS 7, allow Autostart and unrestricted battery use from Settings if background calls or recordings stop.
- Contacts, microphone, and call placement stay on device. Vault files are excluded from backup, and playback does not show decrypted audio on screen.
- Instrumented UI tests on a device/emulator:
  ```bash
  ./gradlew connectedDebugAndroidTest
  ```
- Test key flows:
  - Home → Vastu toggle → tap hint for calendar suggestion + "Add to Calendar".
  - Home → Simulate incoming call → accept or decline.
  - Dial or Contacts → call → record in Active Call → end → Vault and Recents update.
  - Contacts → Add contact → open detail → call or message.
  - Settings → toggle themes, auto-record, sync, federation. Vault and Shield are reachable from Settings.
  - Change device language to Hindi for full localization.

## Notes
- This is a high-fidelity prototype. Real telephony, audio recording, and on-device ML are stubbed for demo (per PRD phases).
- All UI matches Stitch goldens + DESIGN.md tokens (8px rhythm, ArchitecturalCard, shaders, hex controls, etc.).
- See `implementation-notes.md` (in parent folder) for full history, fidelity notes, and Phase details.

Built following the MultiAgent Prompt + PRD.

For issues or to extend (real Calendar provider, STT hook, etc.), share build logs or describe what you need.