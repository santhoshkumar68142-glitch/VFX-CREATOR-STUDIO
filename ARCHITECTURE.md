VFX CREATOR STUDIO

Native Android Technical Architecture – Version 1.0

1. Project Vision

VFX CREATOR STUDIO is a professional, mobile-first Android creative application combining video editing, advanced visual effects, motion graphics, audio production, 3D/CGI and AI-assisted creative tools.

The application must prioritize:

- Real working tools, not decorative controls.
- Native Android performance.
- Non-destructive editing wherever possible.
- Free and open-source technologies.
- Offline functionality wherever practical.
- Modular architecture for future expansion.
- Reliable project saving, recovery and export.

2. Target Platform

- Primary platform: Android.
- Application language: Kotlin.
- UI framework: Jetpack Compose.
- Minimum Android version: To be finalized after dependency and device testing.
- Primary build output: Android APK.
- Source control: GitHub.
- Build workflow: GitHub Actions or another compatible cloud build environment.

3. Technology Stack

Component| Technology
Programming| Kotlin
User interface| Jetpack Compose
Android media playback| AndroidX Media3
Video transformations| Media3 Transformer
Media composition| Media3 Composition + custom compositor
Local database| Room
Preferences| DataStore
Image and GPU processing| OpenGL ES / Vulkan where supported
3D rendering| Evaluate Filament and other Android-compatible engines
Project format| Versioned JSON + media assets
Background processing| Android WorkManager
Testing| JUnit, Android instrumentation tests
Build automation| Gradle + GitHub Actions

Technology versions and compatibility must be verified when implementation begins.

4. Application Modules

A. Home Studio

- Create and open projects.
- Recent projects.
- Project templates.
- Media library.
- Project recovery.
- Workspace navigation.

B. Video Editing Studio

- Video and image import.
- Multi-track timeline.
- Clip trim, split, merge and duplicate.
- Crop, rotate, flip and transform.
- Speed control and speed curves.
- Freeze frame and reverse.
- Audio extraction.
- Text and overlay tracks.
- Transitions and filters.
- Undo and redo.

C. Advanced VFX Studio

- Layer compositing.
- Masking and animated masks.
- Chroma key.
- Green-screen removal.
- Blend modes.
- Motion tracking.
- Rotoscoping.
- Particle effects.
- Custom GPU shaders.

D. 3D & CGI Studio

- 3D scene creation.
- 3D object import.
- Mesh editing.
- Materials and textures.
- Lighting.
- Camera controls.
- Animation and keyframes.
- Rigging.
- 3D rendering.

Advanced modeling, sculpting and simulation will be developed as separate modules rather than assumed to be included automatically by a 3D rendering library.

E. Motion Graphics Studio

- Animated typography.
- Logo animation.
- Shape animation.
- 2D and 3D motion graphics.
- Keyframe animation.
- Graph editor.
- Easing curves.
- Animation presets.

F. Audio Studio

- Multi-track audio.
- Voice recording.
- Audio trimming.
- Volume automation.
- Fade in and fade out.
- Equalizer.
- Noise reduction.
- Sound effects.
- Audio synchronization.

G. Color Grading Studio

- Exposure and contrast.
- Saturation and temperature.
- HSL.
- RGB curves.
- Color wheels.
- LUT support.
- Highlights and shadows.
- Sharpening and grain.

H. AI Creative Studio

- Automatic captions.
- Speech-to-text.
- Background removal.
- Object detection.
- Tracking assistance.
- Image enhancement.
- Video enhancement.

AI features must use verified local models or clearly identified optional services. No fake AI functionality.

I. Simulation & Effects Lab

- Fire and smoke.
- Water and fluid effects.
- Rain and snow.
- Sparks and dust.
- Physics and collisions.
- Cloth and particle simulations.

J. Export Center

- Resolution selection.
- Frame-rate selection.
- Bitrate control.
- Video codec selection.
- Audio codec settings.
- Export progress.
- Export cancellation where supported.
- Output file management.

5. Internal Architecture

The application will use modular, layered architecture.

UI Layer

- Screens.
- Components.
- Navigation.
- Theme.
- User controls.

Application Layer

- Project operations.
- Editing commands.
- User workflows.
- Background tasks.

Domain Layer

- Project models.
- Timeline models.
- Clip models.
- Keyframe models.
- Rendering instructions.

Data Layer

- Room database.
- DataStore.
- Media references.
- Project file serialization.
- Backup and recovery.

Media Layer

- Media3 integration.
- Playback.
- Decoding.
- Media transformations.
- Audio processing.

Graphics Layer

- GPU renderer.
- Shader management.
- Compositing.
- Preview surfaces.
- 3D scene rendering.

Export Layer

- Render scheduling.
- Encoding.
- Audio/video synchronization.
- Output validation.

6. Timeline Engine

The timeline engine must support:

- Multiple video tracks.
- Multiple image tracks.
- Audio tracks.
- Text tracks.
- Effects tracks.
- Clip positioning and duration.
- Layer ordering.
- Track visibility and locking.
- Timeline zoom.
- Frame-based navigation.
- Snapping.
- Keyframe storage.
- Undo and redo history.

Timeline editing must be non-destructive. Original media files must not be overwritten during normal editing.

7. Rendering Engine

The rendering system will have two main paths.

Preview Renderer

- Real-time playback where device performance permits.
- GPU-based visual effects.
- Layer compositing.
- Transformations.
- Preview quality controls.

Final Renderer

- Process the complete editing timeline.
- Apply transformations and effects.
- Synchronize audio and video.
- Encode the final output.
- Report errors and progress.

Preview rendering and final rendering must share consistent effect definitions to minimize differences between preview and export.

8. Project Storage

Each project must store:

- Unique project ID.
- Project name.
- Canvas dimensions.
- Frame rate.
- Timeline tracks.
- Clip references.
- Transform settings.
- Effects.
- Keyframes.
- Audio settings.
- Export preferences.
- Project version.

Use a versioned JSON project format and Room for searchable project metadata.

Imported media should be managed using Android's supported storage access mechanisms. Project recovery must handle missing or moved media files.

9. Performance Strategy

- Hardware acceleration where supported.
- Proxy media for demanding projects.
- Adjustable preview resolution.
- Memory-aware media loading.
- Background rendering.
- Render caching.
- GPU capability detection.
- Thermal and battery awareness.
- Graceful handling of unsupported codecs.
- Device-specific testing.

High-resolution video and complex 3D scenes must not be assumed to run smoothly on every Android device.

10. Security and Permissions

Request only permissions necessary for the feature being used.

- Use Android Photo Picker or Storage Access Framework where possible.
- Avoid unnecessary broad storage access.
- Keep user media local by default.
- Clearly disclose optional network or AI services.
- Protect project data and backup files.

11. Development Roadmap

Phase 1 – Foundation

- Android project setup.
- Navigation.
- Home Studio.
- Project creation.
- Media import.
- Database and storage.

Phase 2 – Video Editing

- Playback.
- Timeline.
- Clip editing.
- Basic transformations.
- Audio tracks.
- Initial export.

Phase 3 – Professional Editing

- Multi-layer composition.
- Keyframes.
- Transitions.
- Filters.
- Text.
- Color grading.

Phase 4 – Advanced VFX

- Masking.
- Chroma key.
- Compositing.
- Motion tracking.
- GPU effects.

Phase 5 – 3D & CGI

- 3D scene viewport.
- Model import.
- Materials.
- Lighting.
- Animation.
- Rendering.

Phase 6 – AI and Simulation

- AI-assisted editing.
- Background removal.
- Captions.
- Particle effects.
- Advanced simulations.

Phase 7 – Optimization and Release

- Device testing.
- Performance optimization.
- Crash testing.
- Project recovery testing.
- APK generation.
- Release preparation.

12. Testing and Acceptance Criteria

A feature is not complete until:

1. Its controls perform the advertised operation.
2. Changes appear correctly in preview.
3. Project save and reload preserve the changes.
4. Undo and redo work where applicable.
5. Export contains the actual edited result.
6. Unsupported operations produce clear errors.
7. Performance is tested on real Android hardware.

13. Important Engineering Rules

- No fake buttons.
- No fake live rendering.
- No invented AI results.
- No overwriting original media.
- No claiming unsupported device capabilities.
- No paid service dependency without approval.
- Every module must be independently testable.
- Every completed phase must pass its acceptance tests.

14. Project Development Workflow

The official development order is:

1. README.md
2. ARCHITECTURE.md
3. Source code
4. Testing
5. Optimization
6. APK build and release

Project principle: Build a genuinely functional professional creative studio progressively, with a reliable foundation before adding advanced capabilities.


15. Expanded Editing Domain Modules

The current source tree now includes:
- data/StudioTimelineModels.kt: track, layer, keyframe, effect, transform, color, chroma-key and audio-mix models.
- data/StudioRenderModels.kt: export profile and render progress models with input validation.
- engine/TimelineEngine.kt: ordered clip playback plans, speed-aware timeline duration and keyframe interpolation.
- engine/AudioEnvelope.kt: deterministic gain envelope calculations for mute and fades.
- engine/TransitionSpec.kt: validated transition definitions.
- engine/EffectCatalog.kt: stable effect identifiers for saved project compatibility.
- vfx/VfxModels.kt: mask, tracking and particle configuration models.
- threeD/SceneModels.kt: basic 3D object, transform, light and camera scene models.

The SQLite schema is version 5 and stores tracks, layers, keyframes and effect-stack entries. The editor exposes track creation and mute state. These additions are persistence and domain foundations; they do not by themselves provide a GPU compositor, audio mixer, 3D renderer, AI inference runtime or physics solver.

16. End-to-End Feature Acceptance

Every new editing operation must be connected through this path before it is described as complete:
1. User control creates or updates a domain object.
2. The database persists the change.
3. Preview renderer consumes the same operation.
4. Export renderer applies the equivalent operation.
5. Project reopen restores the operation.
6. Unit, integration and on-device tests verify the result.

The project should not label a feature as finished when only its data model or UI control exists.
