# DEVELOPMENT_PROGRESS

## Estado: FASE 2 completada (pendiente de autorización para la FASE 3)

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
- Metadatos automáticos de PDF y TXT (solo título por nombre de archivo; páginas y capítulos quedan en blanco).
- Portadas (el campo existe, no hay extracción ni selector) y botón "Leer" (Fase 3).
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
- Fases 2 a 10 completas: SQLite, importación, lector, Focus, Read Me, OCR, backend/auth, administración, traducciones, descargas, estudio, exámenes, IA, seguridad.
- Importar/exportar por USB/SD/archivos locales (Fase 2 y 8).
- Compilación Gradle y pruebas en dispositivo.

## Registro

- Fase 1 hecha. Fase 2 hecha (compila con la cadena alternativa; 8 pruebas unitarias OK). Sin commit ni push (no es repositorio git).
