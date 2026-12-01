# DisciplineX — Native Android

DisciplineX is an Android discipline app built around alarms and exercise challenges. When an alarm rings, a challenge can keep the app lock active until you complete the task or the time limit expires. Exercise repetitions can be counted with the camera; Walking can use a step check.

> **Important:** DisciplineX is a self-discipline tool, not a security product. Android, device manufacturers, and user-granted permissions limit what any app lock can enforce. Read [Known limitations](#known-limitations) before relying on it.

## Features

- Create alarms with repeat schedules, labels, exercise types, targets, and time limits.
- Complete exercise challenges, including camera-based rep counting for supported exercises.
- Track streaks, challenge history, statistics, and achievements (12 badges, see [Achievements](#achievements)).
- Configure appearance and language (English or Tamil), alarm sound, and vibration.
- Manage allowed apps and review the permissions needed by the app lock.
- Use emergency-unlock and uninstall-protection flows when configured.
- A phone-style alarm screen with a **Start** button and a **slide to stop** control, and a full-screen **Task Completed!** page with an **Unlock phone** button.
- Review in-app explanations from the information buttons and **Settings → About → How DisciplineX Works**.

## How a challenge works

1. Create an alarm and choose its schedule and challenge.
2. When it rings, the challenge starts and the app lock is enabled.
3. Complete the challenge before the time limit to finish the session.
4. If the time limit expires, the challenge is recorded as missed and the lock behavior follows the configured rules.
5. During a challenge, leaving the app is subject to the away-time rule. Emergency-unlock options are available for recovery as described in the app.

### The 2-hour rule

When any alarm is due to ring within the next 2 hours, the following are locked so they cannot be changed at the last minute:

- editing, switching off or deleting that alarm;
- the **Allowed apps** list;
- the uninstall **Password** (it stays hidden and cannot be used, and uninstall / protection switch-off stays blocked).

The same locks apply while a challenge is pending or missed. The exact behavior is explained in the app.

### The alarm screen

When an alarm rings, a clean white full-screen page shows a big black clock, the alarm label (if you set one) and the exercise. **Start** (orange) opens the challenge. **Slide to stop** only stops the sound, exactly like the old Dismiss button: the time limit keeps running and the apps stay locked.

When the challenge is finished, a **Task Completed!** page appears with an **Unlock phone** button that unlocks the phone and returns to Home.

## Achievements

Badges unlock only from real, stored activity. Colors use the app palette (orange, white, black, green).

| Badge group | Goals |
| --- | --- |
| Streak (best streak) | 3, 7, 14, 30, 50, 100 days |
| Finished challenges | 1, 50, 100, 250 |
| Total repetitions | 500, 1000 |

Open **Stats → Achievements** to see each badge, its requirement and your progress.

## App lock and permissions

The app lock uses an Android Accessibility Service to detect which app is in the foreground. It needs the permissions and system settings requested during setup. Some features also rely on camera, activity recognition/step counting, notifications, alarms, and background execution.

On Android 13 and later, Android may require you to allow restricted settings for an app installed outside Google Play before enabling its Accessibility Service. Some manufacturers also restrict background apps; if alarms do not fire reliably, review the device's battery and auto-start settings for DisciplineX.

Only enable the permissions needed for features you intend to use. The app explains its permission requirements in Settings.

## Known limitations

- Accessibility-based app locking is not tamper-proof. ADB, root access, Safe mode, forceful device-management tools, or manufacturer behavior may bypass or disable it.
- Uninstall protection depends on enabling the app's device-admin protection. It does not prevent removal in every device or recovery scenario.
- If the phone is powered off at alarm time, the alarm cannot ring.
- Background execution and exact alarm behavior vary by Android version and device manufacturer.
- Camera-based repetition counting can be inaccurate and may be fooled; it is intended for personal accountability, not security or medical use.
- Some permissions and special-use foreground-service declarations may require additional review if distributing through Google Play.

## Build

This repository does not include the Gradle wrapper. The checked-in Codemagic workflow generates it and builds a signed release APK.

1. Connect the repository to Codemagic.
2. Add the Android release keystore in Codemagic with the reference name `dx_release_key`.
3. Run the `disciplinex-android` workflow.
4. Download the APK from the build artifacts and install it on a test device.

The release signing key is not stored in this repository. Keep a secure backup of the keystore and its credentials; losing them can prevent updates from being installed over an existing release.

The workflow also invokes `testDebugUnitTest`, but that step is configured not to fail the overall workflow if tests fail. Review its output separately rather than treating a successful APK build as proof that all tests passed.

## Project structure

- `app/src/main/java/com/muthu/disciplinex/alarm/` — alarm scheduling, ringing, and foreground service
- `app/src/main/java/com/muthu/disciplinex/data/` — persisted app and challenge data
- `app/src/main/java/com/muthu/disciplinex/domain/` — statistics and achievements
- `app/src/main/java/com/muthu/disciplinex/lock/` — accessibility app lock and uninstall protection
- `app/src/main/java/com/muthu/disciplinex/pose/` — camera preview and pose-based exercise counting
- `app/src/main/java/com/muthu/disciplinex/ui/` — Jetpack Compose screens
- `app/src/main/res/` — Android resources and app configuration

## Troubleshooting

- **Alarm did not ring:** Check notification/alarm permissions, battery restrictions, auto-start settings, and whether the device was powered on.
- **App lock is unavailable:** Complete onboarding and enable the Accessibility Service and any other required permissions in Android Settings.
- **Android blocks enabling Accessibility:** On Android 13+, open the app's system settings and allow restricted settings if Android presents that option.
- **Release signing fails:** Confirm the `dx_release_key` keystore is configured in Codemagic and its alias/passwords are valid.

For device-specific behavior, include your Android version, device model, steps to reproduce, and relevant build log when reporting a problem. Never include keystore files, passwords, or other secrets in an issue.
