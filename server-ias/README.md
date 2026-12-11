# server-ias

API de transferencias (Spring Boot 3.3, Java 17, PostgreSQL).

## Requisitos

- JDK 17
- Docker (para PostgreSQL)
- (Opcional) Apache JMeter 5.6+ para pruebas de carga

## Levantar en local

```powershell
# 1. Base de datos (localhost:5433, usuario postgres / guest)
docker compose -f local-config/compose.yaml up -d

# 2. Aplicación (perfil local, puerto 8080)
.\gradlew.bat bootRun
```

Para reiniciar la BD con datos limpios (el script de inicio solo corre con volumen vacío):

```powershell
docker compose -f local-config/compose.yaml down -v
docker compose -f local-config/compose.yaml up -d
```

## Probar

### Tests automáticos

Usan Testcontainers, por lo que Docker debe estar corriendo.

```powershell
.\gradlew.bat test
```

### Pruebas manuales

La sesión se maneja por cookie (usuario `C-1001`), por eso se usa `-c/-b cookies.txt`.

```powershell
# Crear transferencia
curl.exe -c cookies.txt -b cookies.txt -X POST http://localhost:8080/api/v1/transferencias `
  -H "Content-Type: application/json" -H "Idempotency-Key: abc-123" `
  -d '{\"cuentaOrigen\":\"0012345521\",\"cuentaDestino\":\"0012340190\",\"monto\":1000,\"descripcion\":\"Prueba\"}'

# Historial (pagina y tamano opcionales, tamano máx. 50)
curl.exe -c cookies.txt -b cookies.txt "http://localhost:8080/api/v1/cuentas/0012345521/transferencias?pagina=1&tamano=20"
```

Reglas: monto entre 1.000 y 3.000.000, cuentas de 10 dígitos, descripción máx. 40 caracteres.

## Prueba de carga con JMeter

Script: `perf/transfers-load-test.jmx`

1. Plan: 50 hilos hacen `POST /api/v1/transferencias` (30 iteraciones, cuenta `0012345521` → `0012340190`, 1000 c/u) y luego 50 hilos hacen `GET` del historial (20 iteraciones, páginas aleatorias 1–400, tamaño 50). Ambos esperan HTTP 201 / 200.
2. Antes de correr: BD y aplicación levantadas, **idealmente con BD limpia** (ver `down -v` arriba) para no superar el límite diario de 3.000.000 ni perder las 25.000 transferencias de ejemplo.

### Modo consola (recomendado)

```powershell
jmeter -n -t perf/transfers-load-test.jmx -l perf/results.jtl -e -o perf/report
```

Parámetros opcionales (con sus valores por defecto):

```powershell
jmeter -n -t perf/transfers-load-test.jmx -l perf/results.jtl `
  -Jhost=localhost -Jport=8080 -Jthreads=50 -JpostLoops=30 -JgetLoops=20
```

Si `perf/report` o `results.jtl` ya existen, bórralos antes de repetir la prueba.
Abre `perf/report/index.html` para ver tiempos, throughput y errores.

### Modo GUI

Abre `perf/transfers-load-test.jmx` en JMeter, pulsa **Start** (Ctrl+R) y revisa resultados con un listener (ej. *View Results Tree*) — solo para depurar, no para medir carga.
