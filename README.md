# Lumen para Windows

Una criatura digital que vive en tu escritorio: ojos luminosos, emociones, personalidad propia y vida autónoma.
Inspirada en la experiencia de una mascota-pantalla, con identidad visual y código originales.

Todo funciona **sin Internet** y **en tu PC**. Código: Kotlin + Java2D/Swing.

---

## Cómo obtener el .exe (no necesitas instalar nada)

Windows no se puede compilar desde Linux, así que el instalador lo genera GitHub gratis:

1. Crea un repositorio en GitHub y sube esta carpeta (`git init`, `git add .`, `git commit`, `git push`).
2. Entra en la pestaña **Actions** → **Build Lumen para Windows** → **Run workflow**.
3. Al terminar (≈ 5 min), descarga el artefacto **Lumen-Windows**. Trae:
   - `Lumen-Windows-portable.zip`: descomprime y abre `Lumen\Lumen.exe`. **Incluye su propio Java.**
   - `Lumen-1.0.0.msi`: instalador con acceso directo en el menú Inicio.

Windows SmartScreen puede avisar de «editor desconocido» porque el programa no está firmado digitalmente: *Más información → Ejecutar de todas formas*.

## Cómo compilarlo tú (opcional)

Necesitas JDK 17 o superior.

```
gradlew run            # abrir la app
gradlew selfTest       # 140 pruebas automáticas
gradlew installDist    # genera build\install\Lumen\bin\Lumen.bat
```

## Cómo se usa

No hay botones. La criatura es la pantalla.

| Gesto | Qué pasa |
|---|---|
| Mover el cursor | Te sigue con la mirada |
| Clic | Reacciona (sobre los ojos se sorprende) |
| Doble clic | Se alegra |
| Mantener pulsado sobre los ojos | Se le tapan los ojos; cada personalidad reacciona distinto |
| Mantener pulsado en otro sitio | Se relaja y se deja querer |
| Arrastrar despacio sobre los ojos | Caricia (aumenta el vínculo y la hace menos tímida) |
| Arrastre rápido | Mira hacia donde la lanzaste |
| Arrastrar la ventana bruscamente | Se marea (hace de «sacudir el móvil») |
| Clic derecho | Menú: ajustes, pantalla completa, modo flotante, siempre encima |
| `F11` / `Esc` / `F2` | Pantalla completa / salir / ajustes |

**Modo flotante (compañero):** ventana pequeña sin bordes, siempre encima. Para moverla, mantén `Alt` y arrastra.
**Cerrar la ventana** la deja viva en la bandeja del sistema (configurable) con la mitad de consumo.

## Qué hace

- **11 emociones** (felicidad, tristeza, enojo, miedo, sorpresa, curiosidad, aburrimiento, sueño, relajación, cariño y estrés) que se mezclan, se inhiben entre sí y decaen solas.
- **69 animaciones** combinables (parpadeos, miradas, expresiones, sueño, reacciones, sociales y raras), con transiciones suaves. Para añadir una nueva basta una entrada en `ClipLibrary.kt`.
- **Vida autónoma:** parpadea, mira alrededor, bosteza, se estira, se aburre, se duerme (antes de noche o con poca interacción) y se despierta. Penaliza repetir la misma animación.
- **Personalidad que evoluciona** (tímida, curiosa, juguetona, tranquila, rebelde): cambia con tus caricias, molestias, ruido ambiente y visitas. Aprende **a qué horas sueles estar**. Cada instalación empieza con una personalidad distinta.
- **Vínculo:** crece al acariciarla, volver cada día y conocer otras criaturas. Desbloquea animaciones raras/épicas y colores.
- **Personalización:** 10 colores (algunos se desbloquean), 4 estilos de ojo, personalidad inicial, sensibilidad de ventana/sonido/cámara, comportamiento nocturno, modo reposo con atenuación y deriva anti-quemado de pantalla.

## Sensores en un PC (limitaciones, dichas con claridad)

| En el móvil | En Windows | Estado |
|---|---|---|
| Acelerómetro / giroscopio | **No existen en un PC.** Alternativa: arrastrar la ventana bruscamente = sacudida; el cursor = mirada | Hecho |
| Micrófono | Mide solo el volumen (golpes de sonido, ruido o silencio sostenidos) y se adapta al ruido de fondo del lugar | Hecho · apagado por defecto |
| Cámara + detección de caras | **Detección de presencia, no reconocimiento facial**: color de piel + movimiento sobre una imagen de 40×30 px. Puede fallar con fondos color piel o poca luz. ML Kit es de Android | Hecho · apagado por defecto · *probado con imágenes sintéticas; falta probar con tu webcam* |
| Temperatura ambiente | **Un PC no tiene sensor.** No se simula: la criatura usa la hora (día/noche) | No aplicable |
| Bluetooth LE entre móviles | Java en Windows no trae Bluetooth LE sin bibliotecas nativas. Alternativa: **red local (UDP)**; dos PCs en la misma Wi-Fi se detectan y reaccionan | Hecho · apagado por defecto |

> La primera vez que actives la detección de otras criaturas, el cortafuegos de Windows preguntará si permites Java/Lumen en redes privadas: acepta solo si quieres usarla.

## Privacidad

- Micrófono: no se graba ni se guarda audio; solo se calcula el volumen.
- Cámara: cada imagen se reduce, se analiza y se descarta. No se guardan fotos.
- Red local: solo un código aleatorio, la emoción y el color. Nada personal; no sale de tu red.
- Memoria: un archivo de texto en `%APPDATA%\Lumen\lumen.properties`. Borra el archivo para empezar de cero.

## Estructura

```
src/main/kotlin/app/lumen/
  creature/   Pose, Clip, ClipLibrary (69 animaciones), Emotion, EmotionEngine,
              Brain (cerebro autónomo), Personality, Appearance, EyeRenderer (Java2D)
  sensors/    AudioAnalyzer, MicMonitor, PresenceAnalyzer, WebcamMonitor
  net/        PeerLink (otras criaturas en la red local)
  data/       Settings, Store (persistencia local)
  ui/         CreaturePanel (gestos), MainWindow (modos, bandeja), SettingsDialog
src/test/kotlin/  SelfTest (63 pruebas), GuiTest (ventana real con ratón simulado), utilidades
packaging/        lumen.ico
.github/workflows/build-windows.yml
_android_parked/  Versión Android a medias (sensores de móvil), aparcada
```

## Estado de la verificación

Comprobado en un entorno Linux con el compilador de Kotlin 2.0.21: el código compila, **63/63 pruebas pasan**,
la ventana real se maneja con un ratón simulado (mirada, clic, mantener, caricia, menú, ajustes), y el
lanzador empaquetado con `jpackage` arranca.
**No comprobado:** que Gradle resuelva y compile el proyecto (aquí no hay acceso a Maven, así que compilé con el compilador de Kotlin directamente; el flujo de GitHub lo hará por primera vez), ejecución en Windows real, la webcam real, el micrófono real, la bandeja del sistema
y el instalador `.msi` (solo se pueden probar en Windows; el flujo de GitHub genera el `.exe`/`.msi`).
Si algo falla en tu PC, dime el mensaje o describe qué ves y lo corrijo.


---

## Novedades (fase 1)

- **Ojos aleatorios**: cada vez que abres Lumen elige color y estilo al azar (se puede desactivar).
- **Contraseña para cambiar la apariencia**: se crea dentro de la app (Ajustes → Apariencia). Solo se guarda un hash con sal; es un freno contra cambios casuales, no seguridad fuerte. Si la olvidas, borra las líneas `s.lockHash` y `s.lockSalt` de `%APPDATA%\Lumen\lumen.properties`.
- **Figura**: «Solo ojos» o «Estrella con ojos» (estrella de diseño propio, con los ojos en su pantalla negra).
- **Ojos de corazón** al recibir cariño y **ojos llorosos** cuando se la regaña o hay mucho ruido sostenido.
- **Clima**: Ajustes → Clima. Busca tu ciudad (p. ej. Armenia, Quindío); por defecto avisa una vez al día si hay más de 27 °C (calor) o menos de 20 °C (frío). Es lo único que usa Internet y es opcional.

## Pendiente (fase 2)

- Reconocer palabras habladas (requiere un modelo local de voz) y gestos de manos con la cámara (corazón con las dos manos, gesto ofensivo). Hoy el micrófono solo mide volumen y la cámara detecta presencia, no reconoce caras ni gestos.

---

## Estrella flotante (fase 1.5)

Clic derecho → **Estrella flotante (arrastrable)**. Lumen se abre así la próxima vez.

- Solo se ve la figura: sin bordes, sin barra de título y con fondo transparente real (RGBA por píxel). La pantalla de la estrella ahora es un círculo.
- Mantén pulsado y arrastra para moverla por todo el escritorio, esquinas incluidas. Un clic sin arrastrar sigue siendo un toque.
- La rueda del ratón cambia su tamaño.
- Está siempre encima de otras ventanas, pero no te quita el uso normal del equipo.
- Recuerda su última posición y tamaño al cerrar y volver a abrir (si el monitor ya no existe, aparece en la esquina inferior derecha).
- Para volver a la ventana normal: clic derecho → *Volver a ventana normal* (o la tecla Esc). Salir: clic derecho → *Salir*, o el icono de la bandeja.
- Si Windows no admite ventanas translúcidas, usa un fondo negro como alternativa.

---

## Más expresiva, mimos y mareo

- **Más expresiva:** acciones espontáneas más frecuentes y variadas (guiños, risitas, destellos, saltos); cada toque tiene su propia reacción. Los mimos la consuelan y le quitan la tristeza.
- **Llora mucho menos:** hablar fuerte ya no la hace llorar. Solo lo hacen muchos ruidos fuertes seguidos, y como máximo una vez por minuto.
- **Fijar o soltar la estrella** (clic derecho en modo flotante): *Fijar la estrella (para acariciarla)* → arrastrar sobre ella la acaricia y no se mueve (con **Alt + arrastrar** se mueve igualmente). Desmarcado → arrastrar la mueve por el escritorio. Por defecto viene fijada.
- **Mareo:** si la mueves rápido y durante un rato, se marea (ojos en espiral, cabeza bamboleando). La sensibilidad es la de «Sacudir la ventana» en Ajustes.
- **Clima:** con frío tiembla con los ojos apretados, sin lágrimas ni tristeza; con calor tiene los párpados pesados, jadea y le salen gotas de sudor.

---

## Tamaño y clima (última versión)

- **Tamaño de la estrella flotante** (160–800 px), de cuatro formas: rueda del ratón (o touchpad), teclas **+** y **−**, clic derecho → *Tamaño de la estrella* (con tamaños Pequeña / Mediana / Grande / Enorme), o el deslizador en Ajustes → Ventana. Se guarda.
- **Frío** y **calor** ahora son muy distintos: frío = ojos azul hielo, pequeños y apretados, con temblor rápido; calor = ojos naranja, párpados pesados mirando hacia abajo, jadeo lento y gotas de sudor.
- En Ajustes → Clima hay botones para **probar la animación de calor** y **la de frío** sin esperar a que cambie el tiempo.
