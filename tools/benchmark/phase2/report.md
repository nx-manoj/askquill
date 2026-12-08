# AskQuill phase 2 | Qwen2.5-0.5B Instruct

App responses recorded: 500/500. Errors: 0.

## Dictionary selection before generation

| Context set | Intended sense | Other sense | Asked for context | Missing word |
|---|---:|---:|---:|---:|
| original | 42 | 1 | 7 | 0 |
| wordnet | 300 | 0 | 0 | 0 |

WordNet examples are available to the selector. Treat these as regression checks. The 50 original sentences cover 25 nouns with two senses each. Exact definition matches measure selection only.

- ambiguous: 50/50 expected routes.
- absent: 50/50 expected routes.

## End-to-end responses

Android emulator, debug build. Times include lookup and generation where applicable. No automatic semantic grading.

- original: 50 completed, 43 with dictionary sources. Median with sources 3.18 s.
  - 33 sourced responses use the dictionary wording unchanged.
- wordnet: 300 completed, 300 with dictionary sources. Median with sources 3.50 s.
  - 232 sourced responses use the dictionary wording unchanged.
- compare: 50 completed, 50 with dictionary sources. Median with sources 0.00 s.
  - 50 responses include both example labels.
- ambiguous: 50 completed, 0 with dictionary sources.
- absent: 50 completed, 0 with dictionary sources.

## Original sentences with a different selected sense

- She swung the baseball bat at the ball.
  - Expected: a club used for hitting a ball in various games
  - Selected: (baseball) a turn trying to get a hit

## Manual review

For each sourced answer check the intended sense, factual consistency, relevance to the sentence, and plain language. For comparisons check both examples and the distinction. Score each item separately and record uncertain cases. The counts above do not measure generated answer accuracy.
