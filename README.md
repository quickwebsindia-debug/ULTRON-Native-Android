# ULTRON — Native Android

ULTRON is a tablet-first Android AI assistant project.

## Product direction
- Hybrid emerald-green holographic interface: realistic 3D objects with holographic outlines.
- Touch-first interaction, with voice interaction planned.
- Adaptive command states: standby, listening, thinking, executing, success, and error.
- Real functionality behind visible controls; no simulated execution logs.

## Planned technology
- Kotlin + Jetpack Compose for the native Android application.
- Filament / compatible rendering for interactive 3D scenes.
- GLB / glTF assets for 3D models.
- Android speech APIs for initial voice input and text-to-speech.
- Room for local app data and memory.
- Provider-independent AI integration.

## Development principles
- Keep `main` stable.
- Build and test features on `ultron-native-android`.
- Never commit API keys, secrets, or private credentials.
- Respect Android permissions, background-service rules, and user confirmation for sensitive actions.

## Status
Project foundation. Implementation has not started yet.
