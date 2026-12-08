# AskQuill Phase 3 pilot

This local LoRA experiment teaches Qwen2.5-0.5B-Instruct to paraphrase a supplied WordNet definition. Each case contains an original sentence and a manually written plain-English target. The data files use pipe-separated columns in the order word, sentence and target. The script reads the first WordNet definition for each chosen headword from the app database, checking for overlap between splits and with the existing benchmark.

Use the official Qwen2.5-0.5B-Instruct Transformers checkpoint and tokenizer in .model. The downloaded model.safetensors SHA-256 is fdf756fa7fcbe7404d5c60e26bff1a0c8b8aa1f72ced49e7dd0210fe288fb7fe. The pilot uses the local CUDA PyTorch virtual environment with torch 2.7.1 CUDA 12.8, transformers 4.53.3, peft 0.16.0 and accelerate 1.8.1.

From the repo root, run the following in PowerShell.

    & tools/phase3/.venv/Scripts/python.exe tools/phase3/pilot.py --validate
    & tools/phase3/.venv/Scripts/python.exe tools/phase3/pilot.py

Use --output tools/phase3/runs/another-run for a new run. Output includes the adapter, paired base and adapted predictions, and held-out reference loss. The loss measures fit to the written targets. Review the predictions for correct meaning, plain language, and a concise standalone definition before drawing conclusions. Both models see the same supplied sense. This exercise measures explanation quality on a local GPU using the training checkpoint. Android packaging, quantization and in-app evaluation are separate deployment work.

Sources are the bundled WordNet 3.0 database (see app/src/main/assets/wordnet-LICENSE.txt) and the official Qwen checkpoint (https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct).

