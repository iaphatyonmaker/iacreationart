#!/usr/bin/env bash
set -e

LLAMA_SHA="bf062c60187c94a50aa292ed79fda3e1f0e03ab1"
MODEL_URL="https://huggingface.co/unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf"
MODEL_DIR="app/src/main/assets/models"
MODEL_FILE="$MODEL_DIR/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf"

cd "$(dirname "$0")"

if [ ! -f "third_party/llama.cpp/CMakeLists.txt" ]; then
    echo "==> Descargando llama.cpp ($LLAMA_SHA)…"
    mkdir -p third_party
    git clone https://github.com/ggml-org/llama.cpp.git third_party/llama.cpp
    git -C third_party/llama.cpp checkout "$LLAMA_SHA"
else
    echo "==> llama.cpp ya está descargado."
fi

mkdir -p "$MODEL_DIR"
if [ ! -f "$MODEL_FILE" ]; then
    echo "==> Descargando el modelo (~1.04 GB)…"
    curl -L --fail -o "$MODEL_FILE" "$MODEL_URL"
else
    echo "==> El modelo ya está descargado."
fi

echo "==> Listo. Abre el proyecto en Android Studio y compila."
