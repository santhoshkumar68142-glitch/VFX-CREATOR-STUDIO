# VFX CREATOR STUDIO — Development Roadmap

## Current milestone: Native Android foundation

- [x] Confirm native Android direction.
- [x] Define Kotlin and Jetpack Compose architecture.
- [x] Add initial Android Gradle project.
- [x] Add first native Home Studio screen.
- [x] Add GitHub Actions debug build workflow.
- [x] Run and verify first Android debug build; APK artifact uploaded.
- [ ] Test installation on a physical Android device (awaiting device-side verification).

## Phase 1 — Foundation

- [x] Project creation and naming.
- [x] Persistent project metadata using SQLite.
- [ ] Media import using Android Photo Picker / Storage Access Framework.
- [ ] Project file format and recovery.
- [ ] Navigation and design system.

## Phase 2 — Core video editing

- Media playback using AndroidX Media3.
- Timeline data model and editing commands.
- Clip selection, trim, split, reorder and delete.
- Basic transform controls.
- Audio playback and synchronization.
- Initial MP4 export.

## Phase 3 — Professional editing

- Multiple tracks and overlays.
- Text and image layers.
- Keyframe model and interpolation.
- Transitions and filters.
- Color adjustments.
- Undo/redo history.

## Phase 4 — Advanced VFX

- GPU preview pipeline.
- Masks and chroma key.
- Compositing and blend modes.
- Tracking and stabilization evaluation.
- Shader-based effects.

## Phase 5 — 3D and CGI

- Select and integrate a compatible Android 3D engine.
- Scene and asset management.
- Model import.
- Materials, lighting and cameras.
- Animation and rendering.
- Evaluate feasibility of modeling and sculpting tools.

## Phase 6 — AI and simulation

- Evaluate on-device AI models.
- Captions and speech processing.
- Background removal and object assistance.
- Particle and physics effects.
- Performance and thermal testing.

## Phase 7 — Release preparation

- Functional and regression testing.
- Device compatibility testing.
- Project recovery testing.
- Export validation.
- APK signing and release documentation.

## Completion rule

A feature is complete only when its real operation, preview, project persistence and exported output have been tested. Planned or placeholder features must be labeled honestly.
