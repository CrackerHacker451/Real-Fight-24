# Real Fight 24 • Android

Open android/ in Android Studio with SDK 35 and JDK 17. Sync Gradle and run on Android 8 or newer. From this directory, `bash gradlew assembleDebug` generates app/build/outputs/apk/debug/app-debug.apk. GitHub Actions also uploads a debug APK on pull requests.

## Quick play

Start with Target Rush. Tap the moving core for 30 seconds. Misses break the streak. The input cooldown is 180 ms. In Drone Survival, survive for 60 seconds. A red ring warns of an incoming attack. Destroy that drone or activate the shield just before the ring closes. Each unblocked attack removes 15 HP. The shield lasts 1.15 seconds and recharges every 4.8 seconds. Every six eliminations advances the wave.

Both games run locally. The optional camera supplies the background. Drones are screen-space targets, with no person detection or tracking. Play standing still in a clear private area. Leaving the foreground pauses offline time. Best scores are saved separately on the phone.

## Multiplayer

Run the Node server from the project root behind HTTPS. All phones need the same HTTPS origin without /game. Use different call signs. Create a room, share the six digits and start after everyone joins. Multiplayer continues in the background and disconnects after 45 seconds without updates.

- For virtual tags, swipe through rivals, select one, then press Fire or tap the preview. Selecting alone never fires.
- For physical tags, display or print a screenshot of each lobby badge. Keep the badge upright, centre it in the camera and press Scan physical badge. Only scan consenting players. Both input methods are available in the same match, so agree on rules before playing.
- A repair requires five symbols in order or reversed as prompted. Scoring counts hits. Elimination at zero HP switches to spectator mode.

Camera frames stay on the device. The server receives badge IDs and actions. Use trusted groups because the server cannot prove which input method was used. The app does not include a hosted multiplayer service.

## Phone smoke test

Try permission denial, a full round, pause/resume and replay. Check two devices for target selection, physical scans, cooldown and spectator transitions. CI runs Java logic checks, synthetic scanner checks and Node tests and assembles a debug APK. Those checks do not exercise a real camera.
