# Phase 2 findings

The app used the same Qwen2.5-0.5B weights. We changed sense selection, prompt wording, response checks, and comparison content. These are development results on the same Android emulator, not a blind test or a model accuracy score.

| Check | Phase 1 | Phase 2 |
|---|---:|---:|
| Intended sense on original contexts | 14/50 | 42/50 |
| Asked for more context on original sentences | 34 | 7 |
| Wrong sense on original sentences | 2 | 1 |
| Median time for sourced original answers | 5.75 s | 3.18 s |
| Both comparison examples displayed | 34/50 | 50/50 |
| Ambiguous controls handled | 50/50 | 50/50 |
| Missing-word controls handled | 50/50 | 50/50 |

The original examples informed the topic vocabulary. The remaining incorrect selection was a baseball bat mistaken for a turn at bat. The additional 20 sentences in transfer.tsv had 8 reasonable selections, 10 abstentions and 2 incorrect selections by manual review. The automatic substring checks misclassify some answers. Root and deck still need work.

The WordNet set improved from 292 to 300 matches because the selector recognizes stored examples. The validator returned the original dictionary wording for 33 of 43 sourced original answers and 232 of 300 WordNet examples. Median times cover different sets of answered questions.

The 50 comparisons were rerun after the final comparison-only changes. 41 used at least one editorial entry, including 36 with two. All 50 used stored examples. Completeness does not measure whether the explanations distinguish every nuance. Future model evaluation should use fresh sentences and unseen word pairs.
