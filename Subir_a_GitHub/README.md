# Mi Bitácora de Viajes 5.1

Mi idea con este proyecto era tener en un solo lugar lo que normalmente termino anotando por separado cuando planeo un viaje. Quería poder organizar la salida y luego guardar lo que pasó, con fotos y recuerdos de cada día. La app está hecha para Android con Kotlin y Jetpack Compose.

## Cómo fue tomando forma

Al principio tenía cuatro pantallas: inicio, nuevo viaje, detalle y bitácora. Usaban datos de ejemplo, así que el primer paso fue conectar el formulario con la lista de viajes y hacer que cada tarjeta abriera su propio detalle. Después quedaron guardados en el dispositivo los viajes, las actividades y las notas. Probé el proyecto en Android Studio con un emulador Pixel 7.

Luego quise que el inicio cambiara según las fechas. Ahora puede mostrar cuánto falta para salir, qué actividad sigue durante el viaje o un resumen del último viaje. En esa etapa también se agregaron el itinerario por día, los gastos en pesos mexicanos, el equipaje, las portadas y la línea del tiempo con fotos. El apartado Explorar reúne lugares de México que puedo guardar como favoritos o usar para empezar a planear otro viaje.

En la tercera versión me interesó darle una parte social. La idea es poder compartir lo que ya viví sin exponer adónde voy después. Por eso los planes y la bitácora quedan en el espacio privado de cada cuenta. Cuando termina un viaje, puedo revisar qué datos aparecerán en el muro, elegir una portada si quiero y decidir si publico el resumen. El perfil público reúne la foto, el nombre de usuario, el nombre visible y la biografía.

## Estructura de la app

```text
Mi Bitácora de Viajes
├── Viajes
│   ├── Inicio con viajes activos, próximos y pasados
│   ├── Nuevo viaje y edición
│   └── Detalle
│       ├── Itinerario, gastos y equipaje
│       ├── Bitácora con fotos
│       └── Postal y vista previa de publicación
├── Explorar
│   └── Recomendaciones, favoritos y mapas
├── Perfil
│   └── Resúmenes de viajes terminados y perfiles públicos
└── Ajustes
    └── Tema, cuenta y edición del perfil
```

Un **viaje** reúne sus actividades, gastos, artículos de equipaje y recuerdos. Esos datos se guardan en el dispositivo. Una **publicación** es un resumen aparte, asociado al perfil de quien lo comparte. Incluye el título, el destino y la fecha de regreso, con texto y portada opcionales.

La parte de viajes funciona en modo invitado. El inicio de sesión con Google, los perfiles públicos, las publicaciones y las conexiones entre viajeros utilizan Supabase.

## Cierre de viajes y nueva presentación

La cuarta versión agrega un cierre explícito del viaje. Cuando la fecha de salida ya llegó, el detalle muestra la opción para marcarlo como terminado. Si el regreso estaba previsto para después, se registra el día del cierre. La publicación requiere una segunda confirmación y permite elegir el texto y la portada del resumen. Los viajes antiguos conservan sus datos y los viajes con fecha futura siguen en el espacio privado.

El inicio reúne accesos circulares a viajes y recuerdos, un feed de historias públicas y una pestaña para administrar los viajes propios. El perfil público funciona como un pasaporte visual, con foto, nombre de usuario, biografía y una galería de publicaciones que también se puede ver como lista de historias.


## Apariencia azul hielo

La quinta versión usa tonos azul hielo, celeste y lavanda, con una alternativa oscura en azul noche. El perfil es una sección propia en la barra inferior y abre directamente la foto, el usuario, la biografía y la galería de la cuenta. El inicio reúne publicaciones y accesos a los viajes propios. Ajustes agrupa cuenta, privacidad, apariencia, seguridad y resumen personal en una lista de tarjetas. Los favoritos se encuentran en Guardados y el botón central permite crear otro viaje.


## Perfil y conexiones

Perfil y Ajustes tienen accesos independientes en la barra inferior. El perfil permite editar foto, nombre, usuario y biografía; muestra los viajes publicados en una cuadrícula y los contadores reales de seguidores y seguidos. Se puede seguir a otros viajeros, abrir las listas de conexiones y dejar de seguirlos. Los favoritos siguen disponibles en Explorar.

Las relaciones se guardan en Supabase con permisos que permiten a cada cuenta modificar únicamente a quién sigue. Los planes futuros permanecen privados en el teléfono.
