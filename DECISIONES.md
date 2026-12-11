# Registro de decisiones — DS-FS-20261119-m1s7

Inicio: 5:40 pm · Fin de la Parte 1: No especificado · Fin: 7:40 pm

Las horas no quedaron registradas en el repositorio. Deben completarse con las horas reales de la prueba; no se infieren de los commits ni de los logs de ejecución.

## Supuestos

## Decisiones

### D-01 Separación por capas
- **Tema:** arquitectura | mantenibilidad
- **Contexto:** el corte debe poder extenderse por un equipo pequeño.
- **Alternativas consideradas:** lógica concentrada en controladores; capas separadas para dominio, aplicación e infraestructura. La primera es rápida de iniciar pero mezcla transporte y reglas; la segunda mejora el aislamiento a costa de más archivos.
- **Decisión:** separar entidades/repositorios, servicios de aplicación y adaptadores REST en servidor; en cliente, modelos de dominio, acceso API y páginas UI.
- **Por qué:** las reglas de saldo, GMF, tope y sesión no deben depender de la presentación.
- **Consecuencias y trade-offs:** exige actualizar contratos y mapeos al extender una historia, pero permite probar cada frontera.
- **Dónde se ve:** `server-ias/src/main/java/org/ias/` y `client-ias/src/app/{domain,infrastructure,ui}/`.

## Lo que dejé fuera y por qué


## Si tuviera más tiempo
