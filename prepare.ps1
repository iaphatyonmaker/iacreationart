# PowerShell para Windows
$ErrorActionPreference = "Stop"

$LLAMA_SHA = "bf062c60187c94a50aa292ed79fda3e1f0e03ab1"
$MODEL_URL = "https://huggingface.co/unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF/resolve/main/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf"
$MODEL_DIR = "app/src/main/assets/models"
$MODEL_FILE = "$MODEL_DIR/DeepSeek-R1-Distill-Qwen-1.5B-Q4_K_M.gguf"

Set-Location $PSScriptRoot

if (-not (Test-Path "third_party/llama.cpp/CMakeLists.txt")) {
    Write-Host "==> Descargando llama.cpp ($LLAMA_SHA)..."
    New-Item -ItemType Directory -Force -Path "third_party" | Out-Null
    git clone https://github.com/ggml-org/llama.cpp.git third_party/llama.cpp
    git -C third_party/llama.cpp checkout $LLAMA_SHA
} else {
    Write-Host "==> llama.cpp ya esta descargado."
}

New-Item -ItemType Directory -Force -Path $MODEL_DIR | Out-Null
if (-not (Test-Path $MODEL_FILE)) {
    Write-Host "==> Descargando el modelo (~1.04 GB)..."
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    Invoke-WebRequest -Uri $MODEL_URL -OutFile $MODEL_FILE
} else {
    Write-Host "==> El modelo ya esta descargado."
}

Write-Host "==> Listo. Abre el proyecto en Android Studio y compila."
