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

## Stage 18 loader status
`GltfAssetPipeline.kt` now reads embedded-buffer GLB 2.0 files from
`assets/models/`. It validates container chunks, accessors and triangle indices,
and extracts static POSITION, optional NORMAL/TEXCOORD_0, indices, and base-color /
metallic / roughness factors into CPU-side mesh records.

## Not yet supported
The current loader is intentionally limited to static triangle geometry. It does not
yet upload meshes to OpenGL ES, decode external or embedded image textures, apply
scene-node transforms, implement full PBR shading, or process JOINTS_0 / WEIGHTS_0,
inverse-bind matrices, skinning, or animation clips. Do not place a skinned production
character here and assume it will render correctly until those systems are implemented.

## Current character implementation
CharacterRig.kt defines a 20-bone humanoid hierarchy, validates parent links and cycles,
resets to bind pose, and evaluates initial locomotion/aim transforms. The renderer still
uses temporary blockout geometry for enemies. No final character art is included yet.
