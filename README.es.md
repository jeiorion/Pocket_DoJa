![Banner de Pocket DoJa](docs/images/banner.png)

[English](README.md) | **Español**

# Pocket DoJa™

> **Fork no oficial.** Este repositorio (github.com/jeiorion/Pocket_DoJa) es un fork de
> [shibesan-dev/Pocket_DoJa](https://github.com/shibesan-dev/Pocket_DoJa) centrado en mejoras de
> comodidad y calidad de vida. No está afiliado ni respaldado por el proyecto original; consulta
> [Qué añade este fork](#qué-añade-este-fork). Los cambios de este fork se hicieron con ayuda de IA.

**Pocket DoJa** es un emulador para Android basado en OpenDoJa, dedicado a explorar y preservar la experiencia de los juegos Java clásicos de i-mode de NTT DoCoMo.

El proyecto busca que estos nostálgicos juegos de móvil sean más accesibles en dispositivos Android modernos, con funciones como la gestión de una biblioteca de juegos, temas animados personalizables y música de fondo.

La compatibilidad puede variar según el juego, la versión de DoJa y el dispositivo. Algunos juegos o funciones pueden no funcionar como se espera.
**Este es un emulador nuevo, todavía en una fase temprana/experimental, así que espera errores y que muchos juegos aún no funcionen. ¡Ten paciencia mientras trabajo en ello!**

## Aviso

Este es un proyecto personal de afición de Shibesan. <br>
La única fuente oficial de actualizaciones es este repositorio: https://github.com/shibesan-dev <br>
Discord: https://discord.gg/FAwqaAvn8 <br>

Cualquier cuenta de redes sociales, sitio web o canal que diga ser yo o este proyecto fuera del enlace anterior es una **estafa**. Sigue las novedades solo aquí. Los canales oficiales se indicarán en este README si llegan a existir en el futuro.

## 🎮 Compatibilidad de juegos

¿Quieres saber qué juegos DoJa funcionan con Pocket DoJa?

Consulta el **[registro de compatibilidad de juegos](https://github.com/shibesan-dev/Pocket_DoJa/wiki)** (en inglés) para ver los juegos probados, su estado de compatibilidad y los problemas conocidos.

## Funciones

- Emulador de juegos clásicos DoJa / Java de i-mode
- Gestión de la biblioteca de juegos (carga de `.jam` / `.jar`)
- 5 temas y apariencias animadas para elegir
- Música de fondo (BGM)
- Asignación de controles para mando y pantalla táctil
- Cambiar el icono y el nombre de los juegos
- Configuración por juego (orientación de pantalla, pantalla, ocultar el teclado, etc.)
- Renderizado por hardware con GLES 1.1
- Compatible con dispositivos sin pantalla táctil

## Qué añade este fork

Todo está en la rama `feature/modern-ui`.

**Aspecto y ajustes**
- Un mismo aspecto en toda la app, tomado de la biblioteca: cada pantalla y cada cuadro de diálogo siguen el tema elegido (con una versión oscura para Flow Midnight).
- Ajustes rediseñados por categorías (Pantalla, Controles, Tema, Sistema, Almacenamiento), con interruptores, deslizadores y selectores en hojas inferiores, totalmente manejables con una cruceta. Los cambios se guardan al salir.
- Pantalla de temas con vista previa en vivo de cada tema.

**Controles**
- Esquemas de controles: *Carcasa de móvil* (la carcasa original del teléfono, predeterminado), *Móvil clásico* (un teclado más holgado) y *Consola*, cada uno con su acomodo para vertical y horizontal.
- Crea tus propios esquemas: en el editor de botones puedes mover y cambiar de tamaño la cruceta, las teclas numéricas, las teclas suaves y la propia pantalla del juego. Cada orientación guarda su propio acomodo. Elige un esquema por juego desde el menú del juego, o define uno predeterminado, renómbralos y elimínalos en Ajustes.
- Los botones SOFT1/SOFT2 muestran los textos que pone el juego (por ejemplo "Menu" o "Exit"), como la franja de etiquetas de un teléfono real.
- Cruceta táctil redonda con diagonales, opacidad de los botones ajustable y opción para ocultar la cruceta en horizontal cuando no se usa.

**Pantalla**
- Orientación automática que gira con el dispositivo (respetando el bloqueo de rotación del sistema); la vertical invertida y la horizontal invertida ya funcionan.
- Modo inmersivo que oculta las barras del sistema.
- Botón de captura de pantalla en el menú del juego.

**Biblioteca y almacenamiento**
- Favoritos, tiempo de juego, opciones de orden y accesos directos en la pantalla de inicio.
- Pantalla de uso de almacenamiento: espacio por juego (juego, partida, caché, datos de SD), carpetas sobrantes y acciones para liberar espacio.
- Menos espacio ocupado: el registro de depuración tiene un límite, las copias de las partidas se comprimen, se limpian los archivos temporales y se quitó una biblioteca de compilación que no se usaba (el APK es alrededor de un 40% más pequeño).

## Capturas de pantalla

| | |
|---|---|
| ![Captura 1](docs/images/screenshot-1.png) | ![Captura 2](docs/images/screenshot-2.png) |
| ![Captura 3](docs/images/screenshot-3.png) | ![Captura 4](docs/images/screenshot-4.png) |
| ![Captura 5](docs/images/screenshot-5.png) | ![Captura 8](docs/images/screenshot-8.png) |


## Compilación

Requisitos:

- Android SDK (compileSdk 34, minSdk 24)
- JDK 17
- Gradle (wrapper incluido)

Compilar (depuración):

```bash
./gradlew :app:assembleDebug
```

En Windows:

```bat
gradlew.bat :app:assembleDebug
```
## Reportar problemas

¿Encontraste un error o algo que no funciona bien en Pocket DoJa? Puedes ayudar a mejorar el emulador abriendo un issue en GitHub.

Antes de crear un issue, prepara lo siguiente:

### 1.  Archivo de registro del juego

Adjunta el archivo de registro que genera Pocket DoJa cuando ocurre el problema.

Consulta **[Registro y depuración](#registro-y-depuración)** para saber cómo obtener el archivo de registro.

### 2.  Captura de pantalla del juego

Incluye una captura de pantalla que muestre el problema siempre que sea posible.

### 3.  Descripción del problema

Describe el problema con detalle. Incluye los pasos que seguiste para reproducirlo, para que se pueda intentar encontrar el mismo problema.

Por ejemplo:

1. Abre Pocket DoJa.
2. Importa e inicia el juego afectado.
3. Ve al menú principal.
4. Selecciona una opción concreta.
5. El juego se congela después de seleccionarla.

Sustituye estos pasos de ejemplo por lo que hiciste realmente.

### 4.  Enviar un issue en GitHub

Cuando tengas la información preparada:

1. Ve a la página de **[issues de Pocket DoJa](../../issues)**.
2. Haz clic en **New Issue**.
3. Dale a tu issue un título claro y descriptivo.
4. Describe el problema e incluye los pasos para reproducirlo.
5. Adjunta tu captura de pantalla y el archivo de registro del juego.
6. Haz clic en **Submit new issue**.

Escribe el issue en inglés si puedes, para que el autor del proyecto lo entienda.

### Información que incluir

| Información | Requisito |
|:---|:---|
| Título del juego | Obligatorio |
| Descripción del problema | Obligatorio |
| Pasos para reproducirlo | Obligatorio |
| Captura de pantalla del juego | Recomendado |
| Archivo de registro de Pocket DoJa | Recomendado |
| Modelo del dispositivo y versión de Android | Recomendado |

**¡Gracias por ayudar a mejorar Pocket DoJa!** Cada reporte útil ayuda a identificar problemas y a mejorar la compatibilidad de los juegos.

## Registro y depuración

- Activa el registro en los ajustes del emulador.
- Abre el juego que tiene el problema.
- Ve a los ajustes y desactiva el registro.
- El archivo de registro se guarda en la carpeta \Android\data\com.shibesan.pocketdoja\.

## Estructura del proyecto

- `app/` — Módulo de la aplicación Android
- `opendoja/` — Host/runtime de OpenDoJa (Java)
- `dexlib/` — Utilidades DEX
- `public/` — Temas y recursos (los archivos de juegos *no* se distribuyen)
- `configs/` — Configuración del runtime
- `docs/images/` — Capturas de pantalla

## Descargo de responsabilidad

Pocket DoJa no proporciona ni distribuye archivos de juegos. Los usuarios son responsables de obtener sus propios archivos y de asegurarse de que su uso cumpla con las leyes y los derechos de autor aplicables. Pocket DoJa no está afiliado ni respaldado por NTT DOCOMO, ni por los desarrolladores o editores de los juegos. Todas las marcas pertenecen a sus respectivos dueños.

## Créditos

- OpenDoJa — Por el proyecto original que hizo posible Pocket DoJa.
- Wandering Hunter (流浪的猎人) — Por crear el port original para Android.
- Shibesan (alias DominicTei) — El desarrollador principal de Pocket DoJa.

## Apoya el proyecto

Si disfrutas de Pocket DoJa y quieres apoyar su desarrollo, puedes hacer una donación voluntaria con una de las opciones siguientes. Las donaciones van al autor original del proyecto.

**PayPal:** https://www.paypal.com/ncp/payment/CCLQWPK38LFB4

**Criptomonedas:**<br>
**Red:** se admiten las redes ETH, BSC (BEP-20) y POLYGON<br>
**Moneda:** se aceptan USDT, BNB, ETH y POLYGON<br>
**Dirección de la billetera:** 0xB3Edf36f3654779ACdE275744a8cC31C37BE9d6c

Las donaciones son totalmente opcionales y ayudan a mantener el desarrollo y los esfuerzos de preservación.

Además, puedes donar al equipo oficial de OpenDoJa si quieres apoyar a la comunidad. <br>
Visita https://github.com/GrenderG/openDoJa <br>
Si necesitas más información o recursos relacionados, <br>
visita https://keitaiarchive.org/

¡Gracias por tu interés en Pocket DoJa!

© 2026 Pocket DoJa. Los temas, el arte y la marca originales pertenecen al desarrollador de Pocket DoJa, salvo que se indique lo contrario.

Pocket DoJa se basa en OpenDoJa y se distribuye bajo la GNU GPLv3. Los componentes de terceros siguen sujetos a sus respectivas licencias.

Los forks no oficiales no están necesariamente afiliados ni respaldados por el proyecto original de Pocket DoJa.
