# Android Permissions — Aether Files

Aether Files declares only permissions required for core file management, background audio playback, and biometric Safe Folder protection (`app/src/main/AndroidManifest.xml`).

---

## 1. Storage Permissions (API-Level Scoped)

| Permission | API Scope | Purpose | Runtime Flow |
| --- | --- | --- | --- |
| `READ_EXTERNAL_STORAGE` | `maxSdkVersion="32"` | Browse media & files on Android 7.0–12L | Requested dynamically via `ActivityResultContracts.RequestMultiplePermissions()` |
| `WRITE_EXTERNAL_STORAGE` | `maxSdkVersion="29"` | Legacy shared-storage file operations on Android 7.0–10 | Requested on Android ≤ 10 when modifying shared storage |
| `READ_MEDIA_IMAGES` | Android 13+ (API 33+) | Index and preview local images | Requested dynamically with partial-access fallback |
| `READ_MEDIA_VIDEO` | Android 13+ (API 33+) | Index and play local videos | Requested dynamically with partial-access fallback |
| `READ_MEDIA_AUDIO` | Android 13+ (API 33+) | Index and play local audio tracks | Requested dynamically |
| `READ_MEDIA_VISUAL_USER_SELECTED` | Android 14+ (API 34+) | Honor user-selected partial photo/video access cleanly | Handled in `StoragePermissionManager` with "Manage Access" & SAF picker |
| **Storage Access Framework (SAF)** | All APIs | Authorize arbitrary folders (`Download`, `Documents`, SD cards) without requesting `MANAGE_EXTERNAL_STORAGE` | `ActivityResultContracts.OpenDocumentTree` + `takePersistableUriPermission()` |

> **Zero `MANAGE_EXTERNAL_STORAGE`**: Aether Files intentionally avoids `MANAGE_EXTERNAL_STORAGE` ("All Files Access") to stay compliant with Google Play Developer Program policies, relying instead on scoped media permissions + user-authorized SAF directory trees.

---

## 2. Playback, Notification & Vault Permissions

| Permission | Type | Purpose |
| --- | --- | --- |
| `POST_NOTIFICATIONS` | Runtime (Android 13+) | Display persistent Media3 playback controls notification from `AudioPlaybackService` |
| `FOREGROUND_SERVICE` | Install-time | Allow `AudioPlaybackService` (`MediaSessionService`) to keep audio playing in the background |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Install-time (Android 14+) | Required foreground service subtype for `mediaPlayback` |
| `USE_BIOMETRIC` | Install-time | Allow `BiometricPrompt` authentication for Safe Folder unlock |

---

## 3. Permissions Explicitly NOT Requested

- **`RECORD_AUDIO`**: Not needed or declared — the audio visualizer uses ExoPlayer's `PcmVisualizerAudioProcessor` directly on decoded PCM audio buffers.
- **`INTERNET`**: Not declared — Aether Files operates 100% offline/locally with zero cloud uploads or analytics calls.
- **`CAMERA`, `ACCESS_FINE_LOCATION`, `READ_CONTACTS`**: Not needed and not requested.
