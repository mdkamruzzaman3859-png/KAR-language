# Aether Assistant

## Build the APK
With GitHub: put these files in a repository (keep the hidden `.github` folder), open **Actions**,
run **Android build**, then download the **app-debug** artifact.

On a computer with the Android SDK: `./gradlew assembleDebug`

## Set up on the phone
1. Install the APK and open Aether.
2. Allow the microphone.
3. Enter a Gemini API key (from Google AI Studio). Never commit the key to Git.
4. Tap "Set as default digital assistant" and choose Aether.
5. Long-press Home or Power (depends on the phone).

## Limits
- Not compiled or tested yet.
- Needs another speech recognizer installed (usually the Google app).
- Calls open the dialer; you press call. Contact names are not supported.
- No wake word (interface only). No Wi-Fi or mobile data control.
- Screen reading is optional; approved screen text is sent to Gemini.
- A debug APK is for testing, not for Google Play.

## Directory tree
```
.github/workflows/android-build.yml
.gitignore
app/build.gradle.kts
app/proguard-rules.pro
app/src/main/AndroidManifest.xml
app/src/main/java/com/aether/assistant/accessibility/AetherAccessibilityService.kt
app/src/main/java/com/aether/assistant/ai/ActionExecutor.kt
app/src/main/java/com/aether/assistant/ai/GeminiClient.kt
app/src/main/java/com/aether/assistant/ai/ToolRegistry.kt
app/src/main/java/com/aether/assistant/app/AetherApplication.kt
app/src/main/java/com/aether/assistant/assistant/AetherRecognitionService.kt
app/src/main/java/com/aether/assistant/assistant/AetherVoiceInteractionService.kt
app/src/main/java/com/aether/assistant/assistant/AetherVoiceInteractionSession.kt
app/src/main/java/com/aether/assistant/assistant/AetherVoiceInteractionSessionService.kt
app/src/main/java/com/aether/assistant/data/SecurePreferences.kt
app/src/main/java/com/aether/assistant/ui/AssistantOverlayActivity.kt
app/src/main/java/com/aether/assistant/ui/AssistantViewModel.kt
app/src/main/java/com/aether/assistant/ui/MainActivity.kt
app/src/main/java/com/aether/assistant/ui/theme/Theme.kt
app/src/main/java/com/aether/assistant/voice/AndroidSpeechToTextEngine.kt
app/src/main/java/com/aether/assistant/voice/SpeechToTextEngine.kt
app/src/main/java/com/aether/assistant/voice/TextToSpeechEngine.kt
app/src/main/java/com/aether/assistant/voice/WakeWordEngine.kt
app/src/main/res/drawable/ic_launcher.xml
app/src/main/res/values-night/themes.xml
app/src/main/res/values/strings.xml
app/src/main/res/values/themes.xml
app/src/main/res/xml/accessibility_service_config.xml
app/src/main/res/xml/voice_interaction_service.xml
build.gradle.kts
gradle.properties
gradle/libs.versions.toml
gradle/wrapper/gradle-wrapper.jar
gradle/wrapper/gradle-wrapper.properties
gradlew
gradlew.bat
settings.gradle.kts
```
