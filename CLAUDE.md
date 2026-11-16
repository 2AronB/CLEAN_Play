# CLEAN Play — Claude Code entry point

@AGENTS.md

Start every session by reading docs/CONTINUE.md. Build, test and lint with:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
```

Use an emulator for smoke tests; never install on or clear data from the owner's
phone yourself. Real two-phone checks are the owner's (docs/TEST-S1.md, docs/TEST-S2.md).
