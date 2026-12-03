# 👑 GodPad · Torneo del Poder (Enciclopedia Dragon Ball)

Aplicación móvil nativa para Android desarrollada en Java bajo los lineamientos de **Material Design 3** y **Material You (`DynamicColors`)**, inspirada en la **GodPad de Zeno-sama** de *Dragon Ball Super* como adaptación temática de la práctica Pokédex.

## 📋 Datos Académicos
* **Estudiante:** David Farid Castañeda Baltazar
* **Institución:** Tecnológico de Estudios Superiores del Oriente del Estado de México (TESOEM)
* **Carrera:** Ingeniería en Sistemas Computacionales
* **Asignatura:** DMD-2302 · Diseño y Desarrollo de Interfaces Móviles
* **Docente:** Gustavo Moisés Romero González
* **Fecha de entrega:** Diciembre 2026

---

## 🔍 1. Investigación y Arquitectura

### Fuente de datos y comunicación
La aplicación consulta en tiempo real la **API de MediaWiki** de *Dragon Ball Wiki en español* (`https://dragonball.fandom.com/es/api.php`) mediante peticiones HTTP GET (`HttpURLConnection`) ejecutadas en segundo plano con `ExecutorService` y sincronizadas con la interfaz mediante `Handler(Looper.getMainLooper())`.

### Estructura de paquetes (`com.example.godpadzenosama`)
* `GodPadApp.java`: Inicializa `DynamicColors.applyToActivitiesIfAvailable(this)` para adaptar la paleta cromática al fondo de pantalla del dispositivo.
* `MainActivity.java`: Controlador principal de la vista única, gestión de insets (`EdgeToEdge`), buscador, `Spinner` y proyección de la ficha flotante (`PopupWindow`).
* `DragonBallWikiCliente.java`: Cliente de red, descarga paginada por categorías de saga (*Dragon Ball, Z, GT y Super*), caché local, extracción de biografías y descarga de retratos.
* `PersonajeDB.java` y `PersonajeSpinnerAdapter.java`: Modelo de datos y adaptador personalizado para la vista seleccionada y desplegable del `Spinner`.
* `DetallePersonaje.java`: Modelo inmutable para los detalles individuales de cada guerrero (título, descripción limpia, URL de retrato y enlace oficial).

---

## 🚀 2. Propuestas de Mejora Implementadas

Respecto al prototipo base, se implementaron las siguientes mejoras funcionales y de experiencia de usuario:

1. **Búsqueda inteligente por relevancia y filtrado por saga:**
   * Se reordenó el algoritmo de coincidencia en `MainActivity` para priorizar resultados exactos o que comiencen con el término ingresado (por ejemplo, abriendo directamente a **Vegeta IV** en el primer toque antes que variantes secundarias), además de incorporar filtrado por saga (*Todas, Dragon Ball, Z, GT, Super*).
2. **Caché local persistente y actualización bajo demanda:**
   * Se implementó almacenamiento local de los 932 registros sincronizados para permitir apertura instantánea y consulta sin conexión a Internet, reservando el botón de recarga de la barra superior (`MaterialToolbar`) para sincronizar datos frescos desde el servidor.
3. **Limpieza avanzada de wikitexto y refinamiento de la ficha flotante:**
   * Se depuró el analizador de contenido de `DragonBallWikiCliente` para eliminar comas huérfanas y restos de plantillas al inicio de las biografías, acompañando la tarjeta `PopupWindow` con un indicador del origen de los datos (caché o red en vivo).

---

## 📱 3. Evidencias de Implementación (Dispositivo Real)

Capturas ejecutadas directamente en dispositivo físico (**Xiaomi Redmi Note 13 Pro**) verificando el soporte de **Material Design 3** en modo claro y oscuro, el listado del `Spinner` y la ficha flotante:

| Tema Claro (Material 3) | Tema Oscuro (Material 3) |
| :---: | :---: |
| <img src="evidencias/tema_claro.jpeg?v=2" width="220" alt="Pantalla principal en tema claro" /> | <img src="evidencias/tema_oscuro.jpeg?v=2" width="220" alt="Pantalla principal en tema oscuro" /> |

| Lista Desplegable (Spinner) | Ficha Flotante · Vegeta IV |
| :---: | :---: |
| <img src="evidencias/ficha_inicio.jpeg?v=2" width="220" alt="Lista desplegable de guerreros en Spinner" /> | <img src="evidencias/ficha_vegeta.jpeg?v=2" width="220" alt="Ficha flotante de Vegeta IV" /> |

---

## 🛠️ Stack Tecnológico
* **Lenguaje:** Java (JDK 11+)
* **Interfaz:** XML + Material Components for Android (`1.14.0`) + Material You (`DynamicColors`)
* **Red y JSON:** `java.net.HttpURLConnection` + `org.json`
* **Concurrencia:** `java.util.concurrent.ExecutorService`
