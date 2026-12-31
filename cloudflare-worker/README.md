# ChessLab AI proxy (0.8.0)

This folder contains a Cloudflare Worker proxy for the ChessLab Android trainer. The Android client calls the Worker; the Worker calls Qwen. The Qwen API key stays in the Worker and is never included in the APK or GitHub.

## Cost and account safety

- Cloudflare Workers Free has a daily request allowance; check the current Cloudflare limits before deployment. Do not enable paid Cloudflare features for this project.
- Qwen free inference quota is limited and expires. It is not unlimited.
- Before any Qwen API key is used, the adult account owner must enable **Free Quota Only** for the selected model in the Model Studio console. With this enabled, calls stop when the free quota is exhausted instead of switching to pay-as-you-go.
- Account setup and any identity/account requirements must be handled by an adult account owner. Do not enter payment details or disable the free-only safeguard.
- DeepSeek's direct API is pay-as-you-go, so it is intentionally not enabled in this free-only setup.
- Never send API keys, access tokens, passwords, or account screenshots containing secrets in chat or commit them to GitHub.

Official references:
- Cloudflare Workers limits: https://developers.cloudflare.com/workers/platform/limits/
- Qwen free quota and Free Quota Only: https://www.alibabacloud.com/help/en/model-studio/new-free-quota
- Qwen OpenAI-compatible endpoint: https://www.alibabacloud.com/help/en/model-studio/compatibility-of-openai-with-dashscope

## Worker configuration

Set these in the Cloudflare Worker settings. Store sensitive values as **Secrets**, not ordinary variables.

- `APP_ACCESS_TOKEN` — random app-to-Worker gate token.
- `QWEN_API_KEY` — Qwen API key for the same region as the endpoint.
- `QWEN_WORKSPACE_ID` — Model Studio workspace ID for that region.
- `QWEN_MODEL` — exact model name shown in the console with an available free quota and Free Quota Only enabled.

The Worker uses the Singapore workspace-specific endpoint:
`https://{WorkspaceId}.ap-southeast-1.maas.aliyuncs.com/compatible-mode/v1/chat/completions`.
The API key must belong to the same region as the endpoint.

## Android client configuration

The Android client is wired to call `POST /chat` when both Gradle BuildConfig values are set:

- `QWEN_PROXY_URL` — deployed Worker base URL, for example `https://chesslab-ai.<your-subdomain>.workers.dev`.
- `APP_ACCESS_TOKEN` — must match the Worker setting.

These values are currently blank in `app/build.gradle.kts`, so the APK remains in local demonstration mode until configured. **Important:** anything embedded in an APK can be extracted. `APP_ACCESS_TOKEN` is only a basic access gate, not a secure secret; do not treat it as protection for a publicly distributed service. The provider API key is never placed in the app.

## Endpoints

- `GET /health` — checks Worker availability; does not call Qwen.
- `POST /chat` — accepts `trainer`, `fen`, `moves`, and recent `messages`.

The Worker does not silently fall back to a paid provider. When the configured free quota is unavailable or exhausted, the chat request fails rather than enabling paid usage.

## Current status

The Android client and Worker source are prepared in the `feature/0.8.0-cloudflare-proxy` branch. They still require a successful CI build, an adult account owner to configure the free-only provider account, and Worker deployment before cloud chat can work. Chess gameplay remains local; the Qwen chat model is not a chess engine and does not replace Stockfish.
