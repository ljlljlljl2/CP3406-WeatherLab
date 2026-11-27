# Weather Lab

An Android education app for learners aged 12–14. Compare temperature, wind speed and relative humidity across two cities, then read the explanation for your answer.

| Screen | Learning task |
| --- | --- |
| Home | Select the weather measurement to practise. |
| Practice | Compare sample readings or request live data. Answer, get explanatory feedback and try another city pair. |
| Progress | Review total and correct attempts per topic if local saving is enabled. |
| Settings | Adjust hints, opt into local progress saving or clear saved history. |

## Run and verify

Open the folder containing `settings.gradle.kts` in Android Studio. Use its JDK 21, install Android SDK 36, sync Gradle and run on an API 26+ emulator or device. The first sync needs network access.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :app:connectedDebugAndroidTest
```

JVM tests cover metric selection, displayed-value ties and explanations. Instrumented tests cover the offline practice path and Room aggregation, duplicate handling and deletion. In the authoring environment the Gradle wrapper could not download Gradle (network unreachable). All three pure JVM model tests passed using Kotlin 2.0.21 and JUnit 4.13.2 directly. Android build, Gradle integration, lint and device tests require verification in Android Studio.

Manual checks on a device: confirm saving is initially off on a fresh install, enable it, answer a question, relaunch and check progress. Clear history, relaunch and confirm the count is empty. Cancel the network notice, then test retrieval and airplane-mode failure. Rotate during a round and check large text and TalkBack. Export the verified project from Android Studio using **File → Export → Export to Zip File**.

## Implementation and privacy

Compose Material 3 and Navigation Compose provide the screens. An activity-scoped ViewModel exposes lifecycle-collected StateFlow. The Application container constructs Retrofit and Room, and injects the repository into the ViewModel via a factory. Room aggregates minimal local attempt records. SharedPreferences stores hint and saving choices. The current round survives activity recreation through the ViewModel and resets after process restart.

The app runs on samples by default. Tapping Fetch after the notice requests current model output for two preset city coordinates. No account, location permission, analytics or answer upload is included. The external service may receive the connection's IP address. Saving results is off on a fresh installation. Existing history can be cleared independently of the saving switch. Android backup is disabled in the manifest.

Weather API and model output: [Open-Meteo](https://open-meteo.com/en/docs), [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). Bundled sample readings are illustrative. Live values are compared at the precision shown in the interface.

## Provenance

Gradle configuration was adapted from the provided Out & About Utility App, which was based on the lecturer-supplied MobileTech starter. OpenAI ChatGPT generated the Weather Lab implementation, tests and documentation and drafted the reflection. See the companion AI declaration for the scope of assistance.
