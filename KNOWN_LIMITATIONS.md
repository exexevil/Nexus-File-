# Known Limitations & Platform Constraints

## 1. Android Scoped Storage & `/Android/data` / `/Android/obb` Boundaries
- Even when the user grants `MANAGE_EXTERNAL_STORAGE` ("All Files Access") on Android 11+ (API 30+), Android continues to restrict direct filesystem access to `/Android/data` and `/Android/obb`. Aether Files explicitly avoids forced bypass tricks and recommends authorizing specific directories via Android's Storage Access Framework (`OpenDocumentTree`) when supported by the OS.
- When the user declines `MANAGE_EXTERNAL_STORAGE` and grants partial or scoped media permissions, non-media files outside app-private storage are accessed via persisted SAF folder trees (`takePersistableUriPermission`), which can be viewed and revoked in **Settings → Storage & Access**.
- On Android 11+, deleting or moving MediaStore files not owned by Aether Files may prompt the Android OS system consent sheet (`MediaStore.createTrashRequest` / `createDeleteRequest`) via `RecoverableSecurityException` or batch request APIs.

## 2. Safe Folder Encryption & PIN Recovery
- Safe Folder keys live in Android Keystore (`AES/GCM/NoPadding`, `256-bit`) and encrypted blobs live in `context.noBackupFilesDir/safe_vault`.
- **No PIN Recovery Backdoor**: Because encryption is strictly local and zero-cloud, forgetting the Safe Folder PIN (when biometrics are disabled or unavailable), clearing app storage, or uninstalling Aether Files permanently renders Safe Folder contents unrecoverable. This is disclosed inside the Safe Folder security info dialog.
- **Robolectric Testing Note**: On host Robolectric JVM tests (which lack an Android hardware Keystore daemon), `SafeFolderCryptoManager` seamlessly falls back to an app-scoped software AES-256-GCM test key only when `AndroidKeyStore` is unavailable; on real Android devices, hardware/Keystore `AndroidKeyStore` is always used.

## 3. Hardware Audio Effects & Visualizer Coverage
- `AudioEffectController` attaches `Equalizer`, `BassBoost`, and `Virtualizer` to ExoPlayer's `audioSessionId`. Availability and band ranges depend on the device's OEM audio HAL; some emulators or low-end devices may reject specific effect instances gracefully without crashing playback.
- `PcmVisualizerAudioProcessor` processes PCM-16 decoded buffers directly inside ExoPlayer's pipeline (supporting MP3, AAC, FLAC, WAV, OGG, etc. decoded to PCM), without supporting compressed offload passthrough visualization.

## 4. Verification Environment Limits
- **No Physical Device / ADB / Emulator in Build Container**: Instrumented Android tests (`:benchmark:connectedDebugAndroidTest`), hardware `JankStats` GPU frame timings, `StartupBenchmark`, real Android `MediaMetadataRetriever` video frame decoding, `MANAGE_EXTERNAL_STORAGE` OS system settings toggle, `BiometricPrompt` UI sheets, Picture-in-Picture transitions, and MediaStore OS deletion consent sheets could not be executed in this container and require a physical Android device or KVM-capable GitHub Actions / local emulator.
- **Release Signing**: `app/build.gradle.kts` `release` signingConfig reads `KEYSTORE_PATH`, `STORE_PASSWORD`, and `KEY_PASSWORD` from environment variables. Release APK/AAB signing requires supplying your upload keystore credentials; the included GitHub Actions CI builds and uploads the signed `app-debug.apk`.
