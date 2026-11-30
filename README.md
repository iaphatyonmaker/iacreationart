# Voz para Papás 🎤

Aplicación Android ligera que permite controlar el teléfono con la voz, pensada para personas mayores. Sin dependencias externas: APK muy pequeño (~300 KB en release).

- **Idioma de comandos:** español
- **Compatibilidad:** Android 5.0 (API 21) hasta Android 16
- **Offline:** el reconocimiento de voz prefiere modo offline en Android 6+, y la voz sintética (respuestas) es nativa del sistema
- **Avatar:** personaje chibi anime dibujado en vector (3 expresiones: normal, escuchando y hablando), menos de 8 KB en total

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

La asistente es un personaje tipo chibi anime (`avatar_idle / _listening / _talking.xml`) dibujado 100% con `VectorDrawable`, sin imágenes PNG: cambia de expresión automáticamente:

- **Normal:** sonrisa suave
- **Escuchando:** ojos más abiertos y boca en "o"
- **Hablando:** boca abierta mientras suena la voz sintética, con un pequeño rebote animado

Para personalizar el personaje solo hay que editar esos tres XML en `app/src/main/res/drawable/` (colores, pelo, ojos...).

## Próximos pasos posibles

- Wake word ("oye asistente") con Porcupine (gratis para uso personal)
- Burbuja flotante para activar la escucha desde cualquier app
- Control de botones dentro de otras apps (requiere `canRetrieveWindowContent=true`)
