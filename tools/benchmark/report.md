# AskQuill phase 1 | Qwen2.5-0.5B Instruct

App responses recorded: 500/500. Errors: 0.

## Dictionary selection before generation

| Context set | Intended sense | Other sense | Asked for context | Missing word |
|---|---:|---:|---:|---:|
| original | 14 | 2 | 34 | 0 |
| wordnet | 292 | 0 | 8 | 0 |

WordNet examples are available to the selector. Treat these as regression checks. The 50 original sentences cover 25 nouns with two senses each. Exact definition matches measure selection only.

- ambiguous: 50/50 expected routes.
- absent: 50/50 expected routes.

## End-to-end responses

Android emulator, debug build. Times include lookup and generation where applicable. No automatic semantic grading.

- original: 50 completed, 16 with dictionary sources. Median with sources 5.75 s.
- wordnet: 300 completed, 292 with dictionary sources. Median with sources 4.98 s.
- compare: 50 completed, 50 with dictionary sources. Median with sources 6.85 s.
  - 34 responses include both example labels.
- ambiguous: 50 completed, 0 with dictionary sources.
- absent: 50 completed, 0 with dictionary sources.

## Original sentences with a different selected sense

- She swung the baseball bat at the ball.
  - Expected: a club used for hitting a ball in various games
  - Selected: strike with, or as if with a baseball bat
- This key unlocks the front door.
  - Expected: metal device shaped in such a way that when it is inserted into the appropriate lock the lock's mechanism can be rotated
  - Selected: (basketball) a space (including the foul line) in front of the basket at each end of a basketball court; usually painted a different color from the rest of the court

## Manual review

For each sourced answer check the intended sense, factual consistency, relevance to the sentence, and plain language. For comparisons check both examples and the distinction. Score each item separately and record uncertain cases. The counts above do not measure generated answer accuracy.
