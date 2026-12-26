# CapCut-Style Mobile UX Blueprint — VFX Creator Studio

## Product direction
Build an original native Android editor with the ease-of-use and interaction model of CapCut Mobile. Use CapCut as a workflow reference, not as a source for copied branding, artwork, proprietary assets, or exact screen designs. Preserve the VFX Creator Studio identity and its advanced VFX/3D capabilities.

## UX principles
1. Preview-first: the video preview is the visual centre of the editor.
2. Contextual tools: the bottom toolbar changes according to the current selection.
3. One tool, one focused panel: tapping a tool opens only the controls relevant to that tool.
4. Live feedback: changes update the preview while adjusting whenever the underlying effect supports live preview.
5. Beginner first: simple controls and presets first; advanced controls are expandable.
6. Consistent navigation: Back returns to the previous editor state; Apply saves; Reset restores defaults.
7. Mobile-first: fit the OnePlus Nord 2T class of phone, avoid long stacked settings pages, use horizontal tool strips and focused bottom sheets/panels.
8. Preserve edits: project settings and clip-level settings persist across editor sessions.

## Screen map

### 1. Home / Project Library
- New Project
- Recent Projects with thumbnails, title, duration, last edited
- Open, rename, duplicate, delete project actions
- Templates and Assets entry points
- Settings

### 2. Media Import
- Video / Photo / Audio tabs
- Multi-select media
- Preview selected media
- Add to project
- Return to editor with imported media on timeline

### 3. Main Editor (default state; nothing selected)
- Top bar: Back, project title, Undo, Redo, Export
- Preview canvas: aspect-ratio-aware video preview, play/pause, fullscreen
- Playback row: playhead time, total duration, undo/redo where appropriate
- Timeline: horizontally scrollable, zoomable tracks with a fixed playhead
- Main bottom toolbar: Edit, Audio, Text, Stickers, Overlay, Effects, Filters, Canvas, Captions, VFX
- Main toolbar actions open dedicated tool menus, not a long collection of panels on the editor page.

### 4. Selected Clip state
Tapping a clip selects it with a clear border and updates the contextual toolbar:
- Edit: Split, Delete, Duplicate, Replace, Freeze, Reverse (only when implemented)
- Speed: Normal, Curve, presets, numeric speed
- Volume: clip volume, fade in/out, mute
- Animation: In, Out, Combo, duration
- Transform: position, scale, rotation, crop, mirror
- Keyframe: add/remove keyframes for supported properties
- Adjust: clip-specific image adjustments
- Mask / Chroma / Stabilize: advanced tools when supported
- Back/deselect returns to the main toolbar.

### 5. Audio workflow
Main toolbar > Audio:
- Sounds / Import / Extract / Record / Effects
- Audio clips appear on independent timeline tracks
Tap audio clip:
- Volume, Fade, Split, Delete, Speed (where supported), Noise reduction (only when implemented)
- Waveform and duration display
- Focused settings panel with Apply/Reset/Back

### 6. Text and sticker workflow
Main toolbar > Text:
- Add text, Templates, Auto Captions, Text-to-Speech (when available)
Tap a text layer:
- Edit text, Font, Style, Color, Stroke, Shadow, Background
- Alignment, Position, Scale, Rotation
- Animation, Duration, Keyframes
Stickers and graphic overlays use the same selection-first pattern.

### 7. Effects and filters
Main toolbar > Effects / Filters:
- Browse categories and presets
- Tap a preset to preview
- Strength slider and supported parameters
- Apply to selected clip or timeline according to explicit scope
Tap an effect layer:
- Strength, duration, position/scope, delete, duplicate
- Advanced controls expand only when relevant

### 8. VFX Studio
Reachable through main toolbar > VFX or selected clip > VFX:
- Chroma Key
- Mask
- Blend / compositing
- Tracking
- Particles
- Motion graphics
Each effect opens a dedicated focused panel. Keep simple controls visible and advanced parameters collapsed. Do not advertise a feature as working until preview and export paths are connected and tested.

### 9. Color grading
- Basic: Exposure, Brightness, Contrast, Saturation, Temperature, Tint
- Curves / HSL / Wheels as advanced sections when implemented
- Presets and before/after comparison
- Scope (clip or whole project) must be visible
- Preview and export must use the same saved settings.

### 10. Export
Top-right Export opens a separate screen:
- Resolution, frame rate, codec, bitrate, output size estimate
- Export progress, cancel, success/failure
- Save to device and share
- Presets for common aspect ratios / social formats
Only expose settings supported by the actual renderer/device.

## Interaction contract for every tool
- Entry: tap a toolbar item or select a timeline layer.
- Focus: open a dedicated panel/screen for that tool; do not show unrelated tools.
- Preview: reflect adjustments live when technically supported.
- Apply: persist to the correct clip/layer/project scope.
- Reset: restore defaults for that tool without deleting unrelated edits.
- Back: close the panel and return to the prior editor context.
- Error: show a concise actionable message; never silently pretend an unsupported action succeeded.

## Existing VFX Creator Studio implementation mapping
Preserve and migrate existing capabilities rather than deleting them:
- MainActivity editor and ExoPlayer preview -> preview-first editor shell.
- ClipTimelinePanel / TimelineEngine / ProjectClip -> selectable, zoomable multi-track timeline.
- TrackManagerPanel -> compact track/layer manager.
- AudioTrackPanel / LiveAudioPreviewMixer -> contextual audio clip tools.
- TextOverlayStudioPanel -> text layer workflow.
- KeyframeAnimationPanel -> contextual keyframe editor.
- TimelineVisualEffectsPanel -> separate Effects, Filters, Transitions and Color panels.
- ChromaKeyPanel / MaskEffectPanel / ParticleSimulationPanel -> VFX tool panels.
- ThreeDViewportPanel / 3D models -> dedicated 3D workspace reachable from VFX/More.
- TimelineExportPanel / TimelineExportManager -> dedicated export screen.

## Implementation phases
### Phase 1 — Editor shell and navigation
- Replace long vertically stacked editor panels with a fixed preview/timeline/main-toolbar layout.
- Add editor navigation state: main toolbar, selected clip, selected audio, selected text/overlay, and active tool panel.
- Add Back behavior that returns to the previous editor state.
- Keep current import, playback, timeline, and export operations wired.

### Phase 2 — Timeline and contextual selection
- Improve timeline visuals and selection state.
- Show selected clip/layer border and correct contextual toolbar.
- Add timeline zoom and horizontal navigation; preserve playhead and selection.
- Move clip settings out of the long scroll into dedicated panels.

### Phase 3 — Focused tool panels
- Clip Edit, Speed, Volume, Transform, Animation, Text, Audio, Effects, Filters, Transitions, Color, Chroma Key, Mask and Particles.
- Each panel gets consistent Back / Reset / Apply controls and clear values.
- Persist settings at the correct scope and update preview.

### Phase 4 — Professional workflows
- Overlay and multi-layer compositing, keyframes, motion tracking, advanced grading, 3D/CGI and audio tools.
- Separate workspace access for advanced tools without cluttering the main editor.

### Phase 5 — Verification and release
- Unit tests for state, persistence and effect settings.
- CI: testDebugUnitTest + assembleDebug.
- Device testing on Android phones, including preview, timeline gestures, audio, text, effects and export.
- Do not mark a feature complete based only on successful compilation.

## Acceptance criteria
- Opening a project lands directly in the editor, not a long settings page.
- Preview, timeline and bottom toolbar are visible together on a phone-sized screen.
- Tapping a clip changes the toolbar to clip-specific tools.
- Tapping a tool opens only its own settings.
- Back returns to the previous editor context.
- Apply saves; Reset resets only the active tool; reopening the project restores saved settings.
- Existing import, playback, multi-clip timeline and MP4 export remain available.
- No feature is labelled fully working until both relevant preview and export behavior are verified.
