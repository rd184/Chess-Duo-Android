# Chess Duo — Android source project

Chess Duo is a native Kotlin Android project for two human players. It contains a same-device mode and a direct TCP host/guest mode intended for two phones on the same Wi-Fi network or mobile hotspot.

## Open and build

1. Extract `ChessDuo.zip` to a normal folder (for example `C:\Projects\ChessDuo`).
2. Open Android Studio → **Open** → select the extracted `ChessDuo` folder (the folder containing `settings.gradle.kts`). See `BUILDING_ON_WINDOWS.md` for your previously configured Gradle 8.9/JBR paths and detailed steps.
3. Allow Gradle Sync to finish. Internet is needed once to download Android Gradle Plugin, AndroidX, and Chesslib dependencies. Actual chess games do not require internet.
4. If Android Studio asks for a JDK, select the embedded JBR (Android Studio's bundled JDK). JDK 17 or newer is required by this project.
5. Select **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
6. When the build succeeds, click **locate** in the notification. The debug APK is normally at `app\build\outputs\apk\debug\app-debug.apk`.
7. Copy the APK to your phone, open it, and allow installation from that source if Android asks. You can also connect the phone by USB, enable Developer options → USB debugging, and press Run in Android Studio.

## Hotspot connection

1. On Phone A, enable **Mobile Hotspot** in Android Settings.
2. On Phone B, connect to Phone A's hotspot Wi-Fi.
3. Open Chess Duo on Phone A → **Hotspot Multiplayer** → **Create Game (Host)**. Keep the app open. It displays the host IP and TCP port `39876`.
4. On Phone B, open Chess Duo → **Hotspot Multiplayer** → **Join Game**. Enter the IP displayed on Phone A.
5. The host plays White and the guest plays Black. Both phones must remain on the same local network. Some Android hotspot implementations isolate connected clients; if connection fails, use ordinary Wi-Fi or a hotspot setting that allows local-device communication.

## Current implementation notes — read before relying on it

This is an initial source delivery, not a certified release. It uses Chesslib for legal move generation and board-state rules, and a host-authoritative TCP socket for move requests/state snapshots. The UI currently uses system chess glyphs, so appearance can vary by device.

The following acceptance items are **not yet complete or verified** in this source snapshot:

- SAN move notation, persistent completed-game history, captured-piece trays, clocks, draw-claim UI, threefold/fivefold claim flow, and a complete game-result/history screen.
- Agreed network undo/restart, reconnection/session-resume protocol, heartbeat/timeout policy, robust simultaneous request handling, and session authentication.
- Custom bundled chess-piece vector assets and comprehensive accessibility/landscape/tablet layout.
- Instrumented tests on physical Android devices, hotspot tests on two actual phones, and a verified release APK.

Do not treat a successful Gradle build as proof of two-phone network reliability. Test with two physical devices before using it for important games. The project deliberately does not contain a computer opponent or difficulty levels.

## Architecture

- `MainActivity`: menu, board UI, user input, and presentation state.
- `Board` from Chesslib: legal chess moves, FEN position, check/checkmate/stalemate/draw evaluation, promotion and special moves.
- TCP host: listens on port 39876, validates guest moves against the host's legal move list, and sends authoritative FEN snapshots.
- TCP guest: sends move requests and applies host snapshots.

## Build configuration

- Kotlin 2.0.21
- Android Gradle Plugin 8.7.3
- Compile SDK 35 / min SDK 26
- Chesslib 1.3.7 (resolved from JitPack)

## Visual refinement (square board and larger pieces)

The board now measures itself to a square using the smaller available dimension,
so each of its 64 cells remains square on different phone screen sizes. Board
squares use flat, edge-to-edge text surfaces instead of default Material button
insets. Chess glyphs use a larger bold serif face, ivory/dark colors, and subtle
contrasting shadows for improved visibility. These changes are limited to the
presentation layer; chess rules, player modes, and the existing host/guest TCP
code are intentionally left unchanged.
