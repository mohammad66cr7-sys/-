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

## Stage 4 — drivable vehicle foundation

- Added a dedicated arcade-style vehicle controller with acceleration, braking, reverse, drag, steering, and speed limits.
- Added a low-poly 3D car body, cabin, wheels, headlights, and rear lights.
- Added touch interaction in the lower middle area to enter or exit the car.
- Reused the left virtual joystick for steering and throttle/reverse while driving; the right-side hold control provides a temporary speed boost.
- Switched the third-person camera to follow the vehicle while occupied.
- Preserved the on-foot character movement and animation when outside the vehicle.
- Added a basic vehicle condition value and repair hook for later damage-system expansion.

## Stage 5 — basic combat prototype

- Added a simple fictional game weapon state with a 12-round magazine, firing cadence, and automatic reload.
- Added a dedicated combat controller and four stationary practice targets.
- Added forward-cone hit detection with a maximum game range and target health.
- Added simple low-poly target models and a small weapon model for the player.
- Added a hold-to-fire touch region in the upper-right area; the lower-right area remains the vehicle/boost control zone.
- Combat is available on foot; driving controls and earlier movement, city, character, and vehicle systems remain in place.

## Development rule

Each stage extends the existing code. Features from earlier stages must remain in place unless a deliberate replacement is needed and documented. Do not build an APK during intermediate stages.

## Final build

At the final release stage, run the GitHub Actions workflow manually. The release APK will be uploaded as the workflow artifact after a successful build.

This is the foundation prototype, not yet a complete open-world game.

## Stage 6 — enemy AI prototype

- Added four roaming enemy characters with simple low-poly models.
- Enemies switch between idle, chase, and attack states based on player distance.
- Chasing enemies turn toward and move toward the player using frame-rate independent updates.
- Enemies attack at close range with a cooldown and reduce the player's prototype health value.
- Player shots can damage enemies; defeated enemies stop moving and attacking.
- Existing stationary practice targets, weapon, vehicle, streamed city, and touch controls remain available.
- This is a first-pass AI system: navigation is direct pursuit and does not yet avoid buildings or obstacles.

## Stage 7 — in-game HUD

- Added a transparent Android Canvas overlay above the OpenGL ES game surface.
- Added player health percentage and a color-changing health bar.
- Added current ammunition, magazine capacity, and reload status.
- Added remaining enemy and defeated enemy counters.
- Added on-foot/vehicle status with vehicle speed and condition.
- The overlay does not consume touch input, preserving existing multi-touch controls.
- HUD values are published as a compact snapshot from the render loop.

## Stage 8 — first story mission

- Added a reusable mission controller with explicit mission phases.
- Added the first mission, "First Contact", with a contact waypoint, a hostile-clear objective, and an extraction waypoint.
- Mission progress updates from the player's current position and the existing enemy defeat counter.
- Added a visible 3D waypoint marker for navigation objectives.
- Added mission title, current objective, completion state, and a 500-credit reward to the HUD.
- The mission runs alongside the existing city, character, vehicle, weapon, enemy AI, and touch systems.
- This is a first mission framework prototype; branching dialogue, cinematic cutscenes, stealth objectives, and persistent mission saves are reserved for later development.


## Stage 9 — navigation HUD and live minimap

- Added a compact live minimap to the existing transparent HUD without replacing earlier HUD panels.
- The minimap renders a simplified nearby street grid relative to the active player or vehicle position.
- Added a player direction arrow and a cardinal heading readout.
- Added a yellow mission waypoint marker during navigation objectives.
- Added red minimap markers for active enemies; defeated enemies disappear from the map.
- Added immutable navigation fields to the render-loop HUD snapshot so the overlay reads a consistent frame state.
- Removed an invalid duplicate snapshot accessor from the renderer while preserving the GameView snapshot accessor.
- Existing mission, combat, enemy, vehicle, movement, and touch systems remain in place.
- This is a navigation overlay prototype; it does not yet provide route planning, GPS-style turn instructions, or saved map discovery.


## Stage 10 — pause menu, local save/load, and settings

- Added a native pause menu opened with Android Back, with resume, save, load, and settings actions.
- Added local SharedPreferences storage for the player world coordinates.
- Added position restore through the OpenGL render thread.
- Added a persistent setting to show or hide the minimap.
- Earlier HUD, minimap, mission, combat, enemy AI, vehicle, and touch controls remain integrated.
- Save/load currently restores the player position only; mission progress, health, ammunition, enemies, and vehicle state are not persisted yet.
- No APK is built during this intermediate stage.


## Stage 11 — stability and release preparation

- Reworked pause-menu handling so opening the in-game menu freezes simulation through a dedicated game-paused state instead of calling the Activity lifecycle pause method.
- Pause state clears active touch inputs, preventing held movement, boost, or fire input from sticking after the menu opens.
- Kept Android lifecycle pause/resume handling separate from the in-game pause menu.
- Corrected the weapon update path so the reload/fire timer is not advanced twice during frames where a shot is not fired.
- Centered streamed city-block selection on the active gameplay position, including the vehicle while driving.
- Kept the save feature explicitly position-only; it does not claim to persist mission, combat, enemy, or vehicle state.
- Reviewed the Android entry point, renderer, HUD, controllers, manifest, and Gradle configuration for API consistency.
- No APK was built in this stage. A real Android Gradle build and device playtest remain necessary before release.

## Visual materials and rounded character details

- Added a locally generated OpenGL ES texture atlas for asphalt, concrete, plaster, glass, fabric, and painted metal; no remote asset download is required.
- Added UV coordinates to the shared cube mesh and material selection for roads, sidewalks, building facades, windows, characters, and vehicles.
- Replaced the player, enemy, and practice-target cube heads with rounded UV sphere meshes.
- Retained the engine-free Kotlin/OpenGL ES 2.0 renderer and all existing gameplay systems.
- This is a visual upgrade to the prototype blockout, not photorealistic production art: most body, vehicle, and building silhouettes still use primitive geometry and need dedicated detailed meshes and authored texture assets for a genuinely realistic finish.

## Stage 12 — rounded mesh silhouettes

- Replaced the main character's torso, arms, legs and shoes with scaled sphere meshes (ellipsoids) to remove the previous sharp box silhouettes.
- Applied the same rounded mesh approach to enemy body parts while preserving their existing animation and combat state.
- Rebuilt the vehicle's main body and cabin as rounded ellipsoid meshes; wheels, lights and smaller trim details remain separate primitives.
- Kept the procedural material atlas and all previous gameplay systems.
- This is a low-poly silhouette improvement, not photorealistic vehicle or building modeling. Building shells and several small details still use box primitives; authored high-detail assets, lighting and shadows remain future work.

## Stage 13 — city facade and vehicle detail pass

- Added framed facade windows with dark surrounds, inset glass, and projecting sills.
- Added ground-floor entrance details, doorway surround, canopy, and entrance step to generated buildings.
- Added facade pilasters, roof parapet trim, and rooftop utility housings to reduce the repeated plain-box appearance.
- Replaced the vehicle's four block-shaped wheels with rounded mesh wheels while retaining the existing vehicle controls and body details.
- Kept the streamed city generation deterministic and preserved previous gameplay features.
- This remains procedural low-poly architecture and vehicle detailing; it is not a photorealistic asset pack or a full lighting/shadow renderer.

## Stage 14 — directional lighting

- Extended cube and sphere vertex data with per-vertex surface normals.
- Added a directional diffuse light calculation in the OpenGL ES 2.0 fragment shader, with a low ambient floor so surfaces remain visible away from the key light.
- Applied the model transform to normals so the light responds to the orientation of buildings, roads, vehicles, and character meshes.
- Preserved the procedural material atlas and previous gameplay systems.
- This is basic real-time diffuse shading, not shadow mapping, physically based rendering, or photorealistic lighting. Cast shadows and advanced material response remain future improvements.

## Stage 15 — procedural street furniture

- Added repeatable low-poly street lamps at the sidewalk corners of streamed city blocks.
- Each fixture includes a metal post, base, outreach arm, lamp housing, and warm-colored lamp panel.
- Lamp placement follows the procedural block grid and remains consistent as nearby city blocks stream in and out.
- Preserved the existing roads, building details, vehicle, character, and gameplay systems.
- The lamp panels are visual fixtures; dynamic nighttime illumination and cast light pools are not implemented in this stage.


## Stage 16 — dynamic day/night cycle

- Added a smooth, repeating four-minute world lighting cycle.
- Updated sky color over time to transition between daylight, warm dawn/dusk tones, and a darker night atmosphere.
- Animated the directional light direction and ambient intensity so scene shading changes with the time of day.
- Pauses the world clock while the in-game pause menu is active.
- Preserved the existing street fixtures, procedural materials, streamed city, and gameplay systems.
- This is an atmospheric lighting cycle; lamp-based local light pools, cast shadows, and emissive window lighting remain future improvements.


## Combined visual upgrade — Stages 17–19

- Added four localized warm point-light contributions around the player's current streamed city block; their contribution fades in as the world becomes darker.
- Added flattened dark contact-shadow shapes beneath the active character or vehicle to improve grounding (these are approximations, not full cast shadows).
- Added vehicle grille, bumpers, side mirrors, and extra body trim.
- Added vertical stone corner detailing to generated building facades.
- Preserved the dynamic day/night cycle, directional shading, procedural city, and existing gameplay features.
- This bundle improves atmosphere and silhouette detail but does not yet provide physically accurate global illumination, shadow mapping, or photorealistic authored models.


## Combined gameplay-world upgrade — Stages 20–22

- Expanded the player vehicle cabin with visible tinted side windows, windshield, and rear glazing while retaining its existing driving controls.
- Added a streamed population of eight low-poly traffic cars moving along the procedural road grid; cars recycle around the active play area to keep the population local.
- Added ten sidewalk pedestrians with individual clothing colors, walking speeds, and simple bobbing animation.
- Integrated both populations with the active player/vehicle world position and pause state.
- Added live traffic and pedestrian population counts to the HUD.
- Existing mission, combat, enemy, minimap, day/night, lighting, camera, and save-position systems remain in place.
- Traffic and pedestrians currently use lightweight lane/sidewalk movement. They do not yet have full pathfinding, traffic signals, collision avoidance, crossing rules, or complex social behavior.


## Combined AI, vehicle damage, and story upgrade — Stages 23–25

- Expanded enemy pursuit with obstacle-aware steering: enemies test the direct chase step and attempt left/right detours when a generated building blocks the route.
- Added shared procedural building bounds for enemy navigation and vehicle collision checks.
- Added vehicle impact response against generated building footprints, nearby traffic cars, and pedestrians. Impacts restore the previous vehicle position, reduce condition, and apply a speed recoil.
- A vehicle at zero condition can no longer accelerate; damaged vehicles show a simple smoke cue. The existing repair hook restores condition and resets speed.
- Expanded the story from the original First Contact mission into three linked objectives: First Contact (contact, hostile clear, extraction), City Patrol (reach the district and clear a hostile), and Final Escape (reach the safehouse).
- Added cumulative story rewards: 500, 750, and 1,000 credits.
- Preserved the existing streamed city, player controls, traffic, pedestrians, minimap, HUD, combat, day/night lighting, and save-position behavior.
- Navigation is still lightweight local detour steering rather than a full A* road/building navigation mesh. Vehicle collision uses simplified 2D footprints and does not yet include detailed deformation, wheel physics, or a dedicated repair-station interaction.

## Combined persistence, audio, and performance upgrade — Stages 26–28

- Replaced position-only saves with a versioned gameplay snapshot stored locally in Android SharedPreferences.
- Save data now includes player position, facing and health; ammunition/reload state; vehicle position, heading, speed, condition and occupied state; enemy positions, health, state and attack cooldown; story mission phase, baseline and cumulative credits; practice-target damage and hit statistics; and the current day/night clock.
- Restore is dispatched onto the OpenGL render thread so gameplay controllers are restored together rather than partially updated from the Android UI thread.
- Added locally synthesized PCM sound effects for firing and vehicle impacts, plus a looping procedural engine tone whose volume follows vehicle speed. No downloaded or copyrighted audio assets are required.
- Audio playback is paused/resumed with the Android lifecycle and audio tracks are released when the activity is destroyed.
- Added distance culling for far traffic cars and pedestrians so off-screen ambient agents do not issue unnecessary draw calls.
- Reduced HUD snapshot construction to 20 updates per second while keeping simulation and rendering on the existing frame loop.
- Removed repeated traffic-list searches from the traffic update loop.
- Ambient traffic and pedestrian positions are treated as transient world activity and are not serialized; they continue as local ambient populations after loading.
- Existing story, combat, vehicle, enemy, streamed city, lighting, camera, minimap, and touch systems are retained.
- No tests were run and no APK was built in this intermediate bundle, as requested. A complete project test and the one final APK build remain reserved for the final stage.

## Stage 29 — final validation preparation

- Corrected floating-point type mismatches in the procedural PCM sound synthesis identified by the first final validation run.
- The correction keeps the generated shot, impact, and engine sound waveforms unchanged in intent while making the sample envelope and frequency calculations consistently use double precision before conversion to PCM.
- The final Android validation workflow is being rerun from the corrected source. The release APK workflow remains manual-only and will be started after validation succeeds.

## Stage 29 — final validation and APK build

- GitHub Actions validation completed successfully on the final game source: `testDebugUnitTest assembleDebug` passed (run 52959231590).
- The release build completed successfully with `gradle assembleRelease` (run 52959231714).
- The release APK was signed in CI and verified with Android `apksigner verify`.
- Uploaded installable artifact: `project-azad-final-signed-apk` (artifact ID 18327781249; SHA-256 `66efe56cdbbf1cb3aa77b4805ced55729529422b13aa8f7b3596fec84cbdf385`).
- The APK workflow has been returned to manual-only mode after the one final build.
- Validation confirms Gradle tasks, Kotlin compilation, APK packaging, signing, and signature verification. It does not replace a visual playtest on a physical Android device.
- CI generated a temporary signing key for this one-time APK. A future APK signed with a different generated key may require uninstalling this build before installing the newer one.


## Stage 30 — world collision and rendering defect repair

- Fixed a critical OpenGL sphere draw-count defect: sphere vertices contain eight floats per vertex (position, UV, and normal), but the renderer previously divided the buffer size by five. The incorrect count could make sphere draws read beyond the valid vertex data and produce corrupted geometry or unstable rendering.
- Added a shared deterministic `CityLayout` definition so collision checks use the same building centers, dimensions, and heights as the procedural city generator.
- Added player-versus-building, traffic, and pedestrian collision with axis-separated resolution, allowing the player to slide along walls instead of walking through buildings or sticking at corners.
- Reworked the on-foot follow camera to stay behind the player's current facing direction instead of using a fixed diagonal offset.
- Kept the previous vehicle, missions, combat, traffic, pedestrian, save/load, and HUD systems in the source.
- This repair pass addresses concrete engine and world-consistency defects; it does not yet turn the procedural low-poly art into GTA-level photorealistic assets. Detailed human models, authored buildings, high-quality vehicle meshes, material maps, and full gameplay/device verification remain major work.


## Stage 30 — humanoid character refinement

- Reworked the player silhouette into layered pelvis, chest, shoulder, neck, head, upper/lower arm, hand, upper/lower leg, ankle, and shoe forms.
- Added simple facial landmarks (hair cap, ears, eyes, and nose) and separated clothing/skin material colors for a more readable human figure.
- Preserved the existing movement-driven limb animation and facing direction.
- This is still procedural low-poly geometry assembled from scaled sphere meshes. It is an intermediate visual improvement, not a photorealistic scanned character or a full skeletal animation rig.
- No APK was built and no tests were run in this intermediate stage, as requested.


## Stage 31 — character mesh, weapon silhouette, and vehicle collision refinement

- Added a dedicated tapered, multi-ring anatomical mesh with smooth profile transitions for the player, enemies, and streamed pedestrians, replacing the previous sphere-only limb rendering on those character parts.
- Kept separate upper/lower limbs, clothing color regions, head landmarks, and movement-driven swing animation.
- Reworked the sidearm rendering so rigid components use box geometry rather than being distorted by the soft anatomical mesh.
- Expanded the vehicle collision footprint to sample the body corners and center, rotating those samples with the car heading.
- Increased vehicle clearance against nearby traffic and pedestrians.
- Vehicle entry is rejected when the spawn point is obstructed; exiting searches nearby side/rear positions and avoids placing the player inside a building or another agent.
- These are procedural low-poly improvements. They do not yet provide photorealistic scanned assets, a full skeletal rig, physically based materials, or a hand-authored city. Those require dedicated model/texture assets and a larger rendering upgrade.
- No APK was built and no tests were run in this intermediate stage, consistent with the project's release-only validation plan.


## Stage 32 — rigid vehicle transforms and driving-direction correction

- Rebuilt player-car and ambient-traffic sub-part placement around a shared local-to-world transform, so cabin glass, mirrors, bumpers, wheels, lamps, and trim rotate together with the vehicle instead of drifting around the world axis.
- Aligned front lighting and front/rear trim with the actual movement direction used by the vehicle and traffic controllers.
- Kept collision footprint orientation synchronized with vehicle heading.
- This stage fixes a concrete visual/logic mismatch in which vehicle details could appear detached or the car could travel with its rear facing forward.
- No APK or intermediate test run was produced. Final validation remains reserved for the final release stage.


## Stage 33 — player facing and camera alignment

- Corrected the player face and sidearm orientation to match the forward direction used by movement and the third-person camera.
- Fixed a directional mismatch where the player could move forward while the face/weapon pointed backward.
- The player, camera, and weapon now share the same local forward axis convention.
- No intermediate APK or tests were run.


## Stage 34 — city facade orientation and collision consistency

- Unified rendered building dimensions with the deterministic CityLayout footprint, removing duplicated width, depth, and height calculations.
- Corrected each building's street-facing facade to point toward its own nearest cross street. Facades no longer choose their front based on whether the world-space Z coordinate happens to be positive or negative.
- Added restrained architectural variation with shallow balconies and exterior air-conditioning units on selected building variants.
- Expanded building collision bounds to include the visible base and parapet overhang, reducing edge clipping for the player and follow camera.
- Preserved the existing streamed grid, traffic, pedestrians, missions, combat, vehicle, and touch controls.
- This remains procedural low-poly architecture; it is not photorealistic authored environment art. No tests were run and no APK was built in this intermediate stage, as requested.


## Stage 35 — oriented vehicle collision refinement

- Replaced the player vehicle's broad circular traffic collision check with a separating-axis rectangle overlap test that accounts for both cars' headings and dimensions.
- Vehicle-versus-pedestrian checks now measure distance to the nearest point on the oriented vehicle footprint, reducing false collisions around empty corner space while retaining a safety margin.
- Kept the existing building footprint samples, impact rollback, vehicle condition damage, traffic movement, and all prior gameplay systems.
- This is still simplified arcade collision, not a suspension/tire simulation or a full rigid-body physics solver. No intermediate tests were run and no APK was built; final validation and packaging remain reserved for the end of the project.


## Stage 36 — animated wheel detail

- Added four metallic radial spokes to each visible side of the player vehicle's wheels.
- Wheel spoke rotation is driven by the vehicle's signed speed, so the detail spins with forward and reverse movement and stops as the car slows.
- Kept the wheel/tire geometry, vehicle transform, steering, collision, damage, and all earlier gameplay systems intact.
- This is a procedural visual detail, not a physically simulated wheel assembly; suspension, tire deformation, and high-resolution authored rims remain future work.
- No intermediate tests were run and no APK was built. Final validation and packaging remain reserved for the end of the project.


## Stage 37 — ambient traffic wheel animation

- Extended the existing metallic spoke detail to nearby ambient traffic vehicles, not only the player-controlled car.
- Each traffic car's wheel rotation follows its signed lane speed and direction, including opposite-flow lanes.
- Added a configurable wheel-center height so the smaller traffic-car wheel geometry keeps the spokes aligned with its hub.
- Preserved the existing traffic population, vehicle transforms, and distance culling.
- This remains procedural low-poly wheel detailing; it does not simulate tire deformation, suspension, or physically based rolling contact.

## Stage 38 — pedestrian walking gait

- Added direction-aware pedestrian facing based on each sidewalk agent's travel axis and direction.
- Added alternating upper/lower leg swing and counter-swinging arms driven by the existing pedestrian animation phase.
- Retained pedestrian movement, clothing colors, head/torso rendering, and distance culling.
- The gait is a lightweight procedural animation, not motion-captured movement or a skeletal rig.

## Stage 39 — sidearm visual detailing

- Added a visible trigger guard and trigger, magazine floor plate, and rear sight to the existing rigid sidearm model.
- Kept the weapon's local orientation aligned with the player facing direction and preserved existing firing/reload gameplay.
- These additions improve the weapon silhouette but do not constitute a high-detail authored firearm asset or a physically animated slide/reload mechanism.
- No intermediate tests were run and no APK was built; final validation and packaging remain reserved for the end of the project.


## Stage 40 — enemy obstacle-aware pursuit refinement

- Replaced the fixed left/right enemy sidestep with several candidate steering angles around blocked direct pursuit.
- Candidate steps are checked at the midpoint and destination against the shared building-blocking query, then scored by remaining distance to the player with a small steering penalty.
- Enemies can select a clearer route around corners rather than always preferring the same side.
- Preserved detection/attack ranges, damage, cooldowns, health, and the existing enemy state machine.
- This is local reactive steering, not full navigation-mesh or city-scale pathfinding.

## Stage 41 — vehicle braking and steering response

- Added an explicit braking state when the driver applies throttle opposite to the vehicle's current motion.
- Rear brake lamps now brighten while the vehicle is actively braking; ordinary tail lamps retain their dimmer appearance.
- Improved steering authority at low but nonzero speed while preventing the vehicle from pivoting unrealistically when nearly stationary.
- Preserved acceleration, reverse, boost, collision rollback, vehicle damage, save/restore fields, and touch input.
- The vehicle remains an arcade handling model; tire grip, suspension, drivetrain, and rigid-body dynamics are not physically simulated.

## Stage 42 — streamed district road markings

- Added zebra-crossing markings to the currently active streamed district intersection, with the markings moving naturally as the player enters another city block.
- Kept the markings limited to the active junction to avoid adding a large number of draw calls across every streamed block.
- Preserved road layout, sidewalks, traffic, building collision footprints, and city streaming.
- These are procedural road-surface details; pedestrian crossing signals and traffic-light behavior are not yet implemented.
- No intermediate tests were run and no APK was built. Full validation and the single final APK build remain reserved for the end of the project.


## Stage 43 — combat payout and mission credit progression

- Added a persistent 75-credit reward for each newly defeated hostile, in addition to the existing mission completion rewards.
- Serialized the last rewarded defeat count with the mission token so loading a save does not pay the same defeats again.
- Older mission save tokens remain readable; their reward tracking starts safely from zero.
- Kept the three linked story mission phases, waypoints, hostile requirements, and existing completion payouts.

## Stage 44 — dawn and dusk lighting refinement

- Added a twilight blend around sunrise and sunset to soften the transition between daytime and nighttime sky colors.
- Added a small ambient-light lift during twilight while retaining the existing sun direction, street-lamp positions, and night factor.
- Kept the established 240-second day/night cycle and pause behavior.
- This is a procedural color/light refinement, not volumetric atmosphere, cloud simulation, or physically based sky rendering.

## Stage 45 — synthesized city ambience

- Added a quiet looping procedural urban ambience bed with distant low-frequency traffic-like tones.
- Ambience volume subtly increases at night and is paused with the game lifecycle; the track is released with the existing audio resources.
- Preserved synthesized weapon, impact, and engine sounds without introducing downloaded audio assets.
- This is a simple synthesized ambience layer, not recorded city sound or positional traffic audio.
- No intermediate tests were run and no APK was built; final validation and the single final APK build remain reserved for the end of the project.
