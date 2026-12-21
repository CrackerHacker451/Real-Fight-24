# Real Fight 24 for Android

Open this android folder in Android Studio. Install SDK 35 and select JDK 17 for Gradle. Use Gradle 8.9. The source archive includes Gradle settings but no wrapper binary. If Studio asks for a local distribution, select Gradle 8.9 or run `gradle wrapper --gradle-version 8.9` here using an installed Gradle 8.9. Sync, select a physical Android 8+ device with USB debugging and press Run.

Alternatively, after committing the project including .github/workflows/android.yml to GitHub's default branch, open Actions → Android debug APK → Run workflow. Download and unzip the artifact from a successful run. It is a debug build for testing.

## One phone, no server

Open targets.html on a laptop or print the two targets. On the phone select Camera drill and grant camera access. Stand still, hold the phone level and centre one complete square inside the dashed box. Tap Tag badge and alternate A and B. The first valid scan starts 30 seconds. The app saves the best score locally.

## Two to 24 phones

Run the included Node server from the repository root with npm start behind HTTPS on a single instance. Use the same HTTPS origin on all phones. Do not append /game. There is no hosted service bundled with the app. The backend also serves the original web client.

Create a room, share the six digits, then have each participant join and use Show my badge. Screenshot and print each badge upright or display it on another device before the host starts. Only scan badges of consenting players. Avoid contact, roads and obstacles. Each tag costs 25 health, doubling in the final minute. Repair by repeating or reversing the sequence within 12 seconds. At zero health you spectate. See ../PLAY.md for scoring and limitations.

For trusted groups only. No photo, microphone or GPS data is sent to the server. The app transmits the decoded badge number and game actions. Static badges can be copied. Room state is lost on server restart. Closing the activity loses the session and 45 seconds disconnected forfeits the match.

## Add to an existing checkout

The ZIP also contains android.patch at the root. From a clean checkout of the web version use git am with the path to that file, then git push origin main. The patch only adds the Android project and manual build workflow.
