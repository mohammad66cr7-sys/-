# Character asset contract

This folder is reserved for production character assets. No cube, sphere, capsule,
or procedural mannequin is acceptable as final hero/enemy art.

## Required delivery format
- glTF 2.0 binary (.glb), with mesh, skeleton, inverse bind matrices and animations.
- Realistic human proportions, clean topology, facial features and separate material
  assignments for skin, hair, clothing, boots, gloves and equipment.
- Four-influence skinning per vertex as a mobile-friendly baseline; validate weights
  around shoulders, elbows, hips and knees.
- PBR metallic-roughness materials, authored normal maps and packed ORM textures.
- Clips: idle, walk, run, sprint, crouch, aim, fire, reload, hit reaction and death.
- LODs and compressed textures sized for Android memory and thermal constraints.
- Collision capsules are gameplay proxies only and must never be rendered as a character.

## Current implementation
CharacterRig.kt defines a 20-bone humanoid hierarchy, validates parent links and cycles,
resets to bind pose, and evaluates initial locomotion/aim transforms. It does not yet
load GLB files, skin vertices, render characters, or contain final character art.
Those require authored GLB assets and the skinning/rendering stage.
