# Phase 1 baseline

Run on a dedicated Android emulator with the AskQuill model installed. The runner uses the real DictionaryAi, WordContext and native inference code. No production prompts or model weights are changed.

1. Run python tools/benchmark/make.py from the repository root to regenerate cases.jsonl using the bundled WordNet 3.0 database. Its license is in app/src/main/assets/wordnet-LICENSE.txt. Keep these cases out of future training data.
2. Build :app:assembleDebug with -PquillBenchmark=true and install that debug APK on the test emulator. The runner is excluded from regular builds. Use the app to install the pinned model if needed.
3. On a fresh benchmark installation run the following with adb targeting only the test emulator.

    adb push tools/benchmark/cases.jsonl /data/local/tmp/quillcases.jsonl
    adb shell run-as com.askquill.app mkdir -p files
    adb shell run-as com.askquill.app cp /data/local/tmp/quillcases.jsonl files/cases.jsonl
    adb shell am instrument -w com.askquill.app/.PhaseOne

4. After routing finishes and the first answer arrives, run python tools/benchmark/report.py --watch in another terminal. The default serial is emulator-5554. Use --serial and --adb to override. Use --local to regenerate the report from exported files without a device.

The runner resumes by ID from files/answers.jsonl on the emulator. For a different build or dataset, archive the old results and use a fresh benchmark installation. Keep the emulator running. A full run can take over an hour. Rebuild normally without the flag before distributing any APK.

The 50 original contexts have manually chosen WordNet senses. The 300 WordNet examples reuse clues visible during lookup. The ambiguity and missing-word sets use two templates per word and are control checks. The 50 comparisons need human review. A sourced response can include curated material. Latencies include this material and are not pure model timings. No aggregate AI accuracy is inferred.

## Phase 2 comparison

Keep the original answers.jsonl and routing.jsonl in place. Build with the same benchmark flag as above. On the same test device with the same cases.jsonl and model, use these commands to collect a separate run.

    adb push tools/benchmark/transfer.tsv /data/local/tmp/quill-transfer.tsv
    adb shell run-as com.askquill.app cp /data/local/tmp/quill-transfer.tsv files/transfer.tsv
    adb shell am instrument -w -e phase 2 com.askquill.app/.PhaseOne

After the first answer is written, run python tools/benchmark/report.py --phase 2 --watch in another terminal. Export files/phase2/transfer.tsv via adb exec-out run-as com.askquill.app cat files/phase2/transfer.tsv. The last column contains the actual selected definition. The substring check is only a review aid, since it can miss synonyms or match the wrong sense.

Use --phase 2 --local to recreate the phase2/report.md summary from saved JSONL. Each phase has its own resume directory. Archive the emulator's files/phase2 directory under a new name before testing a different candidate. Both the 50 original sentences and the additional 20 cases informed development. Treat them as regression checks rather than a blind estimate of performance. Exact WordNet sentences are recognized directly. The app may return a dictionary fallback instead of generated wording.

For the final Phase 2 comparison-only revision, the original 450 non-comparison responses were retained. After the first full Phase 2 run, the 50 comparisons were rerun using adb shell am instrument -w -e phase 2 -e refresh compare com.askquill.app/.PhaseOne. This one-time command archives the first full run before replacing comparison results. Use a fresh phase directory to reproduce the entire final run instead.
