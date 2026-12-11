# Contributing

1. Fork the repository and create a branch from `main`.
2. Keep the layering: `domain` has no Android dependencies, `data` implements the repositories, `feature` holds screens and ViewModels, `designsystem` holds reusable UI.
3. Add or update unit tests for logic you change (`./gradlew testDebugUnitTest`).
4. Run `./gradlew lintDebug assembleDebug` before opening a pull request. CI runs the same steps.
5. Never commit API keys, keystores or other secrets.
