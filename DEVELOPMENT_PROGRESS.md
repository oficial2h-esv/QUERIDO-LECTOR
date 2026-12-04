# DEVELOPMENT_PROGRESS

## Estado: FASE 4 codificada (Focus y Read Me; compila, sin probar en dispositivo). Falta autorización para la FASE 5

## FASE 3: qué existe realmente

| Elemento | Estado |
|---|---|
| SQLite v2 (migración): `reading_progress`, `bookmarks`, `notes` (con ON DELETE CASCADE) | Hecho; sin probar migración en dispositivo |
| Lector de TXT (detecta Capítulo/Chapter/Prólogo/Parte/romanos; une líneas cortadas a mano; divide textos sin títulos en partes) y de EPUB (orden del spine, títulos del índice NCX/nav, entidades HTML) | Hecho; 6 pruebas unitarias OK; **sin probar con libros reales en tableta** |
| Páginas: maquetación con `StaticLayout` y paginación por líneas; táctil (bordes y deslizar), teclas de volumen | Hecho; sin probar en dispositivo |
| Navegación por páginas y capítulos, índice interactivo, barra de progreso con salto | Hecho |
| Búsqueda dentro del libro (resaltado y salto al resultado) | Hecho (límite 100 resultados) |
| Marcadores y notas (crear en el lector; listar, editar, borrar, abrir en su posición) | Hecho |
| Tamaño de letra, interlineado, contraste, modos claro/oscuro/sepia, pantalla completa | Hecho |
| Guardado automático y recuperación de la posición (capítulo + carácter, no depende del tamaño de letra) | Hecho |
| Historial de lectura | Hecho |

### Pendiente de la Fase 3 (honesto)
- **PDF**: lector propio con PDFium (`pdfium-android 1.9.0`, Apache 2.0, API 14+; ABIs armeabi-v7a, arm64-v8a, x86): páginas originales, zoom (doble toque), arrastre, índice del PDF, marcadores, notas, progreso y modos claro/oscuro/sepia. Si un PDF está dañado o con contraseña: botón "Abrir con otro lector" (`BookFileProvider`). **Compila con la cadena alternativa; Gradle y dispositivo sin verificar.**
- **PDF en modo texto** (adelanto de Fase 5; código completo y compilado, sin probar en dispositivo):
  - Pantalla "Texto del PDF" (`PdfPrepareActivity`): extrae el texto incrustado con PDFBox-Android 2.0.27 (API 14+; sin BouncyCastle, así que los PDF cifrados no se extraen) y lo guarda por página en SQLite (`page_text`, DbHelper v3).
  - OCR local con Tesseract (tess-two 9.1.0, API 16+) para páginas sin texto. Los idiomas (spa/eng/por, modelos 3.04.00, ~50 MB) van **incluidos en el APK** (assets/tessdata, descargados por el CI y excluidos de git) y se copian al almacenamiento de la app la primera vez que se usan: sin internet ni celular. Descarga HTTPS o importación de archivo quedan solo como opción de respaldo.
  - "Texto" en el lector PDF abre el lector de texto con capítulo = página: búsqueda, tamaño de letra, marcadores, notas y progreso. "Original" vuelve a la página PDF.
  - Pendiente: calidad y velocidad del OCR en tabletas viejas sin medir; sin detección automática de capítulos en PDF (un capítulo por página); Focus y Read Me funcionan sobre este texto (modo «Texto»); sin soporte para tabletas MIPS ni ARM v5.
- EPUB: solo texto; no muestra imágenes ni formato original.
- Número de páginas del libro no se guarda (depende del tamaño de letra); sí se guarda el número de capítulos al abrirlo.
- Detección de prólogos/índices/conclusiones solo por palabras clave en TXT.
- Corrección manual de capítulos/índice detectados: pendiente.
- Subrayado/notas sobre texto seleccionado: la nota se ancla a la página actual.
- Estadísticas (pantalla 22) pendientes (Fase 9).

## FASE 2 (completada)

## FASE 2: qué existe realmente

| Elemento | Estado |
|---|---|
| SQLite (`DbHelper`, esquema v1: `books` con los 22 campos de §6, `categories` con subcategorías, índice único por propietario + hash) | Hecho; DDL validado contra SQLite real (duplicados bloqueados, categoría borrada deja libros sin categoría) |
| Repositorios `BookRepository`, `CategoryRepository` (toda consulta filtra por `owner_id`) | Hecho; **no probados en dispositivo** |
| Biblioteca personal: lista, filtro por categoría, crear categoría/subcategoría, eliminar categoría | Hecho; sin probar en dispositivo |
| Importar PDF / EPUB / TXT: copia a memoria privada, validación de contenido (cabecera PDF, ZIP+container EPUB, TXT sin NUL), límite 300 MB, control de espacio, detección de duplicados SHA-256 | Hecho; validador con pruebas unitarias (5), importador sin probar en dispositivo |
| Selector de archivos: sistema (API 19+: USB/SD/descargas) y explorador propio (API 17-18) | Hecho; sin probar en dispositivo |
| Metadatos automáticos EPUB (título, autor, idioma, descripción, año) | Hecho; sin probar con EPUB reales |
| Ficha del libro, editor (incluye mover de categoría) y eliminar libro (borra el archivo) | Hecho; sin probar en dispositivo |
| GitHub Actions (`.github/workflows/android.yml`): pruebas, APK debug, lint, sube APK como artefacto | Escrito; **aún no ejecutado** (requiere subir el proyecto) |

### Pendiente de la Fase 2 (honesto)
- Metadatos automáticos de TXT (solo título por nombre de archivo). PDF: título, autor, asunto y número de páginas desde el propio archivo (hecho, sin probar con PDF reales).
- Portadas: **hechas, compiladas, sin probar en dispositivo**: PDF = primera página, EPUB = imagen declarada en el OPF, TXT o si falla = portada generada (azul/dorado/crema con título y autor). Se crean al importar y, para libros anteriores, al mostrarlos. Pendiente: elegir portada manualmente en el editor.
- Enviar al catálogo administrativo (Fases 6-7).
- Exportar libros a USB/SD (importar sí está; exportar queda pendiente).
- Lista de libros sin miniaturas.

## Estado anterior: FASE 1 completada

## FASE 1: qué existe realmente

| Elemento | Estado |
|---|---|
| Estructura Gradle (AGP 8.7.3, Gradle 8.9, compileSdk/targetSdk 35, minSdk 17, Java 8) | Hecho (ver limitación de compilación) |
| 18 paquetes + `ui`, documentados con `package-info.java` | Hecho (vacíos salvo `settings`, `utils`, `ui`) |
| Recursos es/en/pt (30 títulos de pantalla + ajustes) | Hecho |
| Temas oscuro / claro / sepia (azul oscuro, dorado, crema) | Hecho y funcional |
| Cambio de tema e idioma en Ajustes, guardado en SharedPreferences | Funcional |
| Splash → Inicio (cuadrícula 2/3/4 columnas según tamaño y orientación) | Funcional |
| Navegación a las 30 pantallas | Solo Splash, Inicio y Ajustes son reales. Las otras 27 abren un marcador que indica "Pendiente · Fase N". **No están implementadas.** |
| Inicio sin cuenta, sin red, sin servicios | Hecho (el manifiesto no declara INTERNET ni servicios) |
| Prueba unitaria (`NavigationModelTest`, 3 casos) | Pasa |

## Compatibilidad de dependencias con API 17

- Dependencias de runtime: **ninguna**. Solo framework Android (Activity, Holo, GridLayout API 14, `createConfigurationContext` API 17, SharedPreferences).
- Se evitó AndroidX/AppCompat/Material (versiones recientes exigen minSdk 19-21) para garantizar API 17.
- Solo prueba: `junit:junit:4.13.2` (JVM, no va en el APK).
- Java 8 de código fuente; sin `java.time`, streams ni APIs posteriores a API 17. R8/D8 desugar lambdas, pero la Fase 1 usa clases anónimas.
- Íconos vectoriales: AGP genera PNG para API < 21 (comportamiento por defecto con minSdk 17).

## Decisiones técnicas

1. Offline-first: la app inicia sin red ni login; el manifiesto no pide INTERNET (se añadirá en la fase de red, solo HTTPS).
2. `usesCleartextTraffic=false` y `allowBackup=false` desde el inicio.
3. Sin AppCompat: temas `Theme.Holo.*.NoActionBar` y atributos propios (`srSurface`, `srAccent`, …) para los 3 temas.
4. Tema e idioma se aplican en `BaseActivity` (antes de crear vistas) y se reinicia Inicio/Ajustes al cambiar.
5. Paquete extra `ui` para actividades y navegación (la lista original no tenía capa de UI).
6. **[AÑADIDO]** Nombre visible de la app: **Querido Lector** (el package sigue siendo `com.smartreader.app` según la especificación).
7. **[AÑADIDO]** Exámenes 100 % offline, un capítulo por examen (ver spec §11).

## Errores y limitaciones del entorno (importante)

- **Compilación con Gradle/AGP NO verificada en este entorno.** `dl.google.com` está bloqueado, así que Gradle no puede descargar el plugin de Android. La configuración Gradle está escrita pero no ejecutada; se verificará en GitHub Actions (no hay `gradlew`; el workflow instala Gradle 8.9).
- La compilación se verificó con una cadena alternativa (aapt2 + javac 17 con `-source/-target 8` + dx + zipalign + apksigner), script fuera del proyecto: `/root/tools/build.sh`. Resultado: APK `com.smartreader.app`, minSdk 17, targetSdk 35, 0 errores; prueba unitaria OK (3/3).
- Con esa cadena el ícono vectorial no se convierte a PNG (lo hace AGP). Hay que confirmarlo en la primera compilación Gradle real.
- `android.jar` 35 viene de un repositorio comunitario de GitHub (no del SDK oficial); `aapt2` de Debian es 29.0.3.
- Lint y pruebas en emulador/tableta: **no ejecutados**. Falta probar en Android 4.2.2 real.
- Posible fallo: `fitsSystemWindows` con targetSdk 35 (borde a borde forzado en Android 15) sin verificar visualmente.

## Funciones pendientes (todas las demás)

- Íconos intuitivos por sección (hoy solo texto; hay un ícono de la app).
- Fases 2 a 10 completas: SQLite, importación, lector, OCR de cámara, backend/auth, administración, traducciones, descargas, estudio, exámenes, IA, seguridad.
- Importar/exportar por USB/SD/archivos locales (Fase 2 y 8).
- Compilación Gradle y pruebas en dispositivo.

## Registro

- Fase 4 codificada (compila; 3 pruebas nuevas de división de oraciones). **Sin probar en dispositivo.**
  - Focus (`PageView` + `ReaderActivity`): línea resaltada, resto atenuado, letras más gruesas, separación de palabras y líneas, selección tocando la línea, avance/retroceso por líneas (cruza páginas y capítulos), botones de volumen, avance automático con palabras/min, ocultar botones y ajustes guardados (`AppSettings`).
  - Read Me (`speech/SpeechController`, `SentenceSplitter`): TextToSpeech del dispositivo, reproducir/pausar/continuar/detener, oración anterior/siguiente, velocidad, idioma es/en/pt, motor y voz (voces solo Android 5+), comprobación de motor e idioma con aviso para instalar datos de voz. El resaltado es **por oración** (permitido por la especificación). Guarda la posición en el progreso de lectura. Se pausa al salir de la pantalla; sin servicios en segundo plano.
  - Limitación: en PDF solo funcionan sobre el modo «Texto» (texto extraído u OCR), no sobre la imagen de la página. «Leer textos traducidos» depende de la Fase 8.
  - Limitación: si el dispositivo no tiene motor de voz o el idioma, Read Me no puede hablar (se avisa; no se simula).

- Fase 3 (PDF con PDFium añadido): APK ~60 MB (PDFium + Tesseract + idiomas OCR).
- Fase 3 codificada: compila con la cadena alternativa y 14 pruebas unitarias pasan. Sin probar en dispositivo.
- Fase 1 hecha. Fase 2 hecha (compila con la cadena alternativa; 8 pruebas unitarias OK). Sin commit ni push (no es repositorio git).
- **v1.0.2** — Narración con Focus dinámico (oración activa, palabras iluminadas, auto-desplazamiento, tocar para elegir inicio; sincronía aproximada en API 17), selector de motor/idioma/género/voz con velocidad, tono y prueba, preservación literaria en extracción PDF/OCR (párrafos, sangrías, versos, diálogos, estilos), pausas literarias con control de intensidad y botón «Volver a escanear» que conserva progreso, marcadores y notas (BD v4). Sin probar en dispositivo.
- **v1.0.3** — Karaoke letra por letra (dorado = narrado, atenuado = pendiente) en Focus y Read Me, con estimación por caracteres cuando el motor no da tiempos; perfil «Narrador literario» y selector de voces con muestra previa, aviso de voces no naturales y búsqueda de motores naturales; comparación página original/texto extraído con reescaneo por página; traducción real (BD v5, tabla `translations` independiente del original, detección de idioma, descarga con confirmación por internet y lectura sin conexión). El motor de voz solo recibe texto del idioma elegido. Sin probar en dispositivo; el servicio de traducción en línea no se pudo probar desde el entorno de desarrollo.

## v1.0.4
- Focus: karaoke dorado en la linea con foco, al ritmo de las palabras por minuto.
- Historial: guarda y muestra la ultima linea leida (BD v6, `last_line`).
- PDF: fotos/ilustraciones recortadas del original (PDFium + deteccion PDFBox), guardadas en `files/figures/<libro>/` y mostradas sobre el texto de la pagina.
- Ajustes del lector: opcion "Ver el texto en cursiva".

## v1.0.5
- Focus: el karaoke y el avance automatico respetan las pausas de comas, puntos, puntos suspensivos, dos puntos y guiones (FocusTiming), con la intensidad de pausas literarias.

## v1.0.6
- PDF: fotos a pantalla completa (con su pie) cuando la imagen ocupa la pagina; las demas se muestran arriba o abajo segun su posicion original.

## v1.0.7
- Corrige "Failed resolution of ArrayMap" al abrir libros: PDFium necesita support-compat (antes excluido). Las fotos ya no pueden impedir abrir un libro.

## v1.0.8
- Version visible (pequena) en las cabeceras y en el lector.

## v1.0.9
- Inicio: Escanear libro, Focus, Read Me y Traductor ya no figuran como Pendiente; abren biblioteca o el ultimo libro leido.
