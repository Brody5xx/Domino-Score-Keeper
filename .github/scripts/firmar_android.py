"""Prepara el proyecto Android generado por `expo prebuild` para firmar con la llave
real (los secretos de GitHub) y para usar el versionCode que le toca a esta construccion.

Se ejecuta desde la raiz del repositorio. No escribe ninguna contrasena en disco:
Gradle las lee de variables de entorno al momento de construir.
"""
import os
import re
import sys

RUTA = "artifacts/domino/android/app/build.gradle"

faltan = [v for v in ("KS_FILE", "ANDROID_KEYSTORE_PASSWORD", "ANDROID_KEY_ALIAS",
                      "ANDROID_KEY_PASSWORD", "VERSION_CODE") if not os.environ.get(v)]
if faltan:
    sys.exit("Faltan variables de entorno: " + ", ".join(faltan))

with open(RUTA, encoding="utf-8") as f:
    texto = f.read()

# 1) versionCode
texto, n = re.subn(r"versionCode\s+\d+", "versionCode " + os.environ["VERSION_CODE"], texto, count=1)
if n != 1:
    sys.exit("No encontre versionCode en build.gradle")

# 2) configuracion de firma 'release' que lee las variables de entorno
bloque = """
        release {
            storeFile file(System.getenv('KS_FILE'))
            storePassword System.getenv('ANDROID_KEYSTORE_PASSWORD')
            keyAlias System.getenv('ANDROID_KEY_ALIAS')
            keyPassword System.getenv('ANDROID_KEY_PASSWORD')
        }"""
texto, n = re.subn(r"(signingConfigs\s*\{)", lambda m: m.group(1) + bloque, texto, count=1)
if n != 1:
    sys.exit("No encontre signingConfigs en build.gradle")

# 3) que el tipo de construccion 'release' use esa firma (y no la de depuracion)
patron = re.compile(r"(buildTypes\s*\{.*?release\s*\{[^}]*?)signingConfig signingConfigs\.debug", re.S)
texto, n = patron.subn(lambda m: m.group(1) + "signingConfig signingConfigs.release", texto, count=1)
if n != 1:
    sys.exit("No encontre la firma de release en build.gradle")

with open(RUTA, "w", encoding="utf-8") as f:
    f.write(texto)

print("build.gradle listo: versionCode", os.environ["VERSION_CODE"], "y firma release configurada")
