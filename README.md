# Junta Vecinal

App Android para una junta de vecinos: reservas del salón comunitario y finanzas de la junta.

## Integrantes

- Lukas Calvo
- Fabián Jara

## Repositorios

- App móvil: https://github.com/LukasCalvo/JuntaVecinal
- Backend: https://github.com/Bones-3/backend-app

## Funcionalidades

- Registro, inicio de sesión, recuperación de contraseña y edición de perfil.
- Crear, ver, reprogramar y cancelar reservas del salón.
- Bloqueo de feriados en el calendario (API externa).
- Finanzas: resumen, movimientos y pago de cuotas (según rol).
- Notificaciones al crear o modificar una reserva.
- 4 roles: `VECINO`, `SECRETARIO`, `TESORERO` y `DIRECTIVA`.

## Cuentas de prueba

| RUT | Contraseña | Rol |
| --- | --- | --- |
| `11.111.111-1` | `admin123` | Directiva |
| `22.222.222-2` | `vecino123` | Vecino |
| `33.333.333-3` | `tesorero123` | Tesorero |
| `44.444.444-4` | `secretario123` | Secretario |

## Endpoints

Propios, a través del Gateway (`http://10.0.2.2:8080/api/`):

- `POST /auth/register`, `POST /auth/login`, `POST /auth/recuperar`
- `GET /auth/perfil`, `PUT /auth/perfil`
- `GET /reserva/reservas/app`, `POST /reserva/reservas/app`
- `GET`, `PUT`, `DELETE /reserva/reservas/{id}`
- `GET /finanzas/reportes`, `GET /finanzas/movimientos`, `POST /finanzas/movimientos`
- `GET /finanzas/cuotas/asignaciones`, `POST /finanzas/pagos`

Externo:

- `GET https://api.roison.cl/feriados.json` (feriados de Chile)

## Cómo ejecutar

1. En la carpeta del backend, ejecuta `docker compose up --build`.
2. Abre este proyecto en Android Studio y ejecuta la app en el emulador.
3. Inicia sesión con una cuenta de prueba o regístrate.

## APK firmado

- APK: `app/release/app-release.apk`
- Keystore: `AplicacionJunta.jks`, en la raíz del repositorio
- Configuración de firma: `signingConfigs` en `app/build.gradle.kts`, que lee las claves de `keystore.properties`

## Pruebas

Desde la carpeta de este proyecto:

```sh
# Linux / macOS
./gradlew :app:testDebugUnitTest :app:createDebugUnitTestCoverageReport

# Windows (PowerShell o terminal de Android Studio)
.\gradlew.bat :app:testDebugUnitTest :app:createDebugUnitTestCoverageReport
```

- Resultado de las pruebas: `app/build/reports/tests/testDebugUnitTest/index.html`
- Cobertura: `app/build/reports/coverage/test/debug/index.html`

También se pueden correr desde Android Studio: clic derecho en `app/src/test/java` → **Run Tests**.
