# Real Fight 24 • Camera royale

Open index.html directly for a 30-second solo tapping drill. This works offline.

## Multiplayer

Run Node 20+ with `npm start` and open http://localhost:3000 for local testing. No packages to install. Run `npm test` for automated checks. To play across phones, host this folder as one Node process with an HTTPS address and start command `npm start`. It listens on the provided PORT or 3000. Static hosting alone cannot run rooms. Plain HTTP over a LAN usually blocks camera access.

1. Pick a clear private play area away from traffic and stairs. Agree on boundaries and a stop signal. Only tag willing players, stay still for scans and avoid physical contact.
2. Create a room and share the six digits. Join with distinct names on the same server. Open My badge before starting. Print with the white margin intact or show it on a second screen. Keep the top edge up.
3. The host starts once everyone is ready. Enable the camera, line up a badge squarely inside the dashed frame and tap Tag. Try even lighting and a larger print if scanning fails. Only the decoded number is sent for a tag.
4. Hits take 25 HP and recharge in 2.5 seconds. Follow the repair prompt within 12 seconds for 25 HP. At 50 HP or less, enter the symbols backwards. Repairs have a 30-second cooldown.
5. The last minute deals double damage. Last survivor wins. After five minutes the highest HP wins, then hits break ties. Eliminated players can watch the roster. Leave and create a new room to play again.

## Prototype limits

For trusted friends. Badge photos can be reused and client actions can be simulated. No anti-cheat, accounts, location tracking or persistent storage. Rooms disappear on restart or after 30 minutes idle. Refreshing loses your session. A 45-second absence forfeits the round. The square reader expects nearly upright, centred, front-facing badges. Test lighting and camera focus on your devices before organising a match.

## Upload from the ZIP

The archive includes a Git patch with all changes after the initial README. From the extracted folder, with GitHub write access, run these commands in Terminal. They clone the existing repository into a new subfolder and preserve its README.

    git clone https://github.com/CrackerHacker451/Real-Fight-24.git repo
    cd repo
    git am ../game.patch
    git push -u origin main
