# PROYECTO: SMART READER V1.0

> Especificación original conservada íntegra. No se eliminan funcionalidades sin autorización del propietario.
> Las secciones marcadas **[AÑADIDO]** son requisitos posteriores del propietario.

## 0. REQUISITO PRIORITARIO: ARQUITECTURA OFFLINE-FIRST

La tableta Android 4.2.2 tendrá acceso a internet muy pocas veces.

- La aplicación debe iniciar sin conexión y sin depender del servidor.
- Permitir utilizar la biblioteca personal sin crear una cuenta online.
- Guardar libros, configuraciones, historial, notas y sesiones de estudio en almacenamiento local y SQLite.
- No exigir autenticación online cada vez que se abra la aplicación.
- Conservar las solicitudes pendientes de traducción, exámenes y sincronización incluso después de apagar el dispositivo.
- Cuando exista internet, solicitar autorización antes de transferir contenido.
- Permitir seleccionar exactamente qué información descargar o sincronizar.
- Implementar descargas parciales y reanudables.
- Permitir importar y exportar libros, traducciones y cuestionarios mediante USB, tarjeta SD o archivos locales.
- Evitar servicios permanentes en segundo plano que consuman batería, memoria o datos.
- Nunca bloquear las funciones locales por falta de conexión con el servidor.
- Priorizar motores locales compatibles con API 17.
- Mantener las conexiones externas cifradas.

El servidor será complementario. El núcleo de Smart Reader deberá funcionar de manera autónoma.

## 1. Objetivo

Desarrollar una aplicación Android de lectura, biblioteca digital comunitaria, concentración, traducción y estudio inteligente.

La aplicación debe ser ligera, modular, segura y compatible con tabletas antiguas.

## 2. Requisitos técnicos

- Lenguaje principal: Java.
- Sistema de compilación: Gradle.
- minSdk: 17 (Android 4.2.2).
- targetSdk: 35.
- Package: com.smartreader.app.
- Base de datos local: SQLite.
- Base de datos central: Firebase mediante una API intermediaria segura y compatible.
- Almacenamiento central de libros: Cloud Storage.
- Compatibilidad con orientación horizontal y vertical.
- Funcionamiento prioritariamente offline.
- Evitar dependencias incompatibles con API 17.
- Mantener el proyecto independiente de otras aplicaciones.

## 3. Diseño visual

Crear una interfaz elegante, ligera y profesional.

- Tema oscuro.
- Tema claro.
- Tema sepia para lectura.
- Colores principales: azul oscuro, dorado y crema.
- Botones grandes.
- Iconos intuitivos.
- Menús adaptados a tabletas y celulares.
- Interfaz disponible en español, inglés y portugués.

## 4. Usuarios y autenticación

Permitir:

- Crear cuenta con nombre de usuario y contraseña.
- Iniciar y cerrar sesión.
- Recuperar contraseña mediante un método seguro.
- Editar perfil.
- Sincronizar información personal.
- Mantener acceso offline a libros previamente descargados.

Roles:

- ADMIN.
- USER.

Validar todos los permisos en el servidor, no solamente en la interfaz.

## 5. Sistema de tres bibliotecas

### Biblioteca personal

Cada usuario, incluyendo el administrador, tendrá una biblioteca privada.

Permitir:

- Agregar libros.
- Editar información.
- Crear categorías personales.
- Organizar y mover libros.
- Eliminar libros.
- Leer sin autorización administrativa.
- Enviar voluntariamente libros al catálogo administrativo.

Los libros personales no deben ser visibles para otros usuarios ni para el administrador, salvo que el propietario autorice compartirlos.

### Biblioteca administrativa

Disponible exclusivamente para administradores autorizados.

Recibir todos los libros enviados voluntariamente por los usuarios para compartir.

Organizar por categorías y subcategorías.

Permitir:

- Revisar libros.
- Modificar información.
- Cambiar categorías.
- Detectar duplicados.
- Aprobar publicaciones.
- Publicar o retirar libros.
- Mantener libros reservados.
- Solicitar correcciones.
- Administrar traducciones.
- Copiar libros a la biblioteca personal del administrador cuando esté permitido.
- Registrar quién agregó y aprobó cada libro.

### Biblioteca pública

Mostrar exclusivamente los libros publicados por el administrador.

Permitir:

- Buscar libros.
- Filtrar por categoría, autor e idioma.
- Descargar libros.
- Consultar información.
- Agregar libros a la biblioteca personal.
- Consultar traducciones disponibles.

Publicar únicamente contenido autorizado para distribución.

## 6. Información de los libros

Cada libro debe incluir:

- Identificador único.
- Portada.
- Título.
- Subtítulo.
- Autor.
- Biografía del autor.
- Descripción.
- Sinopsis.
- Categoría y subcategoría.
- Año de publicación.
- Idioma original.
- Idiomas disponibles.
- Número de páginas.
- Número de capítulos.
- Formato.
- Tamaño del archivo.
- Estado de publicación.
- Usuario que lo agregó.
- Fecha de creación.

Permitir edición manual y extracción automática de metadatos cuando sea posible.

## 7. Importación y escaneo

Soportar:

- PDF.
- EPUB.
- TXT.
- Fotografías de páginas.
- Documentos escaneados.

Implementar un sistema modular para:

- Extracción de texto.
- OCR.
- Identificación de portada.
- Detección de títulos y capítulos.
- Identificación de prólogos, introducciones, índices y conclusiones.
- División de contenido en páginas.
- Generación de índices navegables.
- Conservación de imágenes y estructura original.

Mantener las páginas originales de los PDF.

Permitir corregir manualmente capítulos e índices detectados.

## 8. Motor de lectura

Implementar:

- Navegación por páginas.
- Navegación por capítulos.
- Índice interactivo.
- Búsqueda dentro del libro.
- Marcadores.
- Notas personales.
- Ajuste del tamaño de letra.
- Ajuste de contraste.
- Ajuste de separación entre líneas.
- Modos claro, oscuro y sepia.
- Pantalla completa.
- Indicador de progreso.
- Guardado automático de página, capítulo y posición exacta.
- Recuperación de la última lectura.

Guardar posiciones mediante identificadores de contenido para evitar perder el progreso cuando cambie el tamaño de letra.

## 9. Modo FOCUS

Crear un modo especial de concentración.

Funciones:

- Resaltar la línea que se está leyendo.
- Atenuar el texto restante.
- Aumentar contraste y grosor de letras.
- Ajustar separación de palabras y líneas.
- Seleccionar manualmente la línea actual.
- Avanzar y retroceder líneas.
- Avance automático con velocidad configurable.
- Ocultar elementos innecesarios.
- Guardar configuración personal.

Permitir activar o desactivar Focus durante la lectura.

## 10. Modo READ ME

Implementar lectura en voz alta mediante TextToSpeech compatible con el dispositivo.

Funciones:

- Reproducir.
- Pausar.
- Continuar.
- Detener.
- Avanzar y retroceder.
- Cambiar velocidad.
- Seleccionar idioma y voz disponible.
- Resaltar el fragmento narrado.
- Guardar posición de narración.
- Leer textos originales y traducidos.

Comprobar disponibilidad de motores de voz e idiomas.

Si no existe soporte para resaltado por palabra, utilizar seguimiento por oración o párrafo.

## 11. Modo ESTUDIO

Permitir activar y desactivar sesiones de estudio.

Registrar:

- Libro.
- Capítulo.
- Páginas estudiadas.
- Fragmentos leídos durante la sesión.
- Fecha.
- Tiempo activo.
- Notas.
- Progreso.

Al finalizar, ofrecer:

- Realizar examen ahora.
- Guardar examen para después.
- Continuar estudiando.
- Revisar resumen.

Generar cuestionarios exclusivamente sobre el contenido registrado durante la sesión.

Tipos de preguntas:

- Selección múltiple.
- Verdadero o falso.
- Preguntas abiertas.
- Comprensión lectora.
- Conceptos importantes.

Mostrar resultados, explicaciones, errores y recomendaciones de repaso.

Guardar historial de exámenes y permitir repetirlos.

Si no hay internet, conservar la sesión para generar el examen posteriormente.

**[AÑADIDO] Exámenes sin conexión:** los exámenes deben poder hacerse sin estar en línea. Si es necesario para evitar el uso de Internet, la app permitirá **un solo capítulo por examen**.
Notas de diseño (a confirmar en la Fase 9): el generador local usará reglas deterministas sobre el texto del capítulo y se rotulará como "generado localmente"; nunca se presentará como resultado de IA. La IA externa (sección 14) queda como mejora opcional y solo con autorización del usuario.

## 12. Traducciones

Idiomas iniciales:

- Español.
- Inglés.
- Portugués.

Permitir:

- Traducir palabras.
- Traducir párrafos.
- Traducir páginas.
- Traducir capítulos.
- Traducir libros completos.
- Detectar idioma original.
- Lectura bilingüe.
- Alternar entre original y traducción.
- Utilizar Focus y Read Me con traducciones.
- Realizar exámenes en el idioma seleccionado.

Conservar siempre el archivo original.

Guardar traducciones localmente para lectura offline.

## 13. Administrador de descargas

Cuando exista conexión a internet, detectar traducciones y exámenes pendientes.

Preguntar al usuario antes de iniciar transferencias.

Permitir seleccionar:

- Libros.
- Capítulos.
- Idiomas.
- Traducciones pendientes.
- Exámenes pendientes.
- Descargar solamente mediante Wi-Fi.
- Descargar ahora.
- Posponer.

Mostrar consumo estimado de datos cuando sea posible.

Implementar:

- Cola de descargas.
- Pausa y reanudación.
- Control de progreso.
- Compresión.
- Prevención de duplicados.
- Recuperación de descargas interrumpidas.
- Verificación de integridad.

No realizar transferencias de contenido ni solicitudes de IA sin autorización.

## 14. Inteligencia artificial

Crear una capa independiente para servicios de IA.

Funciones previstas:

- Traducciones.
- Generación de cuestionarios.
- Evaluación de respuestas abiertas.
- Resúmenes.
- Identificación de capítulos.
- Extracción de información bibliográfica.

Procesar estas funciones externamente cuando el hardware antiguo no pueda ejecutarlas.

No almacenar claves de API dentro de la APK.

Utilizar un backend seguro.

No simular resultados de IA cuando el servicio no esté disponible.

## 15. Seguridad

- Contraseñas gestionadas mediante autenticación segura.
- Nunca almacenar contraseñas en texto plano.
- Separación de datos por usuario.
- Validación de permisos en el servidor.
- Protección de bibliotecas personales.
- Protección de notas, exámenes e historial.
- Conexiones cifradas.
- Validación de archivos importados.
- Control de almacenamiento.
- Registro de acciones administrativas.
- No desactivar validaciones TLS para conseguir compatibilidad con Android antiguo.

Si Android 4.2.2 no puede establecer una conexión segura, mantener las funciones locales y documentar la limitación.

## 16. Pantallas principales

1. Splash Screen.
2. Login.
3. Registro.
4. Recuperación de contraseña.
5. Inicio.
6. Biblioteca personal.
7. Biblioteca pública.
8. Biblioteca administrativa.
9. Importar libro.
10. Escanear libro.
11. Ficha del libro.
12. Editor de información.
13. Lector.
14. Índice de capítulos.
15. Focus.
16. Read Me.
17. Modo Estudio.
18. Exámenes.
19. Exámenes pendientes.
20. Resultados.
21. Historial.
22. Estadísticas.
23. Traductor.
24. Centro de descargas.
25. Notas y marcadores.
26. Perfil.
27. Ajustes.
28. Administración de usuarios.
29. Administración de categorías.
30. Administración de publicaciones.

## 17. Organización del código

Paquetes (bajo `com.smartreader.app`): auth, database, library, reader, scanner, focus, speech, study, exams, translation, downloads, admin, network, security, models, repositories, settings, utils.
Paquete adicional: `ui` (actividades y navegación). Mantener una arquitectura modular y documentada.

## 18. Orden de desarrollo

- FASE 1: Estructura, Gradle, recursos, navegación y diseño inicial.
- FASE 2: SQLite, biblioteca personal e importación de libros.
- FASE 3: Motor de lectura, capítulos, historial y marcadores.
- FASE 4: Focus y Read Me.
- FASE 5: OCR y escaneo.
- FASE 6: Backend, autenticación y bibliotecas compartidas.
- FASE 7: Panel administrativo.
- FASE 8: Traducciones y descargas.
- FASE 9: Estudio, inteligencia artificial y exámenes.
- FASE 10: Seguridad, optimización y pruebas.

## Instrucciones de ejecución

- Avanzar fase por fase; esperar autorización antes de comenzar la siguiente.
- No eliminar funcionalidades de la especificación sin autorización.
- No marcar funciones como terminadas si solo existen interfaces visuales.
- No hacer commit ni push automáticamente.
- Verificar compatibilidad de dependencias con API 17; compilar y corregir errores antes de continuar.
