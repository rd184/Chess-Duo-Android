# Test status

No Android build or device test has been run in this environment because an Android SDK/Gradle installation is not available here. Therefore there are no claimed passing build, installation, chess-rule, or hotspot test results.

Recommended first checks after Gradle Sync:
- Build the debug APK.
- Confirm the initial position and play `e2-e4`, `e7-e5`, `g1-f3` in local mode.
- Test castling, en passant, promotion, checkmate, stalemate, repetition and draw rules using dedicated test positions before treating the app as release-ready.
- Run two physical devices through host/guest moves in both directions; then test host exit, guest exit, Wi-Fi interruption, and reconnection.
