# PROJECT AZAD

An engine-free native Android open-world game project written in Kotlin and rendered directly with OpenGL ES 2.0.

**No Unity, Godot, Unreal Engine, or third-party game engine is used.**

## Stage 1 — foundation

- Native Android application configured for landscape play.
- Full-screen immersive game window and Android lifecycle handling.
- OpenGL ES 2.0 renderer with shader compilation and program-link checks.
- Perspective projection, depth testing, and a third-person follow camera.
- Frame-rate independent player movement with a capped frame delta.
- Separate shared game configuration and player movement controller.
- Multi-touch controls: left-side virtual joystick and independently held right-side speed boost.
- Initial 3D blockout containing ground, a road, buildings, a player placeholder, and a vehicle placeholder.
- APK workflow is manual only. APK creation is reserved for the final project stage.

## Stage 2 — character and animation

- Replaced the single-block player placeholder with an articulated low-poly humanoid assembled from 3D body parts.
- Added directional facing so the character turns toward the movement direction.
- Added procedural alternating arm and leg swings for walking and faster running.
- Added subtle body bounce while moving and a stable idle pose when standing still.
- Added separate walking/running animation cadence and movement thresholds.
- Kept the original touch controls, city blockout, vehicle placeholder, camera, and frame-rate independent movement.

## Stage 3 — streamed open-world city

- Replaced the small bounded test area with a continuous coordinate-based city.
- Player movement is no longer clamped by the old prototype map boundaries.
- The renderer streams a 5×5 neighborhood of city blocks around the player.
- Added a repeatable road grid, intersections, sidewalks, and dashed lane markings.
- Added four procedurally varied buildings per block, with different heights, palettes, roof trim, and facade windows.
- City block appearance is deterministic from grid coordinates, so revisiting an area produces the same layout.
- Increased camera draw distance to support the larger streamed neighborhood.
- Previous character animation, touch joystick, boost, camera follow, and OpenGL ES renderer are retained.

## Development rule

Each stage extends the existing code. Features from earlier stages must remain in place unless a deliberate replacement is needed and documented. Do not build an APK during intermediate stages.

## Final build

At the final release stage, run the GitHub Actions workflow manually. The release APK will be uploaded as the workflow artifact after a successful build.

This is the foundation prototype, not yet a complete open-world game.
