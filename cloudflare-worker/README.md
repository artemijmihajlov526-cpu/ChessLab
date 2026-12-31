# ChessLab AI proxy (0.8.0)

This folder contains a Cloudflare Worker that keeps the Qwen API key off the Android app and GitHub source.

## Cost rule

- Cloudflare Workers Free currently includes 100,000 requests per day. The Worker itself does not require a paid plan for this project.
- Qwen's new-user free inference quota is limited and expires. It is not unlimited.
- **Before any Qwen API key is used, the account owner must enable "Free Quota Only" for the selected model in the Model Studio console.** Alibaba documents that calls stop when the free quota is exhausted if this setting is enabled. Without it, usage can switch to pay-as-you-go.
- Account setup and any identity/account requirements must be handled by an adult account owner. Do not enter payment details or disable the free-only safeguard.
- DeepSeek's direct API is pay-as-you-go, so it is intentionally not enabled in this free-only setup.

Official references:
- Cloudflare Workers limits: https://developers.cloudflare.com/workers/platform/limits/
- Qwen free quota and Free Quota Only: https://www.alibabacloud.com/help/en/model-studio/new-free-quota
- Qwen OpenAI-compatible endpoint: https://www.alibabacloud.com/help/en/model-studio/compatibility-of-openai-with-dashscope

## Required Worker secrets / variables

Set these only in the Cloudflare Worker settings; never commit them to GitHub or put them in the APK.

- `APP_ACCESS_TOKEN` — a long random access token for the app-to-Worker request.
- `QWEN_API_KEY` — Qwen API key from the Singapore region.
- `QWEN_WORKSPACE_ID` — Singapore Model Studio workspace ID.
- `QWEN_MODEL` — exact model name that the account console shows as having an active free quota.

The Worker returns an error when required configuration is missing. It does not silently fall back to a paid provider.

## Endpoints

- `GET /health` — checks that the Worker is reachable; does not call Qwen.
- `POST /chat` — accepts `trainer`, `fen`, `moves`, and recent `messages`.

The app client is not connected yet. Do not deploy the Worker or publish an API key until an adult account owner has confirmed that Free Quota Only is enabled for the chosen model.
