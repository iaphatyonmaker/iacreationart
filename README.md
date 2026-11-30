# DeepSeek Local (APK offline)

Chat con IA basado en **DeepSeek-R1-Distill-Qwen-1.5B** que funciona **100% sin internet** en tu Android.
El modelo va **incluido dentro del APK** (~1.04 GB): se instala una vez y después nunca necesita conexión.
De hecho, la app **no tiene permiso de internet** — es imposible que envíe datos fuera del teléfono.

## Características

- Chat directo (el razonamiento interno `estone…` se oculta automáticamente).
- Respuestas en streaming (vas viendo el texto mientras se genera).
- Botón de detener generación.
- Motor [llama.cpp](https://github.com/ggml-org/llama.cpp) compilado nativamente (ARM64).
- Interfaz en español.

## Requisitos

- **Android Studio** (con SDK 35).
- NDK **27** y CMake **3.22.1** (Android Studio los ofrece instalar automáticamente al sincronizar el proyecto).
- Java 17 (incluido en Android Studio).
- Un teléfono Android con **ARM64** (prácticamente cualquier móvil de 2017 en adelante), Android 8.0+ y **al menos 3 GB de RAM** recomendados (ideal 6 GB).

## Pasos para generar el APK

### 1. Preparar modelo y motor (una sola vez)

Este paso descarga 2 cosas: el modelo GGUF (~1.04 GB) y el código fuente de llama.cpp.

**Linux / Mac:**
```bash
./prepare.sh
```

**Windows (PowerShell):**
```powershell
powershell -ExecutionPolicy Bypass -File prepare.ps1
```

### 2. Compilar

Abre la carpeta del proyecto en **Android Studio**, espera la sincronización de Gradle
y luego:

- `Build > Build Bundle(s)/APK(s) > Build APK(s)`

O por terminal:

```bash
./gradlew assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/app-debug.apk` y pesa **~1.1 GB** (el modelo va dentro).

### 3. Instalar en el teléfono

Transfiere el APK al teléfono (cable USB, Drive, etc.) e instálalo permitiendo
"instalar apps de fuentes desconocidas". También puedes usar:

```bash
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Primer arranque

Al abrir la app por primera vez, copia el modelo del APK al almacenamiento interno
(demora un poco; necesita ~1 GB libre adicional). Después arranca al instante y funciona sin internet.

## Estructura del proyecto

```
app/    Interfaz de chat (Kotlin)
lib/    Motor JNI (C++ + llama.cpp)
third_party/llama.cpp   Motor (se descarga con prepare.sh, no se versiona)
app/src/main/assets/models/   Modelo GGUF (se descarga con prepare.sh, no se versiona)
```

## Notas

- El modelo es [DeepSeek-R1-Distill-Qwen-1.5B](https://huggingface.co/unsloth/DeepSeek-R1-Distill-Qwen-1.5B-GGUF)
  (licencia MIT) cuantizado en Q4_K_M.
- Si quieres subirlo a Google Play, el límite del APK base no alcanza para 1 GB;
  habría que usar *asset packs* o descarga inicial. Para uso personal (instalación directa), no hay problema.
- La velocidad depende del móvil: en gama alta ~15-25 tokens/s; en gama media ~5-10 tokens/s.
