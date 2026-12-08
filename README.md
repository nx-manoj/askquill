# AskQuill

<img src="fastlane/metadata/android/en-US/images/icon.png" alt="AskQuill app icon" width="104">

AskQuill is an offline English dictionary for Android. Select a word in another app and open **Ask Quill** from Android’s text menu to see its meaning in a dismissible popup.

## Features

- Search about 147,000 WordNet words and phrases offline. Entries include definitions, parts of speech, and examples and synonyms where available.
- Look up a word from the Android selection menu or share text to AskQuill. When you share a sentence, you can tap the word you want to look up.
- Hear pronunciation using an installed offline English voice. Save favourites, revisit recent searches, and review saved words with flashcards.
- Download the optional Qwen2.5-0.5B-Instruct model (about 491 MB) to explain words in context and compare similar words. AskQuill runs inference on the device and shows possible dictionary meanings when the context is ambiguous.

## Screenshots

<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/02-quick-lookup.png" alt="Quick lookup popup" width="175">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/01-offline-dictionary.png" alt="Offline dictionary" width="175">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/03-contextual-ai.png" alt="Contextual explanation" width="175">
</p>
<p>
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/04-saved-words.png" alt="Saved words" width="175">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/05-flashcard-review.png" alt="Flashcard review" width="175">
</p>

[Store screenshots and feature graphic](fastlane/metadata/android/en-US/images) · [Feature roadmap](AskQuill-Roadmap.pdf)

## Build and run

Open the repository in Android Studio. Use JDK 17, Gradle 8.9, Android SDK Platform 35, NDK 28.2.13676358, and CMake 3.22.1. Select Gradle 8.9 as a local distribution if Android Studio asks for one.

Run the **app** configuration or build a debug APK with Gradle:

    gradle :app:assembleDebug

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. The first 64-bit native build fetches a pinned llama.cpp source archive. To build using a local checkout of the same revision, pass `-PaskQuillLlamaSource=/path/to/llama.cpp`.

The dictionary supports Android 8.0 (API 26) and up. On-device AI requires a compatible 64-bit device. Offline pronunciation depends on the English voice installed on the device.

## Evaluation and credits

See the [Android benchmark](tools/benchmark/README.md) and [LoRA experiments](tools/phase3/README.md) for evaluation instructions and findings. The app uses the base model. The experimental adapters were evaluated separately.

See the [WordNet license](app/src/main/assets/wordnet-LICENSE.txt) and [offline AI notices](app/src/main/assets/offline-ai-licenses.txt) for third-party credits and terms.
