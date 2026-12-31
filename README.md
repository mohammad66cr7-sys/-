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
- **Environment:** Selective, performance-aware destruction (glass, props, cover and designated structural pieces)
- **Progression:** Campaign progression, unlocks, weapon customization, equipment, character progression, and ranks
- **Language:** Persian-first UI and subtitles
- **Vehicles:** Not planned for the initial game
- **Target package size:** Under 500 MB, treated as a design target rather than a guarantee

## Quality principles
1. No placeholder cube people or pixel-art presentation in the intended final art direction.
2. Use properly rigged humanoid characters, believable proportions, materials, lighting, and animation.
3. Build modular city assets with collision and occlusion designed for mobile.
4. Use level-of-detail, texture compression, asset streaming, and scalable graphics settings.
5. Implement destruction selectively; do not simulate every building as fully destructible.
6. Keep gameplay systems modular and add features incrementally without silently removing completed features.
7. Test on real Android hardware and profile frame time, memory, heat, and battery use.

## Technical baseline
The project uses native Android/Kotlin with OpenGL ES 2.0 as a lightweight rendering foundation. It is not a finished commercial-grade engine. The renderer is being developed incrementally and does not yet contain final production character models, authored city assets, a campaign, or complete combat systems.

## Completed milestones
- [x] Android project foundation and Gradle build workflow
- [x] OpenGL ES 2.0 rendering pipeline with shader compile/link error checks
- [x] Perspective 3D camera and reusable cube geometry
- [x] Depth testing, face culling, directional diffuse lighting, and distance fog
- [x] Procedural urban street blockout to validate camera, lighting, scale, and depth

The current city is a renderer-validation blockout made from simple geometry. It is not the final realistic city art; detailed modular assets, materials, textures, and character models are later milestones.

## Build
GitHub Actions runs Android debug compilation on pushes to `project-war` and can be started manually. The generated APK is published as a workflow artifact.

## Development roadmap
- [x] Android project foundation and build validation
- [x] Rendering architecture and 3D camera foundation
- [ ] Camera input and switchable first-/third-person controls
- [ ] Player controller and character animation
- [ ] Weapon framework, reload/recoil, and combat feedback
- [ ] Enemy AI and encounter design
- [ ] Production modular war-damaged city environment
- [ ] Selective environment destruction
- [ ] Campaign missions, dialogue, and Persian localization
- [ ] Progression, equipment, and save system
- [ ] Optimization, device testing, and release APK

## Project identity
The active source tree is **Modern Warfare**. Historical Git commits may still be visible in repository history, but the active branch files have been replaced by the new project.
