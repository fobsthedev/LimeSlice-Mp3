# Background Download Support

This plan implements background downloading using a Foreground Service, allowing users to leave the app while their music is being processed.

## User Review Required

> [!IMPORTANT]
> The app will now require `POST_NOTIFICATIONS` permission on Android 13+ to show download progress in the notification bar.

## Proposed Changes

### Android Manifest & Permissions

#### [MODIFY] [AndroidManifest.xml](file:///home/doe/Documents/LimeSlice MP3/app/src/main/AndroidManifest.xml)
- Add `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_DATA_SYNC`, and `POST_NOTIFICATIONS` permissions.
- Register `DownloadService` with `foregroundServiceType="dataSync"`.

### Service Implementation

#### [NEW] [DownloadService.kt](file:///home/doe/Documents/LimeSlice MP3/app/src/main/java/com/example/myapplication/DownloadService.kt)
- Create a service that extends `Service`.
- Implement `onStartCommand` to handle download requests.
- Use `NotificationCompat` to show a persistent notification with a progress bar.
- Execute `YoutubeDL` in a background thread (using Coroutines).
- Send local broadcasts for progress updates.

### UI Integration

#### [MODIFY] [MainActivity.kt](file:///home/doe/Documents/LimeSlice MP3/app/src/main/java/com/example/myapplication/MainActivity.kt)
- Request `POST_NOTIFICATIONS` permission.
- Replace internal download logic with a call to `startForegroundService`.
- Implement a `BroadcastReceiver` to update the UI progress when the app is in the foreground.

## Verification Plan

### Manual Verification
1. Start a download.
2. Minimize the app.
3. Observe the progress in the notification drawer.
4. Return to the app and verify the progress bar matches the notification.
5. Verify the file is correctly saved in the Downloads folder.
