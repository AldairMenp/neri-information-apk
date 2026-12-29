# Neri Information

Aplicación Android personal en español para seguir noticias, aprender sobre inteligencia artificial y jugar Sudoku.

## Contenido

- Inicio con el resumen, el dólar y acceso al Sudoku.
- Noticias de IA y ciberseguridad obtenidas de Google News mediante RSS.
- Videos recientes de Dot CSV, Academia IA Lab, Migue Baena IA e HispanIA mediante los canales de YouTube.
- Tipo de cambio de referencia de ExchangeRate-API. La moneda inicial es COP y se puede cambiar desde Inicio.
- Guardados locales para leer o ver después.
- Sudoku con niveles, notas, pistas y guardado de partida mediante YouDoSudoku.

## Actualizaciones

La app consulta las fuentes al abrirse y al pulsar Actualizar. Android también programa una consulta periódica diaria cuando hay conexión. El sistema puede retrasar las tareas en segundo plano. Los datos guardados siguen disponibles si alguna fuente falla. La fecha del tipo de cambio corresponde a la actualización del proveedor y no representa la TRM oficial colombiana.

## Compilar

Abre esta carpeta en Android Studio con JDK 17 y Android SDK 35. También puedes ejecutar `./gradlew :app:assembleDebug`. El APK se genera en `app/build/outputs/apk/debug/`.

La clave de YouDoSudoku se configura en `secrets.properties`, excluido de Git. Copia el archivo de ejemplo si no existe. También se puede introducir desde los ajustes del Sudoku. Una clave incluida en el APK puede extraerse. Para una distribución pública conviene usar un servidor propio para custodiarla.
