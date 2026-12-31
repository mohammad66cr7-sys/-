# MODERN WARFARE

A new Android single-player military shooter project. The active `main` and `project-war` branches contain the clean Modern Warfare project.

## Game vision
A story-driven, realistic 3D military action shooter for Android, inspired by the pacing and presentation of modern military campaign games. The game is an original project and will use its own story, characters, maps, art, audio, and interface.

## Confirmed design
- **Working title:** Modern Warfare
- **Platform:** Android
- **Genre:** Single-player, story-driven military shooter
- **Camera:** Switchable first-person and third-person
- **World:** Large war-damaged city
- **Visual direction:** Realistic 3D within mobile GPU, memory, storage, and thermal limits
- **Playable cast:** Multiple distinct heroes
- **Weapons:** Modern firearms with detailed reload, recoil, firing, aiming, and audio feedback
- **Combat:** Responsive controls, enemy AI, cover, stealth options, and combat encounters
- **Environment:** Selective, performance-aware destruction
- **Progression:** Campaign progression, unlocks, weapon customization, equipment, character progression, and ranks
- **Language:** Persian-first UI and subtitles
- **Vehicles:** Not planned for the initial game
- **Target package size:** Under 500 MB, treated as a design target rather than a guarantee

## Non-negotiable visual and quality target
The simple geometry used in early milestones is temporary layout/debug scaffolding only. It is not acceptable as final game art. The final target requires detailed realistic 3D environments and properly rigged, proportioned characters, high-quality materials and textures, coherent terrain and road continuity, collision, camera obstruction handling, and systematic bug fixing. Do not describe a blockout as a finished realistic city. Production-quality art assets and device testing must be completed before claiming those goals are met.

## Technical baseline
The project uses native Android/Kotlin with OpenGL ES 2.0 as a lightweight rendering foundation. It is not a finished commercial-grade engine. Production assets, physically based materials, full collision/navigation, authored animation, campaign, and combat are still future milestones.

## Completed milestones
- [x] Android project foundation and Gradle build workflow
- [x] OpenGL ES 2.0 rendering pipeline with shader compile/link error checks
- [x] Perspective 3D camera and reusable geometry
- [x] Depth testing, face culling, directional diffuse lighting, and distance fog
- [x] First connected city-district layout: continuous ground, main avenue, cross streets, sidewalks, building footprint plan and basic layout validation

## Stage 20 status
Added local campaign progression with Persian military rank labels, cumulative experience points, completed-mission count, and an idempotent 500 XP reward for completing the first mission. Progression is saved with the campaign record; schema-1 saves remain readable and are upgraded on the next save. The HUD displays rank, XP, and completed missions. This is a progression foundation for the current single mission, not a multi-mission campaign, unlock tree, character customization system, or final UI/audio/art pass. No device test is claimed.

## Stage 19 status
Added a shared lightweight collision world for the current district. Player movement now uses swept substeps with axis sliding against expanded building footprints and district bounds; restored save positions are revalidated. Third-person camera boom is shortened before it crosses a building footprint. Enemy movement uses the same actor collision resolver and an A* grid waypoint fallback when direct movement is blocked. Player hitscan now checks height-aware 3D building proxy boxes, and enemy visibility uses footprint line tests. These are blockout-level collision proxies based on rectangular building footprints, not final mesh-accurate physics. Doors, debris, props and vertical geometry do not yet have complete colliders; camera collision is a 2D footprint approximation; A* is a simple grid and is not a production navmesh. No successful build, gameplay test or device test is claimed.

## Stage 18 status
Added a bounded glTF 2.0 binary (.glb) reader for embedded single-buffer files. It validates the GLB header/chunks, mesh primitive structure, accessor ranges and index bounds, then extracts CPU-side triangle positions, normals, UV0, indices, and metallic/roughness base-color factors. The loader currently supports static triangle meshes with FLOAT vertex attributes and unsigned scalar indices. It does not yet upload meshes to GLES, decode image textures, apply node transforms, render PBR lighting, or support JOINTS/WEIGHTS skinning and animation. No production GLB art files are included, so the visible cube blockouts remain temporary. This is an asset-ingestion foundation, not a visual upgrade or completed realistic model pipeline. No successful build or device test is claimed.

## Current city milestone status
The current district is a structural prototype made from simple geometry to establish scale and connected street layout. It is not the final realistic city. Textured building facades, detailed architecture, terrain materials, props, rubble, interiors, collision meshes and camera/character navigation remain to be built and tested.

## Stage 17 status
Integrated two initial enemy actors into the district. Each actor uses the existing enemy decision state machine for patrol, player detection, engagement, movement decisions and retreat/death states. The renderer updates moving collision targets so the player's hitscan weapon can damage them; enemy attacks reduce player health, and the HUD displays the remaining enemy count. A basic sampled building-footprint visibility check prevents some attacks through building blocks. Enemy movement currently uses bounded direct movement, not a navmesh or robust obstacle avoidance. Enemy bodies are temporary cube-based blockouts solely to make encounters visible; they are not realistic character models, and authored skinned GLB models, proper animation, weapons, hit reactions and detailed collision are still required. No successful build or device test is claimed.

## Stage 16 status
Connected the existing weapon controller to Android HUD actions. The HUD now exposes fire and reload controls and shows magazine/reserve counts. Accepted shots consume ammunition, use the existing hitscan combat resolver, apply recoil to the camera-look input, and request the optional rifle-fire/dry-fire/reload sounds. The existing ammo-cache interaction now adds rounds to the weapon reserve as well. Weapon magazine and reserve counts are included in the local save record. Combat targets can be registered through the renderer API, but no enemy encounter is spawned or rendered by this milestone; until Stage 17 adds visible enemies, shots have no target to hit. Weapon rendering is not implemented yet, and sound playback remains silent until actual OGG assets are supplied. No successful CI/build or device test is claimed.

## Stage 15 status
A versioned local campaign save slot now stores player position and view orientation, first-/third-person camera mode, health, reserve ammunition, equipment charges, cover state, world-object pickup/door state, and the active first-mission index/status. The renderer restores the record when its GL surface is created, and the activity requests a synchronous save on pause before pausing the surface. The record is encoded as one JSON value in Android SharedPreferences and committed atomically; malformed or unsupported-schema records are ignored and the game starts from defaults. This is a single local save slot only: weapon magazine/reload state, destruction debris/building damage, radio queue, multiple profiles, cloud sync, and explicit save-slot UI are not persisted. No runtime/device test has yet validated lifecycle behavior.

## Stage 14 status
A Persian radio controller now presents command dialogue and operational updates. The first briefing is shown when the renderer starts; reaching the rally point and collecting the specified supply cache trigger follow-up commander messages, while mission completion/failure produces corresponding radio lines. Warning and critical message APIs are available for later encounter scripting. The HUD displays the active speaker and subtitle with priority styling. This is text-based radio presentation only: no recorded voice acting, radio filtering, spatial audio, branching dialogue choices, subtitle localization options, or authored mission cutscenes are included yet.

## Stage 13 status
A deterministic campaign mission controller now defines the first Persian mission, «عملیات سپیده‌دم», with ordered rally-point, supply-cache interaction, and extraction objectives. Player position automatically advances location objectives, and the interaction system reports the matching supply-cache interaction. The HUD displays the mission title and current objective/status. Elimination events and mission failure APIs are exposed for later combat/encounter integration; no enemy-elimination objective is currently active because combat targets are not yet connected to campaign scripting. Mission progress is in-memory only and does not persist across app restarts.

## Stage 12 status
A Persian HUD overlay now displays player health with a bar, reserve ammunition, equipment charges, cover state, contextual nearby-object prompts and interaction feedback. The on-screen interaction button invokes the world interaction system, while a lightweight refresh loop updates proximity prompts and supplies. The overlay is a native Android Canvas view layered over the OpenGL surface. It is an initial functional HUD, not a final visual design; weapon magazine synchronization, minimap, reticle, accessibility scaling and device layout testing remain future work.

## Stage 11 status
A proximity-based interaction layer defines ammunition, medical and equipment caches, a cover position, and a door. It exposes nearest-object detection, one-shot pickups, health/ammo/equipment counters, cover toggling, and door state changes through renderer APIs. Simple colored geometry marks these objects in the current prototype district. This is not yet a finished interaction HUD or production art: the player-facing interaction button, inventory UI, weapon-ammo synchronization, cover movement/aim behavior, door collision/navigation updates, persistence and authored assets remain outstanding.

## Stage 10 status
A bounded destruction-state system tracks building integrity and individual facade window health, accepts direct damage and radial explosion damage, and emits capped deterministic debris with simple gravity and lifetime updates. The renderer hides destroyed building shells and broken front-facing window panes and draws debris pieces. This is a foundation only: weapon/explosion input does not yet call these hooks, there are no fracture meshes or glass-shard effects, and debris collision, dust, sound, persistence and device performance testing remain outstanding. Building damage removes the full shell only when health reaches zero; partial structural damage is not yet represented visually.

## Stage 9 status
The existing humanoid skeleton pose evaluator is now driven by player movement through an animation controller that selects idle, walk, and run states and updates procedural joint pose data. An Android SoundPool sound bank now supports optional authored OGG assets for footsteps, rifle fire, reload and dry-fire cues; missing assets are skipped safely. No character mesh is currently rendered or GPU-skinned, and no audio files have been authored or bundled yet, so this milestone adds animation/audio integration infrastructure rather than visible character animation or audible finished effects. Authored animation clips, GLB skinning, weapon/hand animation, event timing, mix/attenuation and device tuning remain outstanding.

## Stage 8 status
A touch-driven player controller now provides left-side virtual movement input, right-side camera look, and tap-to-switch first-/third-person views. Movement uses a capsule-like horizontal radius against the current city building footprints and stays within the prototype district bounds. This is an initial control/collision layer only: there is no full physics engine, terrain/prop collision, camera wall-avoidance solver, UI joystick artwork, crouch/jump, or device-tested tuning yet.

## Stage 7 status
Enemy AI now emits deterministic decisions for patrol routes, hearing/noise investigation, visible-player engagement, cover selection, low-health retreat, and fire/reload requests. A navigation interface gates destinations, but no navmesh or movement solver is implemented yet. AI is not yet connected to rendered characters, perception raycasts, weapons, animation, or mission encounters.

## Build
GitHub Actions runs Android debug compilation on pushes to `project-war` and can be started manually. The generated APK is published as a workflow artifact.

## Development roadmap
- [x] Android project foundation and build validation
- [x] Rendering architecture and 3D camera foundation
- [x] Connected city-district ground, road and footprint layout
- [x] Proximity world interaction foundation: pickups, supply counters, cover toggle and door state
- [x] Initial Persian gameplay HUD: health, supplies, cover state, contextual prompt and interaction button
- [ ] Detailed textured modular city art and terrain materials
- [x] Initial building-footprint collision, third-person camera obstruction and grid A* enemy waypoints (proxy geometry only)\n- [ ] Full physics, mesh-accurate collision, door/prop/debris colliders and production navigation
- [x] Initial touch camera input and switchable first-/third-person controls
- [x] Initial player movement and building-footprint collision checks
- [x] Humanoid skeleton/rig data model and initial locomotion/aim pose evaluator (no visible model yet)
- [ ] Authored realistic GLB character models, GPU skinning, materials and production animation clips
- [x] Player movement-driven procedural humanoid rig pose controller (pose data only; no rendered skinned model)
- [ ] Weapon and environment GLB models, texture decoding, GLES mesh upload and PBR material rendering
- [x] Weapon definitions, ammo/reload state machine and recoil state foundation
- [x] Hitscan combat foundation and initial enemy encounter integration
- [x] Optional Android SoundPool audio bank and asset contract (sound files not yet bundled)
- [x] Enemy AI decision foundation and initial encounter integration
- [x] Initial bounded building/window damage state and debris rendering foundation
- [x] Initial campaign mission progression and Persian objective HUD
- [x] Initial Persian radio briefing and HUD subtitles (text only)
- [x] Initial versioned local campaign save/load
- [ ] Optimization, device testing, and release APK

## Project identity
The active source tree is **Modern Warfare**. Historical Git commits may still be visible in repository history, but the active branch files have been replaced by the new project.
