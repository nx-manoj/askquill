# Phase 3 pilot results

The RTX 4060 completed three LoRA epochs on 80 original training examples. The evaluation used 21 different words and the same app prompt and supplied WordNet sense for both models. The 4.35 MB PEFT adapter covers the four attention projections at rank 8.

| Held-out measurement | Base Qwen | LoRA pilot |
| --- | ---: | ---: |
| Mean reference token loss, lower is better | 2.205 | 1.776 |
| Passed basic output-format check | 2/21 | 16/21 |
| Median words per answer | 3 | 7 |

The format check requires 5 to 16 words, a final period, no exact target word, quotes or line breaks. It measures shape only. Outputs use greedy decoding on the Transformers checkpoint without the Android grammar or validator. The pilot has no phone performance measurements.

The tuned response for rudimentary avoided the base response's repetition. For replenish, the tuned response described filling something used up. Manual review found meaning problems in several tuned answers. Translucent incorrectly claimed that light passes through clearly. Ordeal added serious consequences that the definition does not require. Retrieve used the awkward phrase “by searching it,” and permeate lost the idea of spreading throughout an area.

The pilot demonstrates improved formatting and closer fit to the written targets in a small single run. Meaning preservation remains mixed. The adapter is a desktop evaluation artifact. Supporting it on Android would require an export and a separate in-app comparison.
