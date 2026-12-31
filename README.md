# PROJECT AZAD

A native Android open-world action game prototype built directly with Kotlin and OpenGL ES 2.0.

**No Unity, Godot, Unreal Engine, or third-party game engine is used.**

## Prototype 0.1
- Native Android application (landscape)
- Direct OpenGL ES rendering
- Small 3D city block with roads and buildings
- Third-person player placeholder
- Touch movement on the left side; hold the right side for a speed boost
- GitHub Actions workflow to build a debug APK

## Build
Open this repository in Android Studio, or run:

```bash
gradle assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions builds the APK on pushes to the default branch or by manual workflow dispatch. Download the artifact from the workflow run.

## Roadmap
1. Camera and character controller
2. Vehicle entry, driving, and exit
3. Weapons, aiming, and health
4. Mission system and NPCs
5. Larger optimized city and mobile performance testing

This is an early playable foundation, not a finished GTA-scale game.
