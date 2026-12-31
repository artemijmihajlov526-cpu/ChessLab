# ChessLab Mini AI — Android prototype

This is an isolated experiment. It does not change the stable 0.7.0 release or the 0.8.0 cloud branch.

## Target device

Initial test device: Xiaomi Mi 10 Ultra, Snapdragon 865, 8 GB physical RAM, 256 GB storage. The reported additional 4 GB is Android memory extension and is not treated as physical RAM.

## First model candidate

- Model: Qwen2.5-1.5B-Instruct
- Format: GGUF
- Initial quantization: Q4_K_M
- Approximate model file size: 1.12 GB
- License: Apache-2.0 (check the model card and exact file before distribution)

This is a candidate for a feasibility test, not a promise of good speed or answer quality. Start with a short context window (e.g. 2K–4K) and benchmark memory, generation speed, device temperature, and Russian response quality on the actual phone. Keep a smaller 0.5B model as fallback if 1.5B is too slow or unstable.

## Runtime candidate

Use llama.cpp for Android ARM64. Its official Android example demonstrates loading GGUF from app-private storage and streaming generated tokens. Prefer the official Android integration rather than shell commands or requiring root/Termux in the final app.

References:
- https://github.com/ggml-org/llama.cpp/tree/master/examples/llama.android
- https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
- https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF

## Prototype milestones

1. Build a separate Android proof-of-concept without modifying the main ChessLab branch.
2. Add model download/import into app-private storage, with progress, cancellation, and checksum verification.
3. Load the model and provide a minimal Russian chat screen with token streaming.
4. Measure cold start, tokens/second, peak memory, and thermal throttling on Mi 10 Ultra.
5. Add a structured chess context adapter (FEN, move list, side to move, legal candidate moves) only after basic chat works.
6. Add trainer personas as system prompts/configuration, not as seven separate model copies.
7. Consider fine-tuning/distillation only after the base model's limits are measured. This is a later training task and is not required for the first prototype.

## Constraints and honesty

- No cloud API, paid service, account registration, or PC-hosted server is required for on-device inference.
- The first model is an existing pretrained instruct model, not a newly distilled model.
- A 1.5B model is much smaller than a frontier model and will have weaker reasoning and general knowledge.
- The 8 GB physical RAM is the relevant constraint; memory extension is slower and cannot be counted as equivalent RAM.
- Keep the model as a separately downloaded asset; do not bundle a ~1.12 GB model inside the APK.
- Do not claim success until an APK is built and the model is actually tested on the target phone.
