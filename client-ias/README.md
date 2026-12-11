# Cliente Angular — Banco Cordillera

Pantalla de transferencias e historial para la ruta `/cuentas/:numero`. El cliente usa la sesión simulada del servidor mediante su cookie HttpOnly; no guarda cuentas, formularios ni respuestas en almacenamiento del navegador.

## Requisitos

- Node.js 22 o superior.
- El servidor `server-ias` ejecutándose en `http://localhost:8080`.

## Instalar y ejecutar

Desde esta carpeta:

```powershell
npm install
npm start
```

Abre `http://localhost:4200/cuentas/0012340190`. El proxy de desarrollo reenvía `/api` al servidor local y permite que el navegador envíe/reciba la cookie de sesión sin exponerla a JavaScript.

## Pruebas y compilación

```powershell
npm test
npm run build
```

Las pruebas verifican la ruta y el historial, validaciones, el envío idempotente y una revisión automática de accesibilidad con axe-core para criterios WCAG 2.2 AA.

## Comportamiento

- Valida cuenta destino de 10 dígitos, monto entero entre $1.000 y $3.000.000 y descripción de hasta 40 caracteres.
- Presenta una estimación del GMF y total debitado según la exención informada por la API.
- Muestra respuestas de error en el formulario/campo correspondiente y pagina el historial de 20 movimientos.
- Limita las llamadas a 5 segundos. No reintenta automáticamente; un reintento manual ante una respuesta incierta reutiliza la misma clave de idempotencia.
- Muestra las contrapartes tal como las entrega el servidor, enmascaradas; fechas y montos se presentan en hora y moneda de Colombia.
