# Voz para Papás 🎤

Aplicación Android ligera que permite controlar el teléfono con la voz, pensada para personas mayores. Sin dependencias externas: APK muy pequeño (~300 KB en release).

- **Idioma de comandos:** español
- **Compatibilidad:** Android 5.0 (API 21) hasta Android 16
- **Offline:** el reconocimiento de voz prefiere modo offline en Android 6+, y la voz sintética (respuestas) es nativa del sistema
- **Avatar:** chica anime dibujada 100% en vector (3 expresiones: normal, escuchando y hablando) con burbuja flotante en la esquina de la pantalla

## Comandos de voz incluidos

| Comando (ejemplos) | Acción |
|---|---|
| "abre WhatsApp", "abrir la cámara", "inicia YouTube" | Abre cualquier app instalada (búsqueda flexible por nombre) |
| "vuelve atrás", "atrás", "regresa" | Botón atrás |
| "inicio", "pantalla de inicio", "home" | Ir a la pantalla de inicio |
| "notificaciones" | Bajar la barra de notificaciones |
| "multitarea", "recientes", "apps abiertas" | Abrir apps recientes |
| "sube el volumen" / "baja el volumen" | Volumen multimedia |
| "silenciar", "modo silencio" | Modo vibración/silencio |
| "llama al 600 123 456" | Marcar número |
| "llama a María" | Abre contactos |
| "qué hora es" / "qué día es" | Responde hablando |
| "batería" | Nivel de batería |
| "ajustes" | Abre la configuración |
| "ayuda" | Lee todos los comandos disponibles |

## Requisitos para compilar

1. **Android Studio** (Ladybug o superior) con JDK 17 incluido.
2. Clonar este repositorio y abrirlo en Android Studio.
3. Menú **Build → Build Bundle(s)/APK(s) → Build APK(s)**.
   - `app-debug.apk` para probar.
   - Para el APK ligero final: **Build → Generate Signed App Bundle / APK** (release, minificado con R8).

También por consola (una vez generado el wrapper con Android Studio o `gradle wrapper`):

```bash
./gradlew assembleRelease
```

## Instalación en el móvil de tus papás

1. Copia el APK al teléfono y ábrelo (activa "Instalar apps de fuentes desconocidas").
2. Al abrir la app, acepta el permiso de **micrófono**.
3. Para los comandos de navegación (atrás, inicio, notificaciones, multitarea):
   **Ajustes → Accesibilidad → Voz para Papás → Activar**.
4. Pulsa "Habla" (o activa "Escucha continua") y di un comando.

## Notas técnicas

- **Sin AndroidX ni Compose**: solo la API nativa de Android → APK mínimo y arranque rápido en móviles antiguos.
- **SpeechRecognizer**: gratuito, sin claves. En Android 6+ se solicita preferencia offline; si el dispositivo no tiene el paquete de voz en español descargado, usa el servicio de Google (requiere conexión).
- **AccessibilityService**: configurado con `canRetrieveWindowContent=false`, es decir, **no lee ni guarda el contenido de la pantalla**; solo ejecuta acciones globales (atrás/inicio/notificaciones/multitarea).
- La lista de apps instaladas se cachea; si instalas una app nueva y la voz no la encuentra, cierra y reabre la app.

## El avatar

La asistente es una chica anime de cuerpo entero (busto hasta la cintura: pelo largo castaño, ojos grandes con iris azul, lazo rosa, vestido rosa con cuello blanco) dibujada 100% con `VectorDrawable`, sin imágenes PNG. Cambia de expresión automáticamente:

- **Normal:** sonrisa suave
- **Escuchando:** ojos más abiertos con destello y boca en "o"
- **Hablando:** boca abierta mientras suena la voz sintética, con un pequeño rebote animado

### Burbuja flotante en la esquina

Activa la casilla **"Aparecer sobre otras apps"** y concede el permiso de superposición (Android lo pide una sola vez). A partir de entonces, cada vez que le hables, la asistente aparecerá en la **esquina superior derecha de la pantalla sobre cualquier aplicación** mientras escucha o responde, y desaparecerá sola al terminar. La burbuja es no táctil: nunca bloquea los toques ni los botones del teléfono.

Para personalizar el personaje solo hay que editar los tres XML en `app/src/main/res/drawable/` (colores, pelo, ojos, vestido...).

## Próximos pasos posibles

- Wake word ("oye asistente") con Porcupine (gratis para uso personal)
- Burbuja flotante para activar la escucha desde cualquier app
- Control de botones dentro de otras apps (requiere `canRetrieveWindowContent=true`)
