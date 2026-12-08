"""Compare base and adapter on the same fresh, manually supplied senses."""
import argparse
import csv
import json
import re
from pathlib import Path

from pilot import HERE, REPO, dataset, messages


def cases():
    old = (REPO / "tools/benchmark/cases.jsonl").read_text(encoding="utf-8-sig")
    excluded = {r["word"] for split in dataset() for r in split}
    for line in old.splitlines():
        row = json.loads(line)
        excluded.add(row["word"].lower())
        if row["group"] == "compare":
            excluded.add(row["input"].lower())
    rows = []
    for line in (HERE / "fresh-eval.tsv").read_text(encoding="utf-8-sig").splitlines():
        word, sentence, part, definition = line.split("|")
        if word in excluded:
            raise ValueError(f"Previously used or duplicate headword: {word}")
        excluded.add(word)
        if word not in re.findall(r"\w+", sentence.lower()):
            raise ValueError(f"Missing headword in sentence: {word}")
        rows.append(dict(word=word, sentence=sentence, part=part, definition=definition))
    if len(rows) != 100:
        raise ValueError(f"Expected 100 cases, got {len(rows)}")
    return rows


def format_pass(word, answer):
    words = re.findall(r"[a-z]+(?:'[a-z]+)?", answer.lower())
    return 5 <= len(words) <= 16 and word not in words and answer.endswith(".") and not any(
        c in answer for c in '"“”\n'
    )


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--validate", action="store_true")
    parser.add_argument("--output", type=Path, default=HERE / "runs/fresh-eval.csv")
    parser.add_argument("--adapter", type=Path, default=HERE / "runs/pilot/adapter")
    args = parser.parse_args()
    rows = cases()
    print(f"Validated {len(rows)} distinct cases", flush=True)
    if args.validate:
        return

    import torch
    from peft import PeftModel
    from transformers import AutoModelForCausalLM, AutoTokenizer

    if not torch.cuda.is_available():
        raise RuntimeError("CUDA GPU required")
    path = HERE / ".model"
    dtype = torch.bfloat16 if torch.cuda.is_bf16_supported() else torch.float32
    tokenizer = AutoTokenizer.from_pretrained(path, local_files_only=True, padding_side="left")
    model = AutoModelForCausalLM.from_pretrained(path, local_files_only=True, torch_dtype=dtype).to("cuda")
    model.generation_config.temperature = 1.0
    model.generation_config.top_p = 1.0
    model.generation_config.top_k = 50

    @torch.inference_mode()
    def generate(candidate, label):
        candidate.eval()
        responses = []
        for start in range(0, len(rows), 8):
            batch = rows[start:start + 8]
            prompt = [tokenizer.apply_chat_template(messages(row), tokenize=False, add_generation_prompt=True)
                      for row in batch]
            inputs = tokenizer(prompt, padding=True, return_tensors="pt", add_special_tokens=False).to("cuda")
            result = candidate.generate(**inputs, do_sample=False, max_new_tokens=40,
                                        pad_token_id=tokenizer.pad_token_id)
            responses.extend(tokenizer.batch_decode(result[:, inputs.input_ids.shape[1]:], skip_special_tokens=True))
            print(f"{label}: {len(responses)}/{len(rows)}", flush=True)
        return [response.strip() for response in responses]

    baseline = generate(model, "Base")
    tuned = generate(PeftModel.from_pretrained(model, args.adapter, local_files_only=True), "Adapter")
    args.output.parent.mkdir(parents=True, exist_ok=True)
    with args.output.open("x", encoding="utf-8", newline="") as stream:
        fields = [*rows[0], "base", "tuned", "base_format", "tuned_format"]
        writer = csv.DictWriter(stream, fieldnames=fields)
        writer.writeheader()
        for row, base, adapter in zip(rows, baseline, tuned, strict=True):
            word = row["word"]
            writer.writerow(dict(row, base=base, tuned=adapter, base_format=format_pass(word, base),
                                 tuned_format=format_pass(word, adapter)))


if __name__ == "__main__":
    main()
