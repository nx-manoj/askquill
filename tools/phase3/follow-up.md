# Phase 3 follow-up | 100 fresh sentences

Each model received the same manually supplied sense and original example sentence. All 100 headwords were checked against the original pilot splits and the previous app benchmark. This desktop experiment used deterministic decoding of the Transformers checkpoint. The Android sense selector, output grammar and fallback checks were outside the evaluation.

| Check | Base Qwen | First adapter | Second adapter |
| --- | ---: | ---: | ---: |
| Preserved the supplied meaning | 72/100 | 64/100 | 65/100 |
| Passed the format check | 23/100 | 89/100 | 97/100 |
| Passed both | 20/100 | 58/100 | 63/100 |

Meaning was judged manually by one reviewer. A material omission, unsupported addition, wrong sense or non-English result failed that check. The format check requires 5 to 16 words, a final period, and no exact target word, quotation marks or line breaks. Near-boundary calls can vary by reviewer.

The second adapter was trained from base Qwen for three epochs on 124 examples. The 44 additions targeted conditions, degree, uncertainty and distinctions seen in the first adapter's errors. None of the 100 evaluation headwords entered the training data. Because first-round errors informed the added training examples, this set is a development comparison for the second adapter.

The second adapter correctly explained “acquit” as finding someone not guilty, where the base response incorrectly focused on release from prison. It still explained “fluctuate” as a sudden change, dropping the repeated movement. It also described “combustible” as something that can start a fire, rather than something that can catch fire and burn.

The base model had the highest meaning score. The second adapter produced the most answers that passed both checks. It remains an offline development candidate. The app keeps its current model because the second adapter did not recover the meaning accuracy lost in the first run. Phone latency and memory were not measured.

Run fresh_eval.py with its default arguments for the first comparison. Supply --adapter runs/pilot2/adapter and --output runs/fresh-eval-pilot2.csv using paths relative to tools/phase3 for the second. Run grade_fresh.py --write from any working directory to regenerate the graded CSV after both output files exist.
