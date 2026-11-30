# Voz para Papás 🎤

Aplicación Android ligera que permite controlar el teléfono con la voz, pensada para personas mayores. Sin dependencias externas: APK muy pequeño (~300 KB en release).

- **Idioma de comandos:** español
- **Compatibilidad:** Android 5.0 (API 21) hasta Android 16
- **Offline:** el reconocimiento de voz prefiere modo offline en Android 6+, y la voz sintética (respuestas) es nativa del sistema
- **Avatar:** chica anime de cuerpo entero estilo "chica del hielo", ilustrada con IA en calidad HD, con 9 emociones, saludo con la manita y animaciones en las esquinas de la pantalla
- **Verificado:** proyecto compilado con éxito (Gradle 8.7, AGP 8.5.2, Kotlin 1.9.24, SDK 34); APK probado con `aapt` y `apksigner`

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
| "enciende / apaga la linterna" | Linterna (Android 6+; en Android 5 usa el permiso de cámara) |
| "busca gatos en internet" / "busca X en YouTube" | Búsqueda web o de YouTube |
| "abre google.com" / "abre la página de X" | Abre páginas web |
| "qué tiempo hace" | Clima de tu zona por voz (Open-Meteo, gratis y sin registro) |
| "qué hora es" / "qué día es" | Responde hablando |
| "batería" | Nivel de batería |
| "ajustes" | Abre la configuración |
| "ponte feliz / triste / enojada / asustada / sorprendida / aburrida / sonrojada / celosa", "hazme reír" | Cambia de humor |
| "modo demo" | Muestra las 9 emociones una por una |
| "ayuda" | Lee todos los comandos disponibles |

## Descargar el APK listo para instalar

El APK ya compilado y firmado está en el repositorio:
[**apk/VozParaPapas-v1.1.apk**](apk/VozParaPapas-v1.1.apk) (~1,5 MB).

Copia ese archivo al teléfono, ábrelo y acepta "instalar de fuentes desconocidas".

## Peso del APK

| Versión | Peso |
|---|---|
| Debug (lista para instalar, incluida en el repo) | ~1,5 MB |
| Release firmada (con R8/minificación) | **~690 KB** |

Para comparar: una foto de WhatsApp pesa más que esta app completa.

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

La asistente es una chica anime de **cuerpo completo**, ilustrada con IA (generación de imágenes) en calidad HD (`app/src/main/res/drawable-nodpi/avatar_*.webp`): pelo azul claro largo, ojos azules grandes, abrigo rojo largo con pelaje blanco, camisa blanca, pantalón corto azul y botas rojas. Cambia de expresión automáticamente:

- **Normal:** sonrisa suave
- **Escuchando:** boca en "o" y destello de hielo
- **Hablando:** boca abierta mientras suena la voz sintética

### Emociones y saludo

La asistente tiene **9 emociones** dibujadas: feliz, risa, triste (con lagrimita), enojo (con símbolo de enfado), susto (con gota de sudor), sorpresa, aburrida, sonrojada y celosa (con mejillas hinchadas). Se muestran automáticamente:

- **Saludo con la manita** al abrir la app y cuando le dices "hola"
- **Triste** cuando no entiende un comando
- Y puedes pedirle que cambie de humor: "ponte feliz", "ponte triste", "enojate", "asústate", "sorpréndete", "ponte aburrida", "ponte sonrojada", "ponte celosa", "hazme reír"

### Animación en las esquinas

Con la casilla **"Aparecer sobre otras apps"** activada (permiso de superposición, se concede una sola vez):

1. Cuando le hablas, se **asoma por la esquina superior** de la pantalla (solo cabeza y hombros, como asomándose a mirar) sobre cualquier app.
2. Cuando responde, **baja deslizándose desde arriba y cae de pie con un pequeño rebote** en la esquina inferior derecha.
3. Al terminar, se desvanece sola.

La burbuja es no táctil (`FLAG_NOT_TOUCHABLE`): nunca bloquea los toques del teléfono. Ocupa solo una franja estrecha del lateral derecho, nunca toda la pantalla.

> Nota: el diseño está **inspirado en** el estilo de la luchadora de hielo de los juegos de lucha (Kula Diamond, SNK), pero es un personaje original. No se ha copiado el diseño exacto para evitar problemas de derechos de autor si la app se publica algún día.

Las ilustraciones están en `app/src/main/res/drawable-nodpi/` como WebP con transparencia (14 imágenes, ~640 KB en total): nítidas en cualquier pantalla y muy ligeras.

## Próximos pasos posibles

- Wake word ("oye asistente") con Porcupine (gratis para uso personal)
- Burbuja flotante para activar la escucha desde cualquier app
- Control de botones dentro de otras apps (requiere `canRetrieveWindowContent=true`)
