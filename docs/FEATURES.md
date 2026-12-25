# VFX CREATOR STUDIO — Master Feature Inventory

This document tracks the intended product scope. A listed feature is a requirement, not a claim that it has already been implemented.

## Home Studio and Projects
- [ ] Create, rename, duplicate and delete projects.
- [ ] Recent projects and templates.
- [ ] Media library and asset organization.
- [ ] Autosave, recovery and backup.
- [ ] Project settings and aspect ratios.

## Video Editing
- [ ] Video and image import.
- [ ] Multi-track timeline.
- [ ] Trim, split, merge, reorder and duplicate.
- [ ] Crop, rotate, flip and transform.
- [ ] Reverse and freeze frame.
- [ ] Speed controls and speed curves.
- [ ] Audio extraction.
- [ ] Picture-in-picture and overlays.
- [ ] Undo and redo.

## Transitions, Filters and Effects
- [ ] Fade, dissolve, wipe, slide and zoom transitions.
- [ ] Transition duration and easing.
- [ ] Filter presets and custom intensity.
- [ ] Blur, glow, grain, vignette and distortion.
- [ ] Glitch, light leaks and motion effects.
- [ ] Effect stacking and keyframing.

## Text and Graphics
- [ ] Titles and typography.
- [ ] Font, size, color, spacing and alignment.
- [ ] Stroke, shadow and background.
- [ ] Animated text and captions.
- [ ] Stickers, shapes, logos and watermarks.
- [ ] Custom PNG and SVG assets.

## Advanced VFX
- [ ] Layer compositing and blend modes.
- [ ] Rectangle, ellipse, linear and custom masks.
- [ ] Feather, expansion and mask animation.
- [ ] Chroma key and spill suppression.
- [ ] Rotoscoping feasibility.
- [ ] Point, object and planar tracking evaluation.
- [ ] Stabilization.
- [ ] GPU shader effects.

## Motion Graphics
- [ ] Position, scale, rotation and opacity keyframes.
- [ ] Easing and interpolation.
- [ ] Bezier graph editor.
- [ ] Logo and shape animation.
- [ ] Reusable motion presets.

## 3D and CGI
- [ ] 3D model import.
- [ ] Scene viewport.
- [ ] Mesh editing feasibility.
- [ ] Materials and textures.
- [ ] Lighting and cameras.
- [ ] Rigging and animation.
- [ ] 3D rendering.
- [ ] Sculpting and simulation feasibility.

## Audio Studio
- [ ] Multiple audio tracks.
- [ ] Voice recording.
- [ ] Trim, split and volume control.
- [ ] Fade and automation.
- [ ] Waveform display.
- [ ] Equalizer and noise reduction evaluation.
- [ ] Sound effects and synchronization.

## Color Grading
- [ ] Exposure, contrast and saturation.
- [ ] Temperature and tint.
- [ ] Highlights, shadows, whites and blacks.
- [ ] HSL controls.
- [ ] RGB curves.
- [ ] Color wheels.
- [ ] LUT import and application.
- [ ] Before/after comparison.

## AI Creative Tools
- [ ] Speech-to-text captions.
- [ ] Text-to-speech evaluation.
- [ ] Background removal.
- [ ] Object detection and tracking assistance.
- [ ] Image and video enhancement evaluation.
- [ ] Local-first model evaluation.

## Simulation and Effects
- [ ] Particle systems.
- [ ] Fire, smoke, rain, snow and sparks.
- [ ] Water and fluid simulation feasibility.
- [ ] Physics and collision.
- [ ] Cloth and other advanced simulations.

## Export Center
- [ ] MP4 export.
- [ ] Supported resolution and frame-rate choices.
- [ ] Bitrate and quality controls.
- [ ] Supported video and audio codecs.
- [ ] Progress, cancellation and error reporting.
- [ ] Output validation and file management.

## Product quality requirements
- [ ] Real functionality; no fake controls.
- [ ] Non-destructive editing wherever possible.
- [ ] Save and reopen projects reliably.
- [ ] Preview and export consistency.
- [ ] Device capability detection.
- [ ] Memory, battery and thermal awareness.
- [ ] Clear errors for unsupported operations.


## Implementation status — current development batch

Implemented foundations:
- [x] Persistent track records for video, audio, text, graphics, effects and 3D track types.
- [x] Default video and audio tracks are initialized for existing projects.
- [x] Editor track manager can add track types and save track mute state.
- [x] Persistent layer, effect-stack and keyframe database tables.
- [x] Domain models for transforms, color grading, chroma key, audio mixing, masks, tracking, particles and 3D scene objects.
- [x] Timeline playback-plan calculations, keyframe interpolation and audio fade-envelope calculations.
- [x] Export-profile validation model and initial effect identifier catalog.
- [x] Unit tests for timeline duration and keyframe interpolation.

Not yet end-to-end complete:
- Video and audio track records are not yet composited into simultaneous multi-track playback or export.
- Text, stickers, overlays, masks, transitions, color grading, chroma key and effects still need their preview and render implementations.
- Saved per-clip speed and volume are applied to selected-clip preview, sequential full-timeline playback, and per-clip Transformer export effects. Speed changes keep audio/video timing linked; volume uses Media3 gain processing.
- Tracking, 3D scene rendering, AI model inference and physical simulations are model foundations only, not finished user-facing tools.
- Export profile settings are modeled but not yet connected to the encoder controls.
- Real-device testing remains required.

A feature is marked complete only after editor preview, saved-project reload and final export all agree, and tests pass on supported Android hardware.


## Text and sticker overlay milestone

- Text and emoji sticker layers can be created, edited, and deleted per project.
- Overlay content, color, font size, start time, and duration are stored in the project database.
- The editor preview displays the active overlay over the video at the current playhead.
- Overlay timing has unit tests for start/end boundaries and zero-duration behavior.
- Limitation: overlay compositing is preview-only; the current MP4 export pipeline does not yet burn these layers into the rendered file.


## Timeline transitions and video filters milestone

- Project-level filter presets: grayscale, invert, cinematic contrast, brighten and darken.
- Filter strength is persisted and applied through Media3 GPU video effects in preview and full-timeline MP4 export.
- Adjacent clip transitions can be configured and saved with a duration on the timeline.
- Fade-to-black transitions are rendered as a timed overlay during full-timeline preview. Cross-dissolve and wipe are saved as transition metadata but still require the multi-frame compositor before they can be rendered.
- Full-timeline seek maps the global playhead to the correct playlist item and local item position.


## Per-clip playback and audio gain milestone

- Saved clip speed (0.25x–4x) is applied when previewing a selected clip and when each clip becomes active during full-timeline playlist playback.
- Saved clip volume (0%–100%) is applied to selected-clip preview and automatically changes at playlist clip boundaries.
- Full-timeline MP4 export applies per-clip speed adjustment with linked audio/video timing and per-clip audio gain processing, alongside the saved global video filter.
- Global timeline seeking converts timeline time into the correct source position using each clip's speed.
- Limitation: this does not yet provide independently positioned simultaneous audio tracks, waveform editing, fades or a full multitrack audio mixer. Those require a separate audio-sequence/render pipeline.


## Independent audio timeline milestone

- Added a versioned project database table for independent audio clips, associated with separate AUDIO tracks.
- Audio files can be imported from Android's document picker and stored with their URI, display name and source duration.
- Audio clips have independent timeline positions and can overlap across multiple audio tracks.
- The editor can create/select audio tracks, move clips between tracks, adjust clip timeline position and gain, mute clips, and delete clips.
- Audio clip metadata survives project reload and is covered by timeline-engine unit tests for overlap, active ranges, gain/mute behavior and position bounds.
- Full timeline MP4 export now adds each enabled audio clip as an audio-only Media3 composition sequence, with generated leading silence to preserve its timeline start, source IN/OUT clipping, and per-clip gain. Muted clips and muted audio tracks are excluded.
- Limitation: synchronized live multi-track preview mixing, waveform rendering, source trim handles, fades, and track-level gain/pan remain pending. Crossfades are not supported by the current Media3 composition pipeline. Real-device export validation is still required.
